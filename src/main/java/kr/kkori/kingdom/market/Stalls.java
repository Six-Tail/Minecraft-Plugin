package kr.kkori.kingdom.market;

import com.destroystokyo.paper.profile.PlayerProfile;
import io.papermc.paper.datacomponent.item.ResolvableProfile;
import kr.kkori.kingdom.Text;
import kr.kkori.kingdom.market.Market.Stall;
import kr.kkori.kingdom.travel.Spot;
import kr.kkori.kingdom.village.Towns.Town;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.Plugin;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;

/** 시장에 서 있는 가게 주인. 촌장의 모습을 하고 있으며 우클릭하면 가게가 열린다. 빈 자리는 먼저 온 마을이 차지한다. */
public final class Stalls implements Listener {

    private static final int PERIOD = 20;
    private static final double NEAR = 3;
    /** 같은 사람을 이 시간(틱) 안에 다시 우클릭하면 확인한 것으로 본다. */
    private static final int CONFIRM_TICKS = 100;

    /** 서 있는 가게 주인과 그때의 모습 */
    private record Keeper(Mannequin body, String look) {
    }

    private record Ask(Stall stall, int until) {
    }

    private final Plugin plugin;
    private final MarketService service;
    private final BiConsumer<Player, Town> open;
    private final Map<Stall, Keeper> keepers = new HashMap<>();
    private final Map<UUID, Ask> asks = new HashMap<>();

    /** @param open 가게 창을 연다 */
    public Stalls(Plugin plugin, MarketService service, BiConsumer<Player, Town> open) {
        this.plugin = plugin;
        this.service = service;
        this.open = open;
    }

    public void start() {
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, PERIOD, PERIOD);
    }

    public void removeAll() {
        keepers.values().forEach(keeper -> keeper.body.remove());
        keepers.clear();
    }

    /** 사람이 없어 청크가 내려가면 함께 사라지고, 다시 올라오면 새로 세운다. */
    private void tick() {
        for (Iterator<Map.Entry<Stall, Keeper>> iterator = keepers.entrySet().iterator(); iterator.hasNext(); ) {
            Map.Entry<Stall, Keeper> entry = iterator.next();
            if (!service.market().stalls().contains(entry.getKey()) || !entry.getValue().body.isValid()
                    || !entry.getValue().look.equals(look(town(entry.getKey())))) {
                entry.getValue().body.remove();
                iterator.remove();
            }
        }
        for (Stall stall : service.market().stalls()) {
            Location at = Spot.load(stall.spot());
            if (!keepers.containsKey(stall) && at != null && at.isChunkLoaded()) {
                Town town = town(stall);
                keepers.put(stall, new Keeper(spawn(at, town), look(town)));
            }
        }
    }

    private Town town(Stall stall) {
        return stall.village() == null ? null : service.villages().towns().all().stream()
                .filter(town -> town.id().equals(stall.village())).findFirst().orElse(null);
    }

    private static String look(Town town) {
        return town == null ? "" : town.name() + "/" + town.mayorId();
    }

    private static Mannequin spawn(Location at, Town town) {
        return at.getWorld().spawn(at, Mannequin.class, body -> {
            body.setPersistent(false);
            body.setImmovable(true);
            body.setInvulnerable(true);
            body.setCollidable(false);
            body.setSilent(true);
            body.setCustomNameVisible(true);
            body.setBodyYaw(at.getYaw());
            if (town == null) {
                body.customName(Text.of("<#8A8A99>빈 가게 자리"));
                body.setDescription(Text.of("<#8A8A99>우클릭해서 우리 마을 가게로"));
            } else {
                body.customName(Text.of("<#FFD76A>%s 가게", town.title()));
                body.setDescription(null);
                if (town.mayorId() != null) {
                    body.setProfile(profile(town.mayorId()));
                }
            }
        });
    }

    /** 접속 중이면 지금의 스킨을, 아니면 나중에 찾아올 스킨을 쓴다. */
    private static ResolvableProfile profile(UUID mayor) {
        Player online = Bukkit.getPlayer(mayor);
        PlayerProfile profile = online == null ? null : online.getPlayerProfile();
        return profile != null ? ResolvableProfile.resolvableProfile(profile) : ResolvableProfile.resolvableProfile().uuid(mayor).build();
    }

    // 관리자

    /** 관리자가 선 곳에 그 방향을 보는 빈 자리를 만든다. */
    public void add(Player admin) {
        if (!service.canTradeHere(admin)) {
            Text.send(admin, Text.FAIL + "가게 자리는 수도 안에만 만들 수 있습니다.");
            return;
        }
        Location at = admin.getLocation();
        at.setPitch(0);
        service.market().stalls().add(new Stall(Spot.save(at), null));
        service.changed();
        Text.send(admin, Text.OK + "지금 선 곳에 가게 자리를 만들었습니다. 모두 <#FFD76A>%s<white>곳입니다.", service.market().stalls().size());
    }

    /** 관리자 곁의 자리를 없앤다. 가게의 물건은 그대로 남는다. */
    public void removeNear(Player admin) {
        Stall stall = service.market().stalls().stream().filter(near -> distance(near, admin) < NEAR)
                .min(Comparator.comparingDouble(near -> distance(near, admin))).orElse(null);
        if (stall == null) {
            Text.send(admin, Text.FAIL + "가까이에 가게 자리가 없습니다.");
            return;
        }
        service.market().stalls().remove(stall);
        service.changed();
        tick();
        Text.send(admin, Text.OK + "가게 자리를 없앴습니다. 가게의 물건은 그대로입니다.");
    }

    private static double distance(Stall stall, Player player) {
        Location at = Spot.load(stall.spot());
        return at == null || at.getWorld() != player.getWorld() ? Double.MAX_VALUE : at.distance(player.getLocation());
    }

    // 플레이어

    /** Towny가 남의 땅이라고 막더라도 가게는 열려야 하므로 취소된 이벤트도 받는다. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onInteract(PlayerInteractEntityEvent event) {
        Stall stall = stall(event.getRightClicked());
        if (stall == null) {
            return;
        }
        event.setCancelled(true);
        if (event.getHand() == EquipmentSlot.HAND) {
            plugin.getServer().getScheduler().runTask(plugin, () -> touch(event.getPlayer(), stall));
        }
    }

    private Stall stall(Entity entity) {
        return keepers.entrySet().stream().filter(entry -> entry.getValue().body.equals(entity)).map(Map.Entry::getKey).findFirst().orElse(null);
    }

    private void touch(Player player, Stall stall) {
        Town owner = town(stall);
        Town mine = service.villages().towns().of(player);
        if (owner != null && !(player.isSneaking() && mine != null && mine.id().equals(owner.id()))) {
            open.accept(player, owner);
        } else if (owner != null) {
            if (confirmed(player, stall, "이 자리를 비우려면 웅크린 채 한 번 더 우클릭하세요. 가게의 물건은 그대로 남습니다.")) {
                give(stall, null);
                Text.send(player, Text.OK + "가게 자리를 비웠습니다.");
            }
        } else if (service.gate() != null) {
            Text.send(player, Text.INFO + "%s 건축을 끝내면 이 자리에 가게를 열 수 있습니다.", service.gate().name());
        } else if (mine == null) {
            Text.send(player, Text.FAIL + "마을이 있어야 가게를 열 수 있습니다.  /마을");
        } else if (service.market().stalls().stream().anyMatch(other -> mine.id().equals(other.village()))) {
            Text.send(player, Text.FAIL + "우리 마을은 이미 자리가 있습니다. 옮기려면 그 자리의 주인을 웅크린 채 우클릭해 비우세요.");
        } else if (confirmed(player, stall, "이 자리를 우리 마을 가게로 쓰려면 한 번 더 우클릭하세요.")) {
            give(stall, mine.id());
            Text.broadcast(Text.INFO + "시장에 <#FFD76A>%s<white> 가게가 문을 열었습니다!", mine.title());
        }
    }

    private void give(Stall stall, UUID village) {
        stall.give(village);
        service.changed();
        tick();
    }

    private boolean confirmed(Player player, Stall stall, String question) {
        Ask ask = asks.remove(player.getUniqueId());
        if (ask != null && ask.stall == stall && Bukkit.getCurrentTick() <= ask.until) {
            return true;
        }
        asks.put(player.getUniqueId(), new Ask(stall, Bukkit.getCurrentTick() + CONFIRM_TICKS));
        Text.send(player, Text.INFO + question);
        return false;
    }
}

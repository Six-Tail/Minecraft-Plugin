package kr.kkori.kingdom.travel;

import kr.kkori.kingdom.SaveFile;
import kr.kkori.kingdom.Text;
import kr.kkori.kingdom.capital.Capital;
import kr.kkori.kingdom.capital.Goal;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/** 수도, 집, 자원 월드로 이동한다. 잠시 가만히 서 있어야 하며 움직이면 취소된다. */
public final class Travel {

    /** 이만큼(블록) 움직이면 취소한다. */
    private static final double STILL = 0.6;

    private final Plugin plugin;
    private final Capital capital;
    private final Places places;
    private final SaveFile file;
    private final ResourceWorld resource;
    private final int warmup;
    /** 이 건물을 완공해야 수도로 이동할 수 있다. 조건이 없으면 null */
    private final Goal gate;
    private final NamespacedKey homeKey;
    private final NamespacedKey originKey;
    private final Set<UUID> waiting = new HashSet<>();

    /** @param resource 자원 월드를 껐으면 null */
    public Travel(Plugin plugin, ConfigurationSection config, Capital capital, Places places, SaveFile file, ResourceWorld resource) {
        this.plugin = plugin;
        this.capital = capital;
        this.places = places;
        this.file = file;
        this.resource = resource;
        this.warmup = Math.max(0, config.getInt("travel.warmup"));
        String after = config.getString("travel.capital-after", "");
        this.gate = capital.goals().stream().filter(goal -> goal.key().equals(after)).findFirst().orElse(null);
        this.homeKey = new NamespacedKey(plugin, "home");
        this.originKey = new NamespacedKey(plugin, "resource_origin");
    }

    // 수도

    /** 수도로 이동하려면 먼저 완공해야 하는 건물. 이동할 수 있으면 null */
    public Goal capitalGate() {
        return gate == null || capital.isCompleted(gate) ? null : gate;
    }

    public void toCapital(Player player) {
        Location at = places.capital();
        if (capitalGate() != null) {
            Text.send(player, Text.FAIL + "%s 건축을 끝내면 수도로 바로 이동할 수 있습니다.", gate.name());
        } else if (at == null) {
            Text.send(player, Text.FAIL + "아직 수도의 위치가 정해지지 않았습니다.");
        } else {
            go(player, "수도로", () -> CompletableFuture.completedFuture(at), () -> { });
        }
    }

    public void setCapital(Player admin) {
        places.setCapital(admin.getLocation());
        file.changed();
        Text.send(admin, Text.OK + "지금 선 곳을 수도의 위치로 정했습니다.");
    }

    // 집

    public void toHome(Player player) {
        Location home = Spot.load(player.getPersistentDataContainer().get(homeKey, PersistentDataType.STRING));
        if (home == null) {
            Text.send(player, Text.FAIL + "아직 집을 정하지 않았습니다. 집에서 /집 설정 을 치세요.");
        } else {
            go(player, "집으로", () -> CompletableFuture.completedFuture(home), () -> { });
        }
    }

    public void setHome(Player player) {
        if (resource != null && resource.contains(player)) {
            Text.send(player, Text.FAIL + "자원 월드는 새로 만들어지므로 집으로 정할 수 없습니다.");
            return;
        }
        player.getPersistentDataContainer().set(homeKey, PersistentDataType.STRING, Spot.save(player.getLocation()));
        Text.send(player, Text.OK + "지금 선 곳을 집으로 정했습니다. /집 으로 돌아올 수 있습니다.");
    }

    // 자원 월드

    /** @return 자원 월드를 껐으면 null */
    public ResourceWorld resource() {
        return resource;
    }

    /** 자원 월드로 가거나, 자원 월드에서는 떠나온 곳으로 돌아간다. */
    public void toResource(Player player) {
        if (resource == null) {
            Text.send(player, Text.FAIL + "이 서버에는 자원 월드가 없습니다.");
        } else if (resource.contains(player)) {
            Location origin = Spot.load(player.getPersistentDataContainer().get(originKey, PersistentDataType.STRING));
            go(player, "떠나온 곳으로", () -> CompletableFuture.completedFuture(
                    origin == null ? Bukkit.getWorlds().getFirst().getSpawnLocation() : origin), () -> { });
        } else {
            Location origin = player.getLocation();
            go(player, "자원 월드로", resource::randomSpot, () -> {
                player.getPersistentDataContainer().set(originKey, PersistentDataType.STRING, Spot.save(origin));
                resource.entered(player);
                long days = resource.daysLeft();
                Text.send(player, Text.INFO + "자원 월드입니다. 마음껏 캐세요! 돌아가려면 <#FFD76A>/자원");
                if (days >= 0) {
                    Text.send(player, Text.INFO + (days == 0 ? "곧" : "%s일 안에") + " 새로 만들어집니다. 집은 짓지 마세요.", days);
                }
            });
        }
    }

    // 이동

    /**
     * @param where 어디로 가는지. 예: 수도로
     * @param to    이동할 곳. 찾지 못하면 null을 준다.
     */
    private void go(Player player, String where, Supplier<CompletableFuture<Location>> to, Runnable arrived) {
        if (!waiting.add(player.getUniqueId())) {
            return; // 이미 기다리는 중
        }
        Location start = player.getLocation();
        new BukkitRunnable() {
            private int left = player.getGameMode() == GameMode.CREATIVE || player.getGameMode() == GameMode.SPECTATOR ? 0 : warmup * 4;

            @Override
            public void run() {
                if (!player.isOnline() || player.isDead()) {
                    stop();
                } else if (player.getWorld() != start.getWorld() || player.getLocation().distanceSquared(start) > STILL * STILL) {
                    player.sendActionBar(Text.of("<#FFC9C4>움직여서 이동을 취소했습니다."));
                    stop();
                } else if (left-- > 0) {
                    player.sendActionBar(Text.of("<#FFD76A>%s<white> 이동합니다. 가만히 서 계세요. <#FFD76A>%s", where, left / 4 + 1));
                } else {
                    cancel();
                    to.get().whenComplete((at, problem) -> Bukkit.getScheduler().runTask(plugin, () -> arrive(player, at, arrived)));
                }
            }

            private void stop() {
                cancel();
                waiting.remove(player.getUniqueId());
            }
        }.runTaskTimer(plugin, 0, 5);
    }

    private void arrive(Player player, Location at, Runnable arrived) {
        if (!player.isOnline() || at == null || !at.isWorldLoaded()) { // 기다리는 사이 월드가 새로 만들어졌을 수 있다
            waiting.remove(player.getUniqueId());
            Text.send(player, Text.FAIL + "이동할 곳을 찾지 못했습니다. 다시 시도해 주세요.");
            return;
        }
        player.teleportAsync(at).whenComplete((moved, problem) -> {
            waiting.remove(player.getUniqueId());
            if (problem == null && moved) {
                at.getWorld().playSound(at, Sound.ENTITY_ENDERMAN_TELEPORT, 0.6f, 1.3f);
                at.getWorld().spawnParticle(Particle.END_ROD, at.clone().add(0, 1, 0), 20, 0.3, 0.6, 0.3, 0.04);
                arrived.run();
            }
        });
    }
}

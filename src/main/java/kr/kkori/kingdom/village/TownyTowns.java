package kr.kkori.kingdom.village;

import com.palmergames.bukkit.towny.TownyAPI;
import com.palmergames.bukkit.towny.event.DeleteTownEvent;
import com.palmergames.bukkit.towny.event.NewTownEvent;
import com.palmergames.bukkit.towny.event.TownAddResidentEvent;
import com.palmergames.bukkit.towny.event.TownRemoveResidentEvent;
import com.palmergames.bukkit.towny.invites.Invite;
import com.palmergames.bukkit.towny.object.Resident;
import com.palmergames.bukkit.towny.object.TownyWorld;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.plugin.Plugin;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;

/** Towny의 마을. Towny가 없는 서버에서는 이 클래스를 불러오면 안 된다. */
public final class TownyTowns implements Towns, Listener {

    private final Plugin plugin;
    private final Supplier<UUID> capital;
    private VillageService service;

    /** @param capital 마을로 보지 않을 수도. 없으면 null을 준다. */
    public TownyTowns(Plugin plugin, Supplier<UUID> capital) {
        this.plugin = plugin;
        this.capital = capital;
    }

    /** 마을이 생기고 사라지는 것을 알려 줄 곳 */
    public void tell(VillageService service) {
        this.service = service;
    }

    @Override
    public Town of(Player player) {
        return view(TownyAPI.getInstance().getTown(player));
    }

    @Override
    public Town at(Location location) {
        return view(TownyAPI.getInstance().getTown(location));
    }

    @Override
    public List<Town> all() {
        return TownyAPI.getInstance().getTowns().stream().filter(town -> !town.getUUID().equals(capital.get())).map(TownyTowns::view)
                .sorted(Comparator.comparing(Town::name, String.CASE_INSENSITIVE_ORDER)).toList();
    }

    private static Town view(com.palmergames.bukkit.towny.object.Town town) {
        if (town == null) {
            return null;
        }
        Resident mayor = town.getMayor();
        return new Town(town.getUUID(), town.getName(), mayor == null ? null : mayor.getUUID(), mayor == null ? "" : mayor.getName(),
                town.getResidents().stream().map(Resident::getName).sorted(String.CASE_INSENSITIVE_ORDER).toList(), town.getTownBlocks().size());
    }

    @Override
    public void setClaims(UUID id, int claims) {
        com.palmergames.bukkit.towny.object.Town town = TownyAPI.getInstance().getTown(id);
        int bonus = claims - (town.getMaxTownBlocks() - town.getBonusBlocks());
        if (bonus != town.getBonusBlocks()) {
            town.setBonusBlocks(bonus);
            town.save();
        }
    }

    @Override
    public void forbidClaims(World world) {
        // Towny가 새 월드를 등록한 뒤에 바꾼다
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            TownyWorld towny = TownyAPI.getInstance().getTownyWorld(world);
            if (towny != null && towny.isClaimable()) {
                towny.setClaimable(false);
                towny.save();
            }
        });
    }

    @Override
    public List<String> invitations(Player player) {
        Resident resident = TownyAPI.getInstance().getResident(player);
        return resident == null ? List.of() : resident.getReceivedInvites().stream().map(Invite::getSender).map(sender -> sender.getName()).toList();
    }

    @Override
    public List<Player> online(UUID id) {
        com.palmergames.bukkit.towny.object.Town town = TownyAPI.getInstance().getTown(id);
        return town == null ? List.of() : town.getResidents().stream().map(Resident::getPlayer).filter(Objects::nonNull).toList();
    }

    @EventHandler
    public void onCreate(NewTownEvent event) {
        UUID town = event.getTown().getUUID();
        plugin.getServer().getScheduler().runTask(plugin, () -> { // 수도인지는 만들어진 뒤에 정해진다
            if (!town.equals(capital.get()) && TownyAPI.getInstance().getTown(town) != null) {
                service.created(town);
            }
        });
    }

    @EventHandler
    public void onDelete(DeleteTownEvent event) {
        service.deleted(event.getTownUUID());
    }

    @EventHandler
    public void onJoin(TownAddResidentEvent event) {
        refreshLater();
    }

    @EventHandler
    public void onLeave(TownRemoveResidentEvent event) {
        refreshLater();
    }

    /** 이벤트는 주민 목록이 바뀌기 전에도 오므로 다음 틱에 다시 그린다. */
    private void refreshLater() {
        plugin.getServer().getScheduler().runTask(plugin, service::refresh);
    }
}

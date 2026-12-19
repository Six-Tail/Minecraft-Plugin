package kr.kkori.kingdom.capital;

import com.palmergames.bukkit.towny.Towny;
import com.palmergames.bukkit.towny.TownyAPI;
import com.palmergames.bukkit.towny.TownyUniverse;
import com.palmergames.bukkit.towny.command.TownCommand;
import com.palmergames.bukkit.towny.exceptions.TownyException;
import com.palmergames.bukkit.towny.object.Coord;
import com.palmergames.bukkit.towny.object.Town;
import com.palmergames.bukkit.towny.object.TownBlock;
import com.palmergames.bukkit.towny.object.TownyPermission;
import com.palmergames.bukkit.towny.object.TownyPermission.ActionType;
import com.palmergames.bukkit.towny.object.TownyPermission.PermLevel;
import com.palmergames.bukkit.towny.object.TownyWorld;
import com.palmergames.bukkit.towny.object.WorldCoord;
import com.palmergames.bukkit.towny.utils.ResidentUtil;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/** 수도를 주민 없는 Towny 마을로 만들어 지킨다. Towny가 없는 서버에서는 이 클래스를 불러오면 안 된다. */
public final class TownyCapital implements CapitalLand {

    @Override
    public UUID claim(UUID id, String name, Location center, Set<Plot> plots, Player admin) throws Refused {
        Town town = id == null ? null : TownyAPI.getInstance().getTown(id);
        TownyWorld world = TownyAPI.getInstance().getTownyWorld(center.getWorld());
        if (world == null || !world.isUsingTowny() || !world.isClaimable()) {
            throw new Refused("이 월드는 수도로 삼을 수 없습니다.");
        }
        for (Plot plot : plots) {
            Town owner = at(center, plot).getTownOrNull();
            if (owner != null && !owner.equals(town)) {
                throw new Refused("%s의 땅과 겹칩니다. 더 떨어진 곳이나 더 작은 크기로 정하세요.".formatted(owner.getName().replace('_', ' ')));
            }
        }
        try {
            if (town == null) {
                town = TownCommand.newTown(world, name, ResidentUtil.createAndGetNPCResident(), Coord.parseCoord(center), center, admin);
                town.setBoard("함께 짓는 왕국의 수도");
            }
            for (Plot plot : plots) {
                WorldCoord coord = at(center, plot);
                if (!coord.hasTownBlock()) {
                    TownBlock block = new TownBlock(coord);
                    block.setTown(town);
                    block.setType(block.getType());
                    block.save();
                }
            }
            town.setBonusBlocks(plots.size());
            town.setHomeBlock(at(center, Plot.of(center)).getTownBlock());
            town.setSpawn(center);
            for (TownBlock block : List.copyOf(town.getTownBlocks())) {
                if (!world.equals(block.getWorld()) || !plots.contains(new Plot(block.getX(), block.getZ()))) {
                    TownyUniverse.getInstance().getDataSource().removeTownBlock(block);
                }
            }
            town.save();
        } catch (TownyException e) {
            throw new Refused("Towny가 거절했습니다. " + e.getMessage(admin));
        }
        Towny.getPlugin().resetCache();
        return town.getUUID();
    }

    @Override
    public boolean owns(UUID id, World world, Set<Plot> plots) {
        Town town = id == null ? null : TownyAPI.getInstance().getTown(id);
        return town != null && plots.stream().allMatch(plot -> town.equals(new WorldCoord(world, plot.x(), plot.z()).getTownOrNull()));
    }

    private static WorldCoord at(Location center, Plot plot) {
        return new WorldCoord(center.getWorld(), plot.x(), plot.z());
    }

    @Override
    public void open(UUID id, Set<Plot> plots) {
        Town town = id == null ? null : TownyAPI.getInstance().getTown(id);
        if (town == null) {
            return;
        }
        for (TownBlock block : town.getTownBlocks()) {
            boolean open = plots.contains(new Plot(block.getX(), block.getZ()));
            TownyPermission permissions = block.getPermissions();
            if (permissions.getOutsiderPerm(ActionType.BUILD) != open || !permissions.getOutsiderPerm(ActionType.SWITCH)) {
                for (PermLevel level : PermLevel.values()) {
                    permissions.set(level, ActionType.BUILD, open);
                    permissions.set(level, ActionType.DESTROY, open);
                    permissions.set(level, ActionType.ITEM_USE, open);
                    permissions.set(level, ActionType.SWITCH, true);
                }
                block.setChanged(true); // 마을의 기본 권한으로 되돌아가지 않게 한다
                block.save();
            }
        }
        Towny.getPlugin().resetCache();
    }
}

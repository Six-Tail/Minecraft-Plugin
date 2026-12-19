package kr.kkori.kingdom.capital;

import kr.kkori.kingdom.SaveFile;
import kr.kkori.kingdom.Text;
import kr.kkori.kingdom.capital.Capital.Phase;
import kr.kkori.kingdom.travel.Places;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.Set;

/** 수도의 땅. 평소에는 아무도 손대지 못하고, 건물을 짓는 동안 그 건물의 공사 구역만 모두에게 열린다. */
public final class CapitalArea {

    private static final int MAX_RADIUS = 15;
    private static final int GOLD = 0xFFD76A;
    private static final int GREEN = 0x6BE585;

    private final Plugin plugin;
    private final Capital capital;
    private final Places places;
    private final SaveFile file;
    private final CapitalLand land;
    private final String name;
    private final int radius;
    private final int zoneRadius;
    /** 지금 열려 있는 땅. 아직 맞추지 않았으면 null */
    private Set<Plot> opened;
    /** 공사 구역이 없다고 마지막으로 알린 건물 */
    private Goal reminded;

    /** @param land 땅을 지킬 수 없으면 null */
    public CapitalArea(Plugin plugin, ConfigurationSection config, Capital capital, Places places, SaveFile file, CapitalLand land) {
        this.plugin = plugin;
        this.capital = capital;
        this.places = places;
        this.file = file;
        this.land = land;
        this.name = config.getString("capital-land.name", "수도");
        this.radius = Math.clamp(config.getInt("capital-land.radius"), 0, MAX_RADIUS);
        this.zoneRadius = Math.clamp(config.getInt("capital-land.zone-radius"), 0, MAX_RADIUS);
    }

    public int radius() {
        return radius;
    }

    public int zoneRadius() {
        return zoneRadius;
    }

    public boolean isSet() {
        return places.capital() != null;
    }

    /** 수도 안인지. 땅을 지킬 수 없는 서버에서는 어디나 수도로 본다. */
    public boolean contains(Location at) {
        return land == null || land.owns(places.capitalTown(), at.getWorld(), Set.of(Plot.of(at)));
    }

    /** 관리자가 선 곳을 중심으로 수도를 정한다. 이미 있으면 옮긴다. */
    public void establish(Player admin, int radius) {
        Location center = admin.getLocation();
        Set<Plot> plots = Plot.square(Plot.of(center), Math.clamp(radius, 0, MAX_RADIUS));
        if (land != null) {
            try {
                places.setCapitalTown(land.claim(places.capitalTown(), name, center, plots, admin));
            } catch (CapitalLand.Refused e) {
                Text.send(admin, Text.FAIL + "%s", e.getMessage());
                return;
            }
        }
        places.setCapital(center);
        places.zones().values().removeIf(zone -> !plots.containsAll(zone)); // 수도 밖에 남은 공사 구역
        file.changed();
        opened = null;
        sync();
        int side = blocks(plots);
        Text.send(admin, Text.OK + "지금 선 곳을 중심으로 %s×%s칸을 수도로 정했습니다.", side, side);
        if (land == null) {
            Text.send(admin, Text.INFO + "Towny가 없어 땅은 보호되지 않습니다.");
        }
        Outline.show(plugin, admin, plots, GOLD);
    }

    /** 관리자가 선 곳을 지금 짓는 건물의 공사 구역으로 정한다. 재료를 모으는 동안 미리 정해 둘 수 있다. */
    public void setZone(Player admin, int radius) {
        Goal goal = capital.current();
        Location center = admin.getLocation();
        Set<Plot> plots = Plot.square(Plot.of(center), Math.clamp(radius, 0, MAX_RADIUS));
        Location capitalAt = places.capital();
        if (goal == null) {
            Text.send(admin, Text.FAIL + "모든 건물을 완공했습니다.");
        } else if (capitalAt == null) {
            Text.send(admin, Text.FAIL + "먼저 /왕국관리 수도위치 로 수도를 정하세요.");
        } else if (land != null && !land.owns(places.capitalTown(), center.getWorld(), plots)) {
            Text.send(admin, Text.FAIL + "공사 구역은 수도 안에 있어야 합니다. 수도의 가운데 쪽에서 정하거나 크기를 줄이세요.");
        } else {
            places.zones().put(goal.key(), plots);
            file.changed();
            sync();
            int side = blocks(plots);
            Text.send(admin, Text.OK + "<#FFD76A>%s<white>의 공사 구역을 %s×%s칸으로 정했습니다.", goal.name(), side, side);
            Outline.show(plugin, admin, plots, GREEN);
        }
    }

    private static int blocks(Set<Plot> square) {
        return (int) Math.sqrt(square.size()) * 16;
    }

    /** 지금 짓는 건물의 공사 구역. 정하지 않았으면 비어 있다. */
    private Set<Plot> zone() {
        Goal goal = capital.current();
        return goal == null ? Set.of() : places.zones().getOrDefault(goal.key(), Set.of());
    }

    /** 공사 구역의 한가운데 좌표. 정하지 않았으면 null */
    public String zoneText() {
        Set<Plot> zone = zone();
        if (zone.isEmpty()) {
            return null;
        }
        int x = (int) zone.stream().mapToInt(plot -> plot.x() * 16 + 8).average().orElse(0);
        int z = (int) zone.stream().mapToInt(plot -> plot.z() * 16 + 8).average().orElse(0);
        return "x " + x + ", z " + z;
    }

    /** 플레이어에게 공사 구역의 테두리를 잠시 보여 준다. */
    public void showZone(Player player) {
        String at = zoneText();
        if (at == null) {
            Text.send(player, Text.FAIL + "아직 공사 구역이 정해지지 않았습니다.");
            return;
        }
        Text.send(player, Text.INFO + "<#FFD76A>%s<white> 공사 구역은 <#FFD76A>%s<white> 근처입니다. 가까이 있으면 초록 테두리가 보입니다.",
                capital.current().name(), at);
        Outline.show(plugin, player, zone(), GREEN);
    }

    /** 진행 상황에 맞춰 공사 구역을 열거나 닫는다. */
    public void sync() {
        boolean building = capital.phase() == Phase.BUILDING;
        Set<Plot> wanted = building ? Set.copyOf(zone()) : Set.of();
        if (land != null && !wanted.equals(opened)) {
            land.open(places.capitalTown(), wanted);
            opened = wanted;
        }
        if (building && wanted.isEmpty() && capital.current() != reminded) {
            reminded = capital.current();
            Bukkit.getOnlinePlayers().stream().filter(player -> player.hasPermission("kingdom.admin")).forEach(admin ->
                    Text.send(admin, Text.INFO + "%s의 공사 구역이 없어 아무도 지을 수 없습니다. 지을 자리에 서서 <#FFD76A>/왕국관리 구역", reminded.name()));
        }
    }
}

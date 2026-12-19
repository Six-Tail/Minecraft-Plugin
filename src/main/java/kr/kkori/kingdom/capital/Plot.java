package kr.kkori.kingdom.capital;

import org.bukkit.Location;

import java.util.LinkedHashSet;
import java.util.Set;

/** 땅 한 칸(청크, 16×16블록) */
public record Plot(int x, int z) {

    public static Plot of(Location at) {
        return new Plot(at.getBlockX() >> 4, at.getBlockZ() >> 4);
    }

    /** center를 가운데에 둔 정사각형. radius가 0이면 한 칸, 1이면 3×3칸 */
    static Set<Plot> square(Plot center, int radius) {
        Set<Plot> plots = new LinkedHashSet<>();
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                plots.add(new Plot(center.x + x, center.z + z));
            }
        }
        return plots;
    }

    public String save() {
        return x + "," + z;
    }

    /** @throws IllegalArgumentException 읽을 수 없을 때 */
    public static Plot load(String text) {
        String[] parts = text.split(",");
        if (parts.length != 2) {
            throw new IllegalArgumentException("땅의 위치가 잘못되었습니다: " + text);
        }
        return new Plot(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]));
    }
}

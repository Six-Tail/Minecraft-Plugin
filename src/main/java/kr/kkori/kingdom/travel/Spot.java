package kr.kkori.kingdom.travel;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;

import java.util.Locale;

/** 이동할 곳을 글자로 저장하고 읽는다. */
public final class Spot {

    private Spot() {
    }

    public static String save(Location at) {
        return String.format(Locale.ROOT, "%s;%.3f;%.3f;%.3f;%.1f;%.1f", at.getWorld().getKey(), at.getX(), at.getY(), at.getZ(),
                at.getYaw(), at.getPitch());
    }

    /** @return 저장된 것이 없거나 월드가 사라졌으면 null */
    public static Location load(String text) {
        if (text == null) {
            return null;
        }
        String[] parts = text.split(";");
        NamespacedKey key = NamespacedKey.fromString(parts[0]);
        World world = key == null ? null : Bukkit.getWorld(key);
        if (world == null || parts.length != 6) {
            return null;
        }
        try {
            return new Location(world, Double.parseDouble(parts[1]), Double.parseDouble(parts[2]), Double.parseDouble(parts[3]),
                    Float.parseFloat(parts[4]), Float.parseFloat(parts[5]));
        } catch (NumberFormatException e) {
            return null;
        }
    }
}

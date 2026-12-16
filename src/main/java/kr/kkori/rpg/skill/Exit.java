package kr.kkori.rpg.skill;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.util.Locale;
import java.util.UUID;

/** 시네마틱이 끝나면 돌아갈 상태. 도중에 서버가 꺼져도 되돌릴 수 있게 글자로 저장한다. */
record Exit(GameMode mode, boolean allowFlight, boolean flying, Location home) {

    static Exit of(Player player, Location home) {
        return new Exit(player.getGameMode(), player.getAllowFlight(), player.isFlying(), home);
    }

    String save() {
        return String.format(Locale.ROOT, "%s;%b;%b;%s;%f;%f;%f;%f;%f", mode, allowFlight, flying, home.getWorld().getUID(),
                home.getX(), home.getY(), home.getZ(), home.getYaw(), home.getPitch());
    }

    /** @return 월드가 사라졌거나 읽을 수 없으면 null */
    static Exit load(String text) {
        String[] parts = text.split(";");
        try {
            World world = Bukkit.getWorld(UUID.fromString(parts[3]));
            return world == null ? null : new Exit(GameMode.valueOf(parts[0]), Boolean.parseBoolean(parts[1]),
                    Boolean.parseBoolean(parts[2]), new Location(world, Double.parseDouble(parts[4]), Double.parseDouble(parts[5]),
                    Double.parseDouble(parts[6]), Float.parseFloat(parts[7]), Float.parseFloat(parts[8])));
        } catch (IllegalArgumentException | ArrayIndexOutOfBoundsException e) {
            return null;
        }
    }

    /** 그사이 다른 이유로 게임 모드가 바뀌었으면 그 모드를 그대로 둔다. */
    void apply(Player player) {
        if (player.getGameMode() == GameMode.SPECTATOR) {
            player.setGameMode(mode);
            player.setAllowFlight(allowFlight);
            player.setFlying(flying && allowFlight);
        }
        if (!player.isDead()) {
            player.teleport(home);
        }
        player.setFallDistance(0);
    }
}

package kr.kkori.rpg.skill;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.WeatherType;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 큰 궁극기를 쓰는 동안 주변 플레이어에게 보이는 하늘만 바꾼다. 월드의 시간과 날씨는 그대로다. */
final class Sky {

    private static final double RANGE = 48;
    private static final long MIDNIGHT = 18000;
    private static final long DAY = 24000;
    private static final double FADE = 1 / 24.0;

    private static final class Veil {

        private final boolean night;
        private int end;
        /** 0이면 원래 하늘, 1이면 완전히 바뀐 하늘 */
        private double depth;

        private Veil(boolean night) {
            this.night = night;
        }
    }

    private final Plugin plugin;
    private final Map<UUID, Veil> veils = new HashMap<>();

    Sky(Plugin plugin) {
        this.plugin = plugin;
    }

    void start() {
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 1, 1);
    }

    /** 해가 빠르게 넘어가 밤이 된다. */
    void night(Location center, int ticks) {
        cover(center, ticks, true);
    }

    /** 먹구름이 끼고 비가 내린다. */
    void storm(Location center, int ticks) {
        cover(center, ticks, false);
    }

    private void cover(Location center, int ticks, boolean night) {
        if (center.getWorld().getEnvironment() != World.Environment.NORMAL) {
            return;
        }
        int end = Bukkit.getCurrentTick() + ticks;
        for (Player player : center.getNearbyPlayers(RANGE)) {
            Veil veil = veils.get(player.getUniqueId());
            if (veil != null) { // 겹쳐 쓰면 먼저 바뀐 하늘을 더 오래 유지한다
                veil.end = Math.max(veil.end, end);
            } else if (player.getPlayerWeather() == null && player.isPlayerTimeRelative() && player.getPlayerTimeOffset() == 0) {
                veil = new Veil(night);
                veil.end = end;
                veils.put(player.getUniqueId(), veil);
                if (!night) {
                    player.setPlayerWeather(WeatherType.DOWNFALL);
                }
            }
        }
    }

    private void tick() {
        int now = Bukkit.getCurrentTick();
        veils.entrySet().removeIf(entry -> {
            Player player = Bukkit.getPlayer(entry.getKey());
            Veil veil = entry.getValue();
            if (player == null) {
                return true;
            }
            boolean over = now >= veil.end;
            if (!veil.night) {
                if (over) {
                    player.resetPlayerWeather();
                }
                return over;
            }
            double before = veil.depth;
            veil.depth = Math.clamp(before + (over ? -FADE : FADE), 0, 1);
            if (veil.depth == 0) {
                player.resetPlayerTime();
                return true;
            }
            if (veil.depth != before) {
                long time = player.getWorld().getTime();
                long away = Math.floorMod(MIDNIGHT - time + DAY / 2, DAY) - DAY / 2; // 가까운 쪽으로 돌린다
                double smooth = veil.depth * veil.depth * (3 - 2 * veil.depth);
                player.setPlayerTime(Math.floorMod(time + Math.round(away * smooth), DAY), false);
            }
            return false;
        });
    }

    void restoreAll() {
        veils.forEach((id, veil) -> {
            Player player = Bukkit.getPlayer(id);
            if (player != null) {
                player.resetPlayerTime();
                player.resetPlayerWeather();
            }
        });
        veils.clear();
    }
}

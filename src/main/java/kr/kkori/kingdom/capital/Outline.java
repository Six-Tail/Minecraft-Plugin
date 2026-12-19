package kr.kkori.kingdom.capital;

import org.bukkit.Color;
import org.bukkit.Particle;
import org.bukkit.Particle.DustOptions;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.Set;

/** 땅의 테두리를 한 사람에게만 잠시 그려 준다. */
final class Outline {

    private static final int ROUNDS = 30;
    private static final int PERIOD = 10;
    private static final double VISIBLE = 40;

    private Outline() {
    }

    static void show(Plugin plugin, Player player, Set<Plot> plots, int color) {
        DustOptions dust = new DustOptions(Color.fromRGB(color), 1.6f);
        World world = player.getWorld();
        new BukkitRunnable() {
            private int left = ROUNDS;

            @Override
            public void run() {
                if (left-- == 0 || !player.isOnline() || player.getWorld() != world) {
                    cancel();
                    return;
                }
                for (Plot plot : plots) {
                    int x = plot.x() * 16;
                    int z = plot.z() * 16;
                    for (int step = 0; step < 16; step++) {
                        dot(plots, new Plot(plot.x(), plot.z() - 1), x + step + 0.5, z);
                        dot(plots, new Plot(plot.x(), plot.z() + 1), x + step + 0.5, z + 16);
                        dot(plots, new Plot(plot.x() - 1, plot.z()), x, z + step + 0.5);
                        dot(plots, new Plot(plot.x() + 1, plot.z()), x + 16, z + step + 0.5);
                    }
                }
            }

            /** 이웃한 땅도 포함되어 있으면 테두리가 아니다. */
            private void dot(Set<Plot> all, Plot neighbor, double x, double z) {
                double dx = x - player.getX();
                double dz = z - player.getZ();
                if (!all.contains(neighbor) && dx * dx + dz * dz < VISIBLE * VISIBLE) {
                    for (int up = 0; up < 3; up++) {
                        player.spawnParticle(Particle.DUST, x, player.getY() + 0.4 + up * 0.9, z, 1, 0, 0, 0, 0, dust);
                    }
                }
            }
        }.runTaskTimer(plugin, 0, PERIOD);
    }
}

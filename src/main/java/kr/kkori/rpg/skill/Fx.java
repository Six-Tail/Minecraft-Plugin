package kr.kkori.rpg.skill;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Particle.DustOptions;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

/** 스킬의 입자, 소리, 움직임 도우미 */
final class Fx {

    interface Step {

        /** @return 계속하려면 true */
        boolean run();
    }

    interface PointAction {

        void at(Location point);
    }

    private Fx() {
    }

    /** 바로 한 번 실행하고, 그 뒤로 매 틱 실행한다. 모두 합쳐 최대 times번 */
    static void repeat(Plugin plugin, int times, Step step) {
        if (!step.run() || times <= 1) {
            return;
        }
        new BukkitRunnable() {
            private int left = times - 1;

            @Override
            public void run() {
                if (!step.run() || --left <= 0) {
                    cancel();
                }
            }
        }.runTaskTimer(plugin, 1, 1);
    }

    static void ring(Location center, double radius, int points, PointAction action) {
        for (int i = 0; i < points; i++) {
            double angle = Math.TAU * i / points;
            action.at(center.clone().add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius));
        }
    }

    static void particle(Location at, Particle particle, int count, double spread, double speed) {
        at.getWorld().spawnParticle(particle, at, count, spread, spread, spread, speed);
    }

    static void dust(Location at, int color, int count, double spread) {
        at.getWorld().spawnParticle(Particle.DUST, at, count, spread, spread, spread, 0,
                new DustOptions(Color.fromRGB(color), 1.1f));
    }

    static void sound(Location at, Sound sound, double volume, double pitch) {
        at.getWorld().playSound(at, sound, (float) volume, (float) pitch);
    }

    /** 바라보는 방향에서 위아래를 뺀 것 */
    static Vector forward(Player player) {
        double yaw = Math.toRadians(player.getLocation().getYaw());
        return new Vector(-Math.sin(yaw), 0, Math.cos(yaw));
    }

    static Location middle(LivingEntity entity) {
        return entity.getLocation().add(0, entity.getHeight() / 2, 0);
    }

    /** from에서 멀어지게 민다. 밀치기 저항이 있으면 덜 밀린다. */
    static void push(LivingEntity target, Location from, double strength, double up) {
        Vector away = target.getLocation().toVector().subtract(from.toVector()).setY(0);
        if (away.lengthSquared() > 1e-4) {
            away.normalize().multiply(strength);
        }
        AttributeInstance resistance = target.getAttribute(Attribute.KNOCKBACK_RESISTANCE);
        double kept = 1 - Math.clamp(resistance == null ? 0 : resistance.getValue(), 0, 1);
        target.setVelocity(away.setY(up).multiply(kept));
    }
}

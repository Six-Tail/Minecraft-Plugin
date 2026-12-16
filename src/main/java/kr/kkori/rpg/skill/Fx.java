package kr.kkori.rpg.skill;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Particle.DustOptions;
import org.bukkit.Particle.DustTransition;
import org.bukkit.Particle.Trail;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Entity;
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

    /** 구름 입자는 눈앞에 있으면 화면을 다 덮으므로, 누군가의 눈에 너무 가까우면 띄우지 않는다. */
    private static boolean blinds(Location at, Particle particle) {
        if (particle != Particle.CLOUD) {
            return false;
        }
        for (Player player : at.getWorld().getPlayers()) {
            Entity camera = player.getSpectatorTarget();
            if ((camera == null ? player.getEyeLocation() : camera.getLocation()).distanceSquared(at) < 4.8) {
                return true;
            }
        }
        return false;
    }

    static void particle(Location at, Particle particle, int count, double spread, double speed) {
        if (blinds(at, particle)) {
            return;
        }
        at.getWorld().spawnParticle(particle, at, count, spread, spread, spread, speed);
    }

    static void dust(Location at, int color, int count, double spread) {
        at.getWorld().spawnParticle(Particle.DUST, at, count, spread, spread, spread, 0,
                new DustOptions(Color.fromRGB(color), 1.1f));
    }

    /** 색이 바뀌며 사라지는 큰 빛 알갱이 */
    static void glow(Location at, int from, int to, double size, int count, double spread) {
        at.getWorld().spawnParticle(Particle.DUST_COLOR_TRANSITION, at, count, spread, spread, spread, 0,
                new DustTransition(Color.fromRGB(from), Color.fromRGB(to), (float) size));
    }

    /** 정해진 방향으로 날아가는 입자 하나 */
    static void drift(Location at, Particle particle, Vector speed) {
        if (blinds(at, particle)) {
            return;
        }
        at.getWorld().spawnParticle(particle, at, 0, speed.getX(), speed.getY(), speed.getZ(), 1);
    }

    /** 폭발 고리 하나. size는 반지름이고 바닐라의 폭발은 2 */
    static void puff(Location at, double size) {
        drift(at, Particle.EXPLOSION, new Vector(2 - size, 0, 0)); // 이 입자는 가로 속도를 작아지는 정도로 읽는다
    }

    /** 주위를 한순간 밝히는 빛 */
    static void flash(Location at, int color) {
        at.getWorld().spawnParticle(Particle.FLASH, at, 1, 0, 0, 0, 0, Color.fromRGB(color));
    }

    /** 흩어져 있던 빛이 center로 모여든다. */
    static void gather(Location center, double radius, int color, int count) {
        for (int i = 0; i < count; i++) {
            Vector away = Vector.getRandom().subtract(new Vector(0.5, 0.35, 0.5)).normalize().multiply(radius);
            center.getWorld().spawnParticle(Particle.TRAIL, center.clone().add(away), 1, 0, 0, 0, 0,
                    new Trail(center, Color.fromRGB(color), 10 + i % 8));
        }
    }

    static void sound(Location at, Sound sound, double volume, double pitch) {
        at.getWorld().playSound(at, sound, (float) volume, (float) pitch);
    }

    /** 바라보는 방향에서 위아래를 뺀 것 */
    static Vector forward(Player player) {
        double yaw = Math.toRadians(player.getLocation().getYaw());
        return new Vector(-Math.sin(yaw), 0, Math.cos(yaw));
    }

    /** 앞을 보았을 때의 오른쪽 */
    static Vector side(Vector forward) {
        Vector side = new Vector(-forward.getZ(), 0, forward.getX());
        return side.lengthSquared() < 1e-6 ? new Vector(1, 0, 0) : side.normalize();
    }

    /** from에서 via 쪽으로 휘었다가 to에 닿는 길. along은 0에서 1까지 */
    static Location curve(Location from, Location via, Location to, double along) {
        double t = Math.clamp(along, 0, 1);
        double rest = 1 - t;
        return from.toVector().multiply(rest * rest).add(via.toVector().multiply(2 * rest * t)).add(to.toVector().multiply(t * t))
                .toLocation(from.getWorld());
    }

    /** 천천히 시작해 천천히 끝나는 진행 */
    static double smooth(double along) {
        double t = Math.clamp(along, 0, 1);
        return t * t * (3 - 2 * t);
    }

    static double random(double from, double to) {
        return from + Math.random() * (to - from);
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

package kr.kkori.rpg.skill;

import kr.kkori.rpg.combat.CombatListener;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/** 백호의 도끼와 청룡의 검의 스킬 */
final class StormArts extends Arts {

    private static final int TIGER_COLOR = 0xEAF6FF;
    private static final int DRAGON_COLOR = 0x2FE0C0;
    private static final int THUNDER_COLOR = 0x8FD8FF;
    private static final int HUNT_TICKS = 200;

    private final Passives passives;

    StormArts(Plugin plugin, CombatListener combat, Passives passives) {
        super(plugin, combat);
        this.passives = passives;
    }

    // 백호

    void claw(Cast cast) {
        Player player = cast.player();
        int[] count = {0};
        Fx.repeat(plugin, 7, () -> {
            if (cast.isOver()) {
                return false;
            }
            if (count[0] % 3 == 0) {
                Location eye = player.getEyeLocation().subtract(0, 0.3, 0);
                Vector direction = eye.getDirection();
                Vector side = new Vector(-direction.getZ(), 0, direction.getX()).normalize();
                double slant = count[0] % 2 == 0 ? 1 : -1;
                Location center = eye.clone().add(direction.clone().multiply(2));
                for (int line = -1; line <= 1; line++) { // 비스듬한 발톱 자국 세 줄
                    for (double along = -1; along <= 1; along += 0.2) {
                        Fx.dust(center.clone().add(side.clone().multiply(line * 0.5 + along * 0.6 * slant)).add(0, along, 0),
                                TIGER_COLOR, 1, 0.01);
                    }
                }
                Fx.sound(center, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 0.8, 1.6);
                hitAround(cast, center, 1.8);
            }
            count[0]++;
            return true;
        });
    }

    void roar(Cast cast) {
        Player player = cast.player();
        Location center = player.getLocation().add(0, 1, 0);
        Fx.sound(center, Sound.ENTITY_RAVAGER_ROAR, 1.2, 1.1);
        wave(center, 6, TIGER_COLOR);
        for (LivingEntity target : hitAround(cast, center, 6)) {
            Fx.push(target, center, 1.1, 0.35);
            target.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 100, 1));
        }
    }

    /** center에서 바깥으로 퍼지는 고리 */
    private void wave(Location center, double radius, int color) {
        double[] now = {0.8};
        Fx.repeat(plugin, (int) Math.ceil(radius / 1.2), () -> {
            Fx.ring(center, now[0], (int) (now[0] * 9), point -> Fx.dust(point, color, 1, 0.05));
            now[0] += 1.2;
            return true;
        });
    }

    void descent(Cast cast) {
        Player player = cast.player();
        player.setVelocity(Fx.forward(player).multiply(1.1).setY(0.95));
        Fx.sound(player.getLocation(), Sound.ENTITY_BREEZE_JUMP, 1, 0.7);
        int[] tick = {0};
        Fx.repeat(plugin, 45, () -> {
            if (cast.isOver()) {
                return false;
            }
            player.setFallDistance(0);
            Location at = player.getLocation();
            Fx.dust(at.clone().add(0, 1, 0), TIGER_COLOR, 10, 0.5);
            boolean landed = tick[0] > 6 && (player.isOnGround() || player.isInWater());
            if (tick[0] == 16 && !landed) {
                player.setVelocity(player.getVelocity().setY(-1.6)); // 정점에서 내리꽂는다
            }
            if (landed || ++tick[0] == 45) {
                Fx.particle(at.clone().add(0, 0.5, 0), Particle.EXPLOSION, 8, 2, 0);
                Fx.sound(at, Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 1.2, 0.7);
                Fx.sound(at, Sound.ENTITY_RAVAGER_ROAR, 0.8, 0.8);
                wave(at.clone().add(0, 0.3, 0), 7, TIGER_COLOR);
                for (LivingEntity target : hitAround(cast, at.clone().add(0, 0.5, 0), 6)) {
                    Fx.push(target, at, 0.5, 0.8);
                }
                return false;
            }
            return true;
        });
    }

    void hunt(Cast cast) {
        Player player = cast.player();
        passives.give(player, Passives.Buff.HUNT, HUNT_TICKS);
        player.addPotionEffect(new PotionEffect(PotionEffectType.HASTE, HUNT_TICKS, 4, false, true));
        player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, HUNT_TICKS, 1, false, true));
        Fx.sound(player.getLocation(), Sound.ENTITY_WOLF_GROWL, 1.2, 0.6);
        Fx.sound(player.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 0.7, 0.8);
        Fx.repeat(plugin, HUNT_TICKS, () -> {
            if (cast.isOver() || !passives.has(player, Passives.Buff.HUNT)) {
                return false;
            }
            Fx.dust(player.getLocation().add(0, 0.9, 0), 0xC81E3A, 1, 0.4);
            Fx.dust(player.getLocation().add(0, 0.9, 0), TIGER_COLOR, 1, 0.4);
            return true;
        });
    }

    // 청룡

    void chainLightning(Cast cast) {
        Player player = cast.player();
        Location hand = player.getEyeLocation().subtract(0, 0.4, 0);
        LivingEntity target = Targets.aimed(player, 6);
        Set<LivingEntity> done = new HashSet<>();
        Location from = hand.clone().add(hand.getDirection().multiply(0.8));
        if (target == null) { // 허공에 휘두르면 앞으로 짧게 뻗는다
            bolt(from, hand.clone().add(hand.getDirection().multiply(5)));
        }
        for (int jump = 0; jump < 4 && target != null; jump++) {
            Location to = Fx.middle(target);
            bolt(from, to);
            Fx.particle(to, Particle.ELECTRIC_SPARK, 12, 0.3, 0.1);
            hit(cast, target);
            done.add(target);
            from = to;
            target = Targets.around(player, to, 5).stream().filter(next -> !done.contains(next))
                    .min(Comparator.comparingDouble(next -> next.getLocation().distanceSquared(to))).orElse(null);
        }
        Fx.sound(hand, Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 0.4, 1.9);
    }

    /** 두 점을 잇는 지그재그 번개 */
    private static void bolt(Location from, Location to) {
        Vector line = to.toVector().subtract(from.toVector());
        int steps = Math.max(3, (int) (line.length() * 5));
        double x = 0;
        double y = 0;
        for (int i = 0; i <= steps; i++) {
            if (i % 3 == 0) {
                x = ThreadLocalRandom.current().nextDouble(-0.22, 0.22);
                y = ThreadLocalRandom.current().nextDouble(-0.22, 0.22);
            }
            Fx.dust(from.clone().add(line.clone().multiply((double) i / steps)).add(x, y, x), THUNDER_COLOR, 1, 0.01);
        }
    }

    void waterspout(Cast cast) {
        Player player = cast.player();
        Location center = aimedGround(player, 14);
        Fx.sound(center, Sound.ENTITY_PLAYER_SPLASH_HIGH_SPEED, 1, 0.7);
        Fx.sound(center, Sound.ENTITY_BREEZE_WIND_BURST, 1, 0.7);
        int[] tick = {0};
        Fx.repeat(plugin, 21, () -> {
            if (!player.isOnline()) {
                return false;
            }
            for (double height = 0; height < 5; height += 0.4) { // 위로 갈수록 넓어지는 소용돌이
                double angle = tick[0] * 0.7 + height * 1.4;
                double radius = 0.5 + height * 0.35;
                Location point = center.clone().add(Math.cos(angle) * radius, height, Math.sin(angle) * radius);
                Fx.dust(point, DRAGON_COLOR, 1, 0.05);
                Fx.particle(point, Particle.SPLASH, 2, 0.1, 0);
            }
            List<LivingEntity> targets = Targets.around(player, center, 5.5);
            if (tick[0]++ == 20) {
                for (LivingEntity target : targets) {
                    hit(cast, target);
                    Fx.push(target, center, 0.1, 1);
                }
                Fx.sound(center, Sound.ENTITY_PLAYER_SPLASH_HIGH_SPEED, 1.2, 1.2);
                return false;
            }
            for (LivingEntity target : targets) {
                Vector pull = center.toVector().subtract(target.getLocation().toVector()).setY(0);
                if (pull.lengthSquared() > 0.5) {
                    target.setVelocity(pull.normalize().multiply(0.35).setY(target.getVelocity().getY()));
                }
            }
            return true;
        });
    }

    void ascension(Cast cast) {
        Player player = cast.player();
        Location center = aimedGround(player, 20);
        Fx.sound(center, Sound.ENTITY_ENDER_DRAGON_GROWL, 1, 1.3);
        int[] tick = {0};
        Fx.repeat(plugin, 36, () -> {
            if (!player.isOnline()) {
                return false;
            }
            double head = tick[0] * 0.42;
            for (double back = 0; back < 5; back += 0.25) { // 몸을 감으며 솟구치는 용
                double height = head - back;
                if (height < 0) {
                    break;
                }
                double angle = height * 1.1;
                double radius = 2.6 - Math.min(1.6, height * 0.12);
                Location point = center.clone().add(Math.cos(angle) * radius, height, Math.sin(angle) * radius);
                Fx.dust(point, DRAGON_COLOR, back < 1 ? 6 : 3, back < 1 ? 0.3 : 0.15);
                if (back == 0) {
                    Fx.particle(point, Particle.END_ROD, 4, 0.25, 0.02);
                }
            }
            if (tick[0]++ % 6 == 0) {
                Fx.sound(center, Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 0.5, 1.5);
                for (LivingEntity target : hitAround(cast, center.clone().add(0, 1.5, 0), 4.5)) {
                    Fx.push(target, center, 0, 0.45);
                }
            }
            return true;
        });
    }

    void judgment(Cast cast) {
        Player player = cast.player();
        Fx.sound(player.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 1, 0.7);
        int[] tick = {0};
        Fx.repeat(plugin, 60, () -> {
            if (cast.isOver()) {
                return false;
            }
            if (tick[0]++ % 6 != 0) {
                return true;
            }
            Location center = player.getLocation();
            List<LivingEntity> targets = Targets.around(player, center, 9);
            ThreadLocalRandom random = ThreadLocalRandom.current();
            Location point = targets.isEmpty() ? center.clone().add(random.nextDouble(-8, 8), 0, random.nextDouble(-8, 8))
                    : targets.get(random.nextInt(targets.size())).getLocation();
            point.getWorld().strikeLightningEffect(point);
            bolt(point.clone().add(0, 9, 0), point);
            Fx.particle(point.clone().add(0, 0.5, 0), Particle.ELECTRIC_SPARK, 30, 0.8, 0.3);
            hitAround(cast, point.clone().add(0, 0.5, 0), 2.5);
            return true;
        });
    }
}

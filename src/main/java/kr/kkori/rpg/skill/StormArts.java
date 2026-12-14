package kr.kkori.rpg.skill;

import kr.kkori.rpg.combat.CombatListener;
import org.bukkit.Color;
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

    private static final int BLOOD_COLOR = 0xC81E3A;
    private static final int HUNT_TICKS = 200;
    /** 청룡이 솟아오르는 시간과 내리꽂히는 시간 */
    private static final int RISE = 38;
    private static final int DIVE = 8;

    private final Passives passives;

    StormArts(Plugin plugin, CombatListener combat, Visuals visuals, Passives passives) {
        super(plugin, combat, visuals);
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
                Location eye = player.getEyeLocation().subtract(0, 0.4, 0);
                Vector direction = eye.getDirection();
                Location center = eye.clone().add(direction.clone().multiply(2));
                strokes.claws(eye, direction, count[0] % 2 != 0 ? -50 : 50, 2.5, 0.42, 2, cast.color());
                Fx.particle(center, Particle.CLOUD, 4, 0.5, 0.06);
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
        Location eye = player.getEyeLocation().subtract(0, 0.4, 0);
        Vector direction = eye.getDirection();
        for (int ring = 0; ring < 5; ring++) { // 거듭 퍼지는 포효
            double away = 1.5 + ring * 1.3;
            double size = 0.7 + ring * 0.45;
            visuals.later(ring, () -> strokes.hoop(eye.clone().add(direction.clone().multiply(away)), direction, size, cast.color()));
        }
        strokes.wave(player.getLocation(), 6.5, 6, cast.color());
        visuals.later(4, () -> strokes.wave(player.getLocation(), 5, 5, cast.color()));
        strokes.burst(center, Particle.CLOUD, 40, 0.5);
        Fx.particle(center.clone().add(direction), Particle.SONIC_BOOM, 1, 0, 0);
        Fx.particle(player.getLocation(), Particle.GUST_EMITTER_SMALL, 1, 0, 0);
        for (LivingEntity target : hitAround(cast, center, 6)) {
            Fx.push(target, center, 1.1, 0.35);
            target.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 100, 1));
        }
    }

    void descent(Cast cast) {
        Player player = cast.player();
        player.setVelocity(Fx.forward(player).multiply(1.1).setY(0.95));
        Fx.sound(player.getLocation(), Sound.ENTITY_BREEZE_JUMP, 1, 0.7);
        Fx.sound(player.getLocation(), Sound.ENTITY_RAVAGER_ROAR, 0.8, 1.3);
        strokes.burst(player.getLocation().add(0, 0.3, 0), Particle.CLOUD, 30, 0.4);
        Fx.particle(player.getLocation(), Particle.GUST, 2, 0.3, 0);
        int[] tick = {0};
        Fx.repeat(plugin, 45, () -> {
            if (cast.isOver()) {
                return false;
            }
            player.setFallDistance(0);
            Location at = player.getLocation();
            for (int strand = 0; strand < 3; strand++) { // 몸을 휘감는 바람
                double angle = tick[0] * 0.7 + Math.TAU * strand / 3;
                Fx.glow(at.clone().add(Math.cos(angle) * 1.1, 0.3 + strand * 0.6, Math.sin(angle) * 1.1), cast.color().core(),
                        cast.color().main(), 1.6, 3, 0.1);
            }
            Fx.particle(at.clone().add(0, 0.6, 0), Particle.CLOUD, 5, 0.4, 0.03);
            boolean landed = tick[0] > 6 && (player.isOnGround() || player.isInWater());
            if (tick[0] == 16 && !landed) {
                player.setVelocity(player.getVelocity().setY(-1.6)); // 정점에서 내리꽂는다
            }
            if (landed || ++tick[0] == 45) {
                pounce(cast, at, Fx.forward(player));
                for (LivingEntity target : hitAround(cast, at.clone().add(0, 0.5, 0), 6)) {
                    Fx.push(target, at, 0.5, 0.8);
                }
                return false;
            }
            return true;
        });
    }

    /** 내려앉은 자리를 호랑이의 거대한 발톱이 세 번 할퀸다. */
    private void pounce(Cast cast, Location at, Vector forward) {
        climax(cast, at, 6.5, 6);
        Fx.particle(at, Particle.GUST_EMITTER_LARGE, 1, 0, 0);
        strokes.circle(at::clone, 6, 30, cast.color());
        Location paw = at.clone().add(0, 1.2, 0);
        for (int swipe = 0; swipe < 3; swipe++) {
            double tilt = swipe == 0 ? 90 : swipe == 1 ? 40 : -40;
            visuals.later(swipe * 3, () -> {
                strokes.claws(paw, forward, tilt, 6, 1.3, 3, cast.color());
                Fx.sound(at, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.2, 0.6);
            });
        }
        for (int i = 0; i < 12; i++) { // 사방으로 밀려나 솟은 땅
            double angle = Math.TAU * i / 12;
            Vector out = new Vector(Math.cos(angle), 0, Math.sin(angle));
            Location edge = at.clone().add(out.clone().multiply(4.5));
            visuals.spike(edge, Visuals.ground(edge), Fx.random(0.5, 0.9), Fx.random(0.9, 1.9), out.multiply(0.8), 1, 18);
        }
        Fx.sound(at, Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 1.2, 0.7);
        Fx.sound(at, Sound.ENTITY_RAVAGER_ROAR, 1, 0.7);
    }

    void hunt(Cast cast) {
        Player player = cast.player();
        passives.give(player, Passives.Buff.HUNT, HUNT_TICKS);
        player.addPotionEffect(new PotionEffect(PotionEffectType.HASTE, HUNT_TICKS, 4, false, true));
        player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, HUNT_TICKS, 1, false, true));
        Location ground = player.getLocation();
        Location chest = ground.clone().add(0, 1.2, 0);
        Vector forward = Fx.forward(player);
        Fx.sound(ground, Sound.ENTITY_WOLF_GROWL, 1.2, 0.6);
        Fx.sound(ground, Sound.ENTITY_RAVAGER_ROAR, 0.9, 0.8);
        Fx.sound(ground, Sound.BLOCK_BEACON_POWER_SELECT, 0.7, 0.8);
        visuals.light(ground, 26, 2.6, 6, cast.color());
        for (int i = 0; i < 3; i++) {
            Vector out = forward.clone().rotateAroundY(Math.PI + (i - 1) * 1.1).multiply(4);
            boolean loud = i == 0;
            visuals.later(i * 2, () -> visuals.lightning(ground.clone().add(out), loud));
        }
        strokes.wave(ground, 8, 8, cast.color());
        strokes.burst(chest, Particle.CLOUD, 40, 0.5);
        strokes.claws(chest, forward, 50, 4.5, 0.9, 3, cast.color());
        visuals.later(4, () -> strokes.claws(chest, forward, -50, 4.5, 0.9, 3, cast.color()));
        moon(ground.clone().add(forward.clone().multiply(8)).add(0, 6, 0), forward, cast.color());
        strokes.circle(player::getLocation, 1.6, HUNT_TICKS, cast.color());
        int[] tick = {0};
        Fx.repeat(plugin, HUNT_TICKS, () -> {
            if (cast.isOver() || !passives.has(player, Passives.Buff.HUNT)) {
                return false;
            }
            double angle = tick[0]++ * 0.4;
            for (int way : new int[] {0, 1}) { // 핏빛과 흰빛이 엇갈려 돈다
                double turn = angle + way * Math.PI;
                Location point = player.getLocation().add(Math.cos(turn) * 0.8, 0.9 + Math.sin(angle * 0.7 + way) * 0.7, Math.sin(turn) * 0.8);
                Fx.glow(point, way == 0 ? BLOOD_COLOR : cast.color().core(), way == 0 ? 0x3A0010 : cast.color().main(), 1.4, 1, 0.04);
            }
            Fx.glow(player.getLocation().add(0, 0.2, 0), BLOOD_COLOR, 0x3A0010, 1.3, 1, 0.3);
            return true;
        });
    }

    /** 사냥이 시작될 때 떠오르는 핏빛 초승달 */
    private void moon(Location center, Vector forward, Palette color) {
        Frame frame = Frame.of(forward);
        Fx.repeat(plugin, 24, () -> {
            for (int i = 0; i < 22; i++) {
                double bend = Fx.random(-2.2, 2.2);
                double away = 2.6 - Math.random() * 1.1 * Math.cos(bend / 2.2 * Math.PI / 2);
                Fx.glow(frame.at(center, -Math.cos(bend) * away, -Math.sin(bend) * away, 0), color.core(), BLOOD_COLOR, 1.8, 1, 0.02);
            }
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
            strokes.bolt(from, hand.clone().add(hand.getDirection().multiply(5)), cast.color());
        }
        for (int jump = 0; jump < 4 && target != null; jump++) {
            Location to = Fx.middle(target);
            strokes.bolt(from, to, cast.color());
            Fx.particle(to, Particle.ELECTRIC_SPARK, 18, 0.3, 0.4);
            hit(cast, target);
            done.add(target);
            from = to;
            target = Targets.around(player, to, 5).stream().filter(next -> !done.contains(next))
                    .min(Comparator.comparingDouble(next -> next.getLocation().distanceSquared(to))).orElse(null);
        }
        Fx.sound(hand, Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 0.4, 1.9);
    }

    void waterspout(Cast cast) {
        Player player = cast.player();
        Location center = aimedGround(player, 14);
        Fx.sound(center, Sound.ENTITY_PLAYER_SPLASH_HIGH_SPEED, 1, 0.7);
        Fx.sound(center, Sound.ENTITY_BREEZE_WIND_BURST, 1, 0.7);
        strokes.circle(center::clone, 4.5, 22, cast.color());
        int[] tick = {0};
        Fx.repeat(plugin, 21, () -> {
            if (!player.isOnline()) {
                return false;
            }
            double grown = Math.min(1, (tick[0] + 4) / 12.0);
            strokes.vortex(center, 0.5, 3 * grown, 6.5 * grown, tick[0] * 0.6, 3, cast.color());
            Fx.ring(center.clone().add(0, 0.2, 0), 2.6, 5, point -> { // 물이 안으로 빨려 든다
                Fx.particle(point, Particle.SPLASH, 4, 0.4, 0);
                Fx.drift(point, Particle.CLOUD, center.toVector().subtract(point.toVector()).multiply(0.06).setY(0.12));
            });
            List<LivingEntity> targets = Targets.around(player, center, 5.5);
            if (tick[0]++ == 20) {
                for (LivingEntity target : targets) {
                    hit(cast, target);
                    Fx.push(target, center, 0.1, 1);
                }
                strokes.wave(center, 5.5, 6, cast.color());
                strokes.nova(center.clone().add(0, 1, 0), 3.5, 4, cast.color());
                strokes.burst(center.clone().add(0, 1, 0), Particle.CLOUD, 30, 0.45);
                visuals.lightning(center, true);
                Fx.ring(center.clone().add(0, 1, 0), 1.6, 4, point -> Fx.particle(point, Particle.EXPLOSION, 1, 0.2, 0));
                Fx.particle(center.clone().add(0, 1, 0), Particle.SPLASH, 120, 1.5, 0.5);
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
        Fx.sound(center, Sound.ENTITY_ENDER_DRAGON_GROWL, 1.2, 1.2);
        Fx.sound(center, Sound.ENTITY_PLAYER_SPLASH_HIGH_SPEED, 1, 0.6);
        strokes.circle(center::clone, 5.5, RISE + DIVE + 12, cast.color());
        strokes.wave(center, 5.5, 6, cast.color());
        visuals.debris(center, 12, 2.5, 1.1);
        Visuals.DragonHead head = visuals.new DragonHead(center, new Vector(0, 1, 0), 3, Color.fromRGB(cast.color().main()));
        strokes.dragon(time -> soar(center, time), RISE + DIVE, 1.9, cast.color(), (at, direction) -> {
            head.moveTo(at.clone().add(direction.clone().multiply(1.2)), direction);
            strokes.burst(at, Particle.CLOUD, 4, 0.12);
            Fx.particle(at, Particle.END_ROD, 3, 0.4, 0.03);
        });
        visuals.later(RISE + DIVE, head::end);
        int[] tick = {0};
        Fx.repeat(plugin, RISE + DIVE + 1, () -> {
            if (!player.isOnline()) {
                return false;
            }
            int time = tick[0]++;
            if (time == RISE) {
                Fx.sound(center, Sound.ENTITY_ENDER_DRAGON_GROWL, 1.4, 0.8);
            }
            if (time == RISE + DIVE) { // 하늘 끝까지 오른 용이 거꾸로 내리꽂힌다
                climax(cast, center, 7, 8);
                Fx.particle(center.clone().add(0, 1, 0), Particle.SPLASH, 150, 2.5, 0.5);
                for (LivingEntity target : hitAround(cast.times(3), center.clone().add(0, 1, 0), 6.5)) {
                    Fx.push(target, center, 0.7, 0.8);
                }
                return false;
            }
            if (time % 6 == 0 && time < 36) {
                double turn = Fx.random(0, Math.TAU);
                visuals.lightning(center.clone().add(Math.cos(turn) * 3.5, 0, Math.sin(turn) * 3.5), time == 0);
                Fx.sound(center, Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 0.6, 1.4);
                strokes.wave(center, 4.5, 4, cast.color());
                for (LivingEntity target : hitAround(cast, center.clone().add(0, 1.5, 0), 4.5)) {
                    Fx.push(target, center, 0, 0.45);
                }
            }
            return true;
        });
    }

    /** 땅을 휘감으며 나선으로 오르다가 꼭대기에서 몸을 돌려 떨어지는 용의 길 */
    private static Location soar(Location center, double time) {
        double up = Math.min(1, time / RISE);
        double fall = Math.clamp((time - RISE) / DIVE, 0, 1.1);
        double angle = up * Math.TAU * 2.6 + fall;
        double radius = (3.8 - up * 1.6) * Math.max(0, 1 - fall);
        double height = (0.6 + up * up * 15) * (1 - Math.min(1, fall * fall)) + Math.sin(Math.min(1, fall) * Math.PI) * 1.5;
        return center.clone().add(Math.cos(angle) * radius, height, Math.sin(angle) * radius);
    }

    void judgment(Cast cast) {
        Player player = cast.player();
        Fx.sound(player.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 1, 0.7);
        strokes.circle(player::getLocation, 8.5, 64, cast.color());
        strokes.circle(() -> player.getLocation().add(0, 11, 0), 7, 64, cast.color());
        int[] tick = {0};
        Fx.repeat(plugin, 67, () -> {
            if (cast.isOver()) {
                return false;
            }
            int time = tick[0]++;
            Location center = player.getLocation();
            if (time == 66) { // 하늘의 진이 통째로 무너져 내린다
                climax(cast, center, 8.5, 10);
                hitAround(cast.times(2.5), center.clone().add(0, 1, 0), 9);
                return false;
            }
            if (time % 2 == 0) { // 하늘의 진에서 잔번개가 흘러내린다
                double turn = Fx.random(0, Math.TAU);
                double away = Fx.random(3, 8);
                Location high = center.clone().add(Math.cos(turn) * away, 11, Math.sin(turn) * away);
                strokes.bolt(high, high.clone().add(Fx.random(-1.5, 1.5), -Fx.random(3, 6), Fx.random(-1.5, 1.5)), cast.color());
            }
            if (time % 6 == 0 && time < 60) {
                List<LivingEntity> targets = Targets.around(player, center, 9);
                Location point = targets.isEmpty() ? center.clone().add(Fx.random(-8, 8), 0, Fx.random(-8, 8))
                        : targets.get(ThreadLocalRandom.current().nextInt(targets.size())).getLocation();
                smite(cast, point, time % 24 == 0);
            }
            return true;
        });
    }

    /** 벼락 하나가 빛기둥과 함께 내리친다. */
    private void smite(Cast cast, Location point, boolean loud) {
        visuals.lightning(point, loud);
        visuals.light(point, 24, 1.8, 3, cast.color());
        Fx.sound(point, Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 1, 1.1);
        Fx.particle(point.clone().add(0, 0.8, 0), Particle.EXPLOSION, 3, 0.8, 0);
        strokes.wave(point, 3, 4, cast.color());
        strokes.burst(point.clone().add(0, 0.5, 0), Particle.ELECTRIC_SPARK, 24, 0.8);
        visuals.debris(point, 5, 0.8, 1);
        hitAround(cast, point.clone().add(0, 0.5, 0), 2.5);
    }
}

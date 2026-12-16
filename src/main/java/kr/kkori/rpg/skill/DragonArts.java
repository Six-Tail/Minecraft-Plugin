package kr.kkori.rpg.skill;

import kr.kkori.rpg.combat.CombatListener;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Vector;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/** 청룡의 검의 스킬 */
final class DragonArts extends Arts {

    private static final int CLOUD_COLOR = 0x2A3550;

    /** 청룡 승천의 장면: 전조, 솟아오름, 노려봄, 숨결, 내리꽂힘 */
    private static final int OMEN = 22;
    private static final int RISE = 64;
    private static final int GLARE = 26;
    private static final int BREATH = 26;
    private static final int DIVE = 9;
    /** 솟아오르는 동안 땅을 휘감는 시간. 나머지는 고개를 숙이는 데 쓴다. */
    private static final double CLIMB = 50;
    private static final double BODY = 1.9;
    private static final double HEAD = 2.6;

    DragonArts(Plugin plugin, CombatListener combat, Visuals visuals) {
        super(plugin, combat, visuals);
    }

    void chainLightning(Cast cast) {
        Player player = cast.player();
        Location hand = player.getEyeLocation().subtract(0, 0.4, 0);
        LivingEntity target = Targets.aimed(player, 6);
        Set<LivingEntity> done = new HashSet<>();
        Location from = hand.clone().add(hand.getDirection().multiply(0.8));
        if (target == null) { // 허공에 휘두르면 앞으로 짧게 뻗는다
            strokes.bolt(from, hand.clone().add(hand.getDirection().multiply(5)), cast.color());
        }
        strokes.slash(hand, hand.getDirection(), Fx.random(-40, 40), 2.2, 130, 2, cast.color());
        for (int jump = 0; jump < 4 && target != null; jump++) {
            Location to = Fx.middle(target);
            strokes.bolt(from, to, cast.color());
            strokes.bolt(to.clone().add(Fx.random(-1.5, 1.5), 5, Fx.random(-1.5, 1.5)), to, cast.color()); // 머리 위에서도 내리친다
            strokes.hoop(to, new Vector(0, 1, 0), 1, cast.color());
            Fx.puff(to, 0.8);
            Fx.particle(to, Particle.ELECTRIC_SPARK, 18, 0.3, 0.4);
            hit(cast, target);
            done.add(target);
            from = to;
            target = Targets.around(player, to, 5).stream().filter(next -> !done.contains(next))
                    .min(Comparator.comparingDouble(next -> next.getLocation().distanceSquared(to))).orElse(null);
        }
        Fx.sound(hand, Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 0.4, 1.9);
        Fx.sound(hand, Sound.ENTITY_BREEZE_SHOOT, 0.6, 1.8);
    }

    void waterspout(Cast cast) {
        Player player = cast.player();
        Location center = aimedGround(player, 14);
        Location heart = center.clone().add(0, 1, 0);
        Fx.sound(center, Sound.ENTITY_PLAYER_SPLASH_HIGH_SPEED, 1, 0.7);
        Fx.sound(center, Sound.ENTITY_BREEZE_WHIRL, 1.2, 0.9);
        Fx.sound(center, Sound.ENTITY_ENDER_DRAGON_GROWL, 0.5, 1.8);
        strokes.circle(center::clone, 4.5, 28, cast.color());
        BeastHead head = new BeastHead(BeastHead.DRAGON, cast.color());
        strokes.dragon(time -> { // 물기둥을 감고 오르는 작은 용
            double up = time / 22;
            double angle = up * Math.TAU * 1.7;
            return center.clone().add(Math.cos(angle) * (1.4 + up * 1.8), 0.4 + up * 6.5, Math.sin(angle) * (1.4 + up * 1.8));
        }, 21, 0.75, cast.color(), (at, speed) -> head.draw(at, Frame.of(speed), speed, 1, 0.5));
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
                strokes.nova(heart, 3.5, 4, cast.color());
                strokes.burst(heart, Particle.CLOUD, 30, 0.45);
                visuals.lightning(center, true);
                Fx.ring(heart, 1.6, 4, point -> Fx.puff(point, 1.6));
                Fx.particle(heart, Particle.SPLASH, 120, 1.5, 0.5);
                Fx.sound(center, Sound.ENTITY_PLAYER_SPLASH_HIGH_SPEED, 1.2, 1.1);
                Fx.sound(center, Sound.ENTITY_BREEZE_WIND_BURST, 1.2, 0.7);
                return false;
            }
            targets.forEach(target -> drag(target, center, 0.35));
            return true;
        });
    }

    /** 폭풍이 몰려오고, 땅에서 솟은 청룡이 하늘에서 숨결을 뿜은 뒤 내리꽂힌다. */
    void ascension(Cast cast) {
        Player player = cast.player();
        Palette color = cast.color();
        Location center = aimedGround(player, 20);
        Location heart = center.clone().add(0, 1, 0);
        Vector away = center.toVector().subtract(player.getLocation().toVector()).setY(0);
        away = away.lengthSquared() < 0.01 ? Fx.forward(player) : away.normalize();
        double facing = Math.atan2(away.getZ(), away.getX());
        Location perch = center.clone().add(away.clone().multiply(4.6)).add(0, 8.5, 0);
        // 바로 아래가 아니라 쓴 사람 쪽을 비스듬히 내려다보게 한다
        Vector gaze = center.toVector().subtract(away.clone().multiply(4)).subtract(perch.toVector()).normalize();
        Frame stare = Frame.of(gaze);
        Location mouth = stare.at(perch, 0, -0.9, 3.4);
        Location pearl = stare.at(perch, 0, -0.9, 5);
        BeastHead head = new BeastHead(BeastHead.DRAGON, color);
        int glare = OMEN + RISE;
        int breath = glare + GLARE;
        int dive = breath + BREATH;
        int impact = dive + DIVE;

        GuardianFilms.ascension(visuals.cinema(), player, center, perch, away, glare, breath, dive, impact);
        visuals.sky().storm(center, impact + 50);
        snare(cast, center::clone, 8.5, impact + 1);
        strokes.circle(center::clone, 6.5, impact, color);
        strokes.circle(() -> center.clone().add(0, 14, 0), 8, OMEN + RISE, color);
        Fx.sound(center, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.9, 0.7);
        Fx.sound(center, Sound.BLOCK_BUBBLE_COLUMN_WHIRLPOOL_AMBIENT, 1.6, 0.6);
        new Scene(cast)
                .during(0, dive, time -> strokes.clouds(center.clone().add(0, 14.5, 0), 9, time, CLOUD_COLOR))
                .during(0, OMEN, time -> { // 땅이 물로 소용돌이치며 들썩인다
                    strokes.vortex(center, 0.4, 1 + time * 0.16, 0.5 + time * 0.2, time * 0.5, 3, color);
                    strokes.inhale(heart, 6, Particle.CLOUD, 4);
                    if (time % 5 == 0) {
                        strokes.rubble(center, 8, 1 + time * 0.15);
                        Score.pulse(center, color, (double) time / OMEN);
                    }
                })
                .at(OMEN, () -> {
                    Fx.sound(center, Sound.ENTITY_ENDER_DRAGON_GROWL, 1.6, 1);
                    Fx.sound(center, Sound.ENTITY_GENERIC_EXPLODE, 1, 0.7);
                    Fx.sound(center, Sound.ENTITY_PLAYER_SPLASH_HIGH_SPEED, 1.4, 0.6);
                    Fx.sound(center, Sound.ITEM_TRIDENT_RIPTIDE_3, 1, 0.6);
                    strokes.pillar(center, 16, 1.4, 8, color);
                    strokes.wave(center, 7, 6, color);
                    strokes.rubble(center, 14, 3);
                    strokes.burst(heart, Particle.SPLASH, 60, 1);
                    strokes.dragon(time -> soar(center, perch, gaze, time, facing), RISE, BODY, color, (at, speed) -> {
                        head.draw(at, Frame.of(speed), speed, HEAD, 0.35);
                        Fx.particle(at, Particle.END_ROD, 2, 0.5, 0.03);
                    });
                })
                .every(OMEN, 10, 6, turn -> { // 휘감아 오르는 동안 벼락과 함께 여섯 번 친다
                    double angle = Fx.random(0, Math.TAU);
                    visuals.lightning(center.clone().add(Math.cos(angle) * 3.5, 0, Math.sin(angle) * 3.5), turn == 0);
                    Fx.sound(center, Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 0.7, 1.3);
                    Fx.sound(center, Sound.ENTITY_ENDER_DRAGON_FLAP, 1.2, 0.6 + turn * 0.04);
                    strokes.wave(center, 4.5, 4, color);
                    for (LivingEntity target : hitAround(cast, center.clone().add(0, 1.5, 0), 4.5)) {
                        Fx.push(target, center, 0, 0.45);
                    }
                })
                .during(glare, breath, time -> { // 멈추어 노려보며 여의주에 빛을 모은다
                    head.draw(perch, stare, new Vector(), HEAD, Math.clamp(time / 8.0, 0.35, 1));
                    strokes.orb(pearl, 0.25 + time * 0.045, 14 + time, color);
                    strokes.inhale(pearl, 4.5, time % 2 == 0 ? Particle.END_ROD : Particle.CLOUD, 4);
                    if (time == 0) {
                        Fx.sound(center, Sound.ENTITY_ENDER_DRAGON_GROWL, 1.7, 0.6);
                        Fx.sound(pearl, Sound.ENTITY_WARDEN_SONIC_CHARGE, 1.8, 1.2); // 숨결이 나가는 순간에 맞춰 끝난다
                    }
                    if (time % 7 == 3) {
                        strokes.hoop(pearl, gaze, 1.6 + time * 0.06, color);
                        strokes.wave(center, 3 + time * 0.12, 5, color);
                        Fx.sound(pearl, Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 0.8, 0.8 + time * 0.04);
                    }
                })
                .during(breath, dive, time -> { // 땅을 쓸어버리는 숨결
                    head.draw(perch, stare, new Vector(), HEAD, 1);
                    strokes.beam(mouth, center, 1.1, time, color);
                    if (time == 0) {
                        Fx.flash(pearl, color.core());
                        strokes.nova(pearl, 3, 4, color);
                        Fx.sound(center, Sound.ENTITY_WARDEN_SONIC_BOOM, 1.6, 0.8);
                        Fx.sound(center, Sound.ENTITY_ENDER_DRAGON_SHOOT, 1.4, 0.6);
                        Fx.sound(center, Sound.ENTITY_GUARDIAN_ATTACK, 1.6, 1.4); // 뿜는 동안 이어지는 광선음
                    }
                    if (time % 5 == 0) {
                        strokes.wave(center, 6, 5, color);
                        strokes.rubble(center, 8, 1.6);
                        Fx.puff(heart.clone().add(Fx.random(-1.5, 1.5), 0, Fx.random(-1.5, 1.5)), 1.8);
                        strokes.burst(heart, Particle.CLOUD, 10, 0.4);
                        Fx.sound(center, Sound.ENTITY_GENERIC_EXPLODE, 0.5, 1.3);
                        hitAround(cast.times(0.4), heart, 5);
                    }
                })
                .at(dive, () -> {
                    Fx.sound(center, Sound.ENTITY_ENDER_DRAGON_GROWL, 1.7, 1.2);
                    Fx.sound(center, Sound.ITEM_TRIDENT_RIPTIDE_3, 1.4, 1.3);
                    Vector drop = center.toVector().subtract(perch.toVector());
                    strokes.dragon(fallen -> perch.clone().add(drop.clone().multiply(Math.pow(Math.min(fallen, DIVE) / DIVE, 1.5))),
                            DIVE, BODY, color, (at, speed) -> head.draw(at, stare, speed, HEAD, 1));
                })
                .at(impact, () -> {
                    pureClimax(cast, center, 8, 8);
                    Fx.particle(heart, Particle.SPLASH, 200, 3, 0.5);
                    for (LivingEntity target : hitAround(cast.times(2.5), heart, 7)) {
                        Fx.push(target, center, 0.7, 0.9);
                    }
                    aftershock(cast, center, 10, 4);
                    visuals.later(22, () -> Fx.sound(center, Sound.BLOCK_BEACON_DEACTIVATE, 1, 0.6));
                })
                .during(impact, impact + 34, time -> { // 흩어진 용의 비늘이 빛으로 떠오른다
                    strokes.vortex(center, 2.8, 0.6, 7, time * 0.4, 2, color);
                    Fx.particle(heart, Particle.END_ROD, 2, 3, 0.06);
                })
                .play();
    }

    /**
     * 땅을 휘감으며 나선으로 오르다가, 하늘에서 호를 그리며 고개를 숙이는 용의 길
     *
     * @param perch  마지막에 멈추는 곳. 쓴 사람의 맞은편이라 용의 얼굴이 정면으로 보인다.
     * @param gaze   멈추었을 때 바라보는 방향
     * @param facing 쓴 사람의 맞은편을 향한 각도
     */
    private static Location soar(Location center, Location perch, Vector gaze, double time, double facing) {
        if (time <= CLIMB) {
            return climb(center, time / CLIMB, facing);
        }
        Location from = climb(center, 1, facing);
        Vector course = from.toVector().subtract(climb(center, 0.99, facing).toVector()).normalize();
        Vector[] points = {from.toVector(), from.toVector().add(course.multiply(4)),
                perch.toVector().subtract(gaze.clone().multiply(4)), perch.toVector()};
        double t = Math.min(1, (time - CLIMB) / (RISE - CLIMB));
        double rest = 1 - t;
        return points[0].multiply(rest * rest * rest).add(points[1].multiply(3 * rest * rest * t))
                .add(points[2].multiply(3 * rest * t * t)).add(points[3].multiply(t * t * t)).toLocation(center.getWorld());
    }

    private static Location climb(Location center, double up, double facing) {
        double angle = facing - Math.PI * 0.45 - (1 - up) * Math.TAU * 2.1;
        double radius = 3.2 + up * 1.4;
        return center.clone().add(Math.cos(angle) * radius, 0.4 + up * up * 5.9, Math.sin(angle) * radius);
    }

    /** 먹구름 아래로 벼락이 쏟아지고, 마지막에 하늘이 만든 거대한 뇌검이 떨어진다. */
    void judgment(Cast cast) {
        Player player = cast.player();
        Palette color = cast.color();
        int strikes = 24;
        int forge = strikes + 62;
        int fall = forge + 34;
        int impact = fall + 5;
        Location[] last = {null};
        Location[] mark = {null};
        Vector forward = Fx.forward(player);
        GuardianFilms.judgment(visuals.cinema(), player, forward, mark, strikes, forge, fall, impact);
        visuals.sky().storm(player.getLocation(), impact + 46);
        snare(cast, () -> feet(player), 12, impact + 1);
        Fx.sound(player.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.9, 0.6);
        Fx.sound(player.getLocation(), Sound.ENTITY_BREEZE_WHIRL, 1, 0.6);
        strokes.circle(() -> feet(player), 8.5, forge, color);
        strokes.circle(() -> feet(player).add(0, 12, 0), 8, forge, color);
        new Scene(cast)
                .during(0, forge, time -> strokes.clouds(feet(player).add(0, 13, 0), 10, time, CLOUD_COLOR))
                .during(0, strikes, time -> { // 몸에서 하늘로 번개가 거꾸로 치솟는다
                    Location feet = feet(player);
                    double turn = time * 0.7;
                    strokes.vortex(feet, 1.6, 2.6, time * 0.35, turn, 2, color);
                    if (time % 4 == 0) {
                        Location rim = feet.clone().add(Math.cos(turn) * 4, 0, Math.sin(turn) * 4);
                        strokes.bolt(rim, rim.clone().add(0, 9, 0), color);
                        Score.pulse(feet, color, (double) time / strikes);
                    }
                })
                .during(strikes, forge, time -> { // 하늘의 진에서 잔번개가 흘러내린다
                    if (time % 2 == 0) {
                        double turn = Fx.random(0, Math.TAU);
                        double away = Fx.random(3, 9);
                        Location high = feet(player).add(Math.cos(turn) * away, 12, Math.sin(turn) * away);
                        strokes.bolt(high, high.clone().add(Fx.random(-1.5, 1.5), -Fx.random(3, 6), Fx.random(-1.5, 1.5)), color);
                    }
                })
                .every(strikes, 6, 10, turn -> {
                    Location center = feet(player);
                    List<LivingEntity> targets = Targets.around(player, center, 9);
                    Location point = targets.isEmpty() ? center.clone().add(Fx.random(-8, 8), 0, Fx.random(-8, 8))
                            : targets.get(ThreadLocalRandom.current().nextInt(targets.size())).getLocation();
                    smite(cast, point, turn % 5 == 0);
                    if (last[0] != null) { // 앞서 떨어진 자리와 전류로 이어진다
                        strokes.bolt(last[0].clone().add(0, 0.6, 0), point.clone().add(0, 0.6, 0), color);
                    }
                    last[0] = point;
                })
                .at(forge, () -> {
                    LivingEntity target = Targets.around(player, feet(player), 12).stream()
                            .min(Comparator.comparingDouble(near -> near.getLocation().distanceSquared(feet(player)))).orElse(null);
                    Location spot = target == null ? feet(player).add(forward.clone().multiply(6)) : target.getLocation();
                    Location floor = Visuals.floor(spot.add(0, 0.5, 0), 12);
                    mark[0] = floor == null ? spot : floor;
                    strokes.circle(mark[0]::clone, 8.5, impact - forge, color);
                    strokes.circle(() -> mark[0].clone().add(0, 15, 0), 6, impact - forge, color);
                    Fx.sound(mark[0], Sound.ENTITY_ENDER_DRAGON_GROWL, 1.2, 0.6);
                    Fx.sound(mark[0], Sound.BLOCK_TRIAL_SPAWNER_OMINOUS_ACTIVATE, 1.2, 0.7);
                    visuals.later(6, () -> Fx.sound(mark[0], Sound.ENTITY_WARDEN_SONIC_CHARGE, 1.8, 1.1));
                })
                .during(forge, fall, time -> { // 흩어진 번개가 모여 검이 된다
                    Location tip = mark[0].clone().add(0, 5, 0);
                    double grown = Fx.smooth(time / 20.0);
                    if (time % 2 == 0) {
                        strokes.sword(tip, 3 + 8 * grown, time * 0.045, color);
                    }
                    strokes.inhale(tip.clone().add(0, 4, 0), 7, time % 2 == 0 ? Particle.END_ROD : Particle.CLOUD, 5);
                    strokes.clouds(mark[0].clone().add(0, 15.5, 0), 7, time, CLOUD_COLOR);
                    if (time % 5 == 0) {
                        double turn = Fx.random(0, Math.TAU);
                        Location far = mark[0].clone().add(Math.cos(turn) * 8, 11, Math.sin(turn) * 8);
                        strokes.bolt(far, tip.clone().add(0, 5, 0), color);
                        strokes.wave(mark[0], 8.5 - time * 0.2, 4, color);
                        Fx.sound(mark[0], Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 0.5, 0.9 + time * 0.03);
                        Fx.sound(mark[0], Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 0.6, 0.7 + time * 0.03);
                    }
                })
                .during(fall, impact, time -> {
                    strokes.sword(mark[0].clone().add(0, 5 - time * 1.1, 0), 11, 1.5, color);
                    if (time == 0) {
                        Fx.sound(mark[0], Sound.ITEM_TRIDENT_RIPTIDE_3, 1.5, 0.8);
                        Fx.sound(mark[0], Sound.ITEM_TRIDENT_THROW, 1.5, 0.5);
                    }
                })
                .at(impact, () -> {
                    pureClimax(cast, mark[0], 9, 10);
                    visuals.lightning(mark[0], false);
                    Fx.sound(mark[0], Sound.BLOCK_ANVIL_LAND, 0.9, 0.5);
                    Fx.sound(mark[0], Sound.ITEM_TRIDENT_HIT_GROUND, 1.5, 0.5);
                    for (LivingEntity target : hitAround(cast.times(3), mark[0].clone().add(0, 1, 0), 9)) {
                        Fx.push(target, mark[0], 0.6, 0.8);
                    }
                    aftershock(cast, mark[0], 12, 4);
                })
                .during(impact, impact + 30, time -> { // 꽂힌 자리에 남아 튀는 전류
                    if (time % 2 == 0) {
                        double turn = Fx.random(0, Math.TAU);
                        Location end = mark[0].clone().add(Math.cos(turn) * 7, 0.2, Math.sin(turn) * 7);
                        strokes.bolt(mark[0].clone().add(0, 0.4, 0), end, color);
                    }
                    if (time % 10 == 5) {
                        Fx.sound(mark[0], Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 0.35, 1.9);
                    }
                    if (time < 16 && time % 2 == 0) {
                        strokes.sword(mark[0].clone().subtract(0, 1.5, 0), 11, 1.5, color);
                    }
                })
                .play();
    }

    /** 벼락 하나가 빛줄기와 함께 내리친다. */
    private void smite(Cast cast, Location point, boolean loud) {
        visuals.lightning(point, loud);
        strokes.pillar(point, 16, 0.5, 3, cast.color());
        Fx.sound(point, Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 1, 1 + Fx.random(0, 0.3));
        Fx.particle(point.clone().add(0, 0.8, 0), Particle.EXPLOSION, 3, 0.8, 0);
        strokes.wave(point, 3, 4, cast.color());
        strokes.burst(point.clone().add(0, 0.5, 0), Particle.ELECTRIC_SPARK, 24, 0.8);
        strokes.rubble(point, 5, 0.8);
        hitAround(cast, point.clone().add(0, 0.5, 0), 2.5);
    }
}

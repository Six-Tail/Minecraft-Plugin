package kr.kkori.rpg.skill;

import kr.kkori.rpg.combat.CombatListener;
import org.bukkit.Bukkit;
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
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 백호의 도끼의 스킬 */
final class TigerArts extends Arts {

    private static final int BLOOD_COLOR = 0xC81E3A;
    private static final int HUNT_TICKS = 200;
    /** 백호 강림에서 뛰어오르는 시간과 하늘에 머무는 시간 */
    private static final int LEAP = 14;
    private static final int HOVER = 30;
    /** 내려앉은 뒤 물어뜯을 때까지의 시간 */
    private static final int BITE = 49;

    private final Passives passives;
    /** 마지막으로 발톱 자국을 남긴 틱 */
    private final Map<UUID, Integer> strikes = new HashMap<>();

    TigerArts(Plugin plugin, CombatListener combat, Visuals visuals, Passives passives) {
        super(plugin, combat, visuals);
        this.passives = passives;
    }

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
                strokes.claws(eye, direction, count[0] % 2 != 0 ? -50 : 50, 2.9, 0.5, 2, cast.color());
                Fx.particle(center, Particle.CLOUD, 6, 0.6, 0.08);
                Fx.puff(center, 0.7);
                Fx.sound(center, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 0.8, 1.5 + count[0] * 0.05);
                Fx.sound(center, Sound.ITEM_AXE_STRIP, 0.5, 1.6);
                hitAround(cast, center, 1.8);
            }
            count[0]++;
            return true;
        });
    }

    void roar(Cast cast) {
        Player player = cast.player();
        Location center = player.getLocation().add(0, 1, 0);
        Fx.sound(center, Sound.ENTITY_POLAR_BEAR_WARNING, 1.6, 0.55); // 낮고 굵은 울음에 조금 높은 울음을 겹친다
        Fx.sound(center, Sound.ENTITY_POLAR_BEAR_WARNING, 1.1, 0.85);
        Fx.sound(center, Sound.ENTITY_WOLF_GROWL, 1.2, 0.5);
        Fx.sound(center, Sound.ENTITY_BREEZE_WIND_BURST, 0.8, 0.8);
        Location eye = player.getEyeLocation().subtract(0, 0.4, 0);
        Vector direction = eye.getDirection();
        Frame ahead = Frame.of(Fx.forward(player));
        BeastHead head = new BeastHead(BeastHead.TIGER, cast.color());
        Fx.repeat(plugin, 14, new Fx.Step() { // 앞으로 튀어나가며 울부짖는 호랑이
            private int time;

            @Override
            public boolean run() {
                double gone = Fx.smooth(time / 13.0);
                head.draw(ahead.at(center, 0, 0.5, 2 + gone * 3.5), ahead, ahead.direction(0, 0, time < 13 ? 0.25 : 0), 1.3, Math.min(1, time++ / 4.0));
                return true;
            }
        });
        for (int ring = 0; ring < 5; ring++) { // 거듭 퍼지는 포효
            double away = 1.5 + ring * 1.3;
            double size = 0.7 + ring * 0.45;
            visuals.later(ring * 2, () -> strokes.hoop(eye.clone().add(direction.clone().multiply(away)), direction, size, cast.color()));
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

    /** 밤하늘로 뛰어올라 백호의 혼을 두르고, 내리꽂힌 뒤 거대한 발톱과 송곳니로 휩쓴다. */
    void descent(Cast cast) {
        Player player = cast.player();
        Palette color = cast.color();
        Vector forward = Fx.forward(player);
        Frame frame = Frame.of(forward);
        BeastHead spirit = new BeastHead(BeastHead.TIGER, color);
        Location[] mark = {null};
        LivingEntity prey = prey(player, forward);
        if (pounce(cast, prey, forward)) {
            return;
        }
        player.setVelocity(forward.clone().multiply(0.2).setY(1.25));
        visuals.sky().night(player.getLocation(), 190);
        Fx.sound(player.getLocation(), Sound.ENTITY_BREEZE_JUMP, 1, 0.6);
        Fx.sound(player.getLocation(), Sound.ENTITY_WIND_CHARGE_WIND_BURST, 1.2, 0.7);
        Fx.sound(player.getLocation(), Sound.ENTITY_POLAR_BEAR_WARNING, 1.2, 0.8);
        strokes.burst(player.getLocation().add(0, 0.3, 0), Particle.CLOUD, 40, 0.5);
        strokes.rubble(player.getLocation(), 10, 1.5);
        strokes.wave(player.getLocation(), 5, 5, color);
        Location aim = prey == null ? player.getLocation().add(forward.clone().multiply(4)) : prey.getLocation();
        snare(cast, aim::clone, 9, LEAP + HOVER + 40);
        int slam = LEAP + HOVER;
        int[] tick = {0};
        Fx.repeat(plugin, slam + 40, () -> {
            if (cast.isOver()) {
                return false;
            }
            int time = tick[0]++;
            player.setFallDistance(0);
            Location at = player.getLocation();
            whirl(at, time, color);
            if (time == LEAP) {
                Location spot = prey != null && prey.isValid() && prey.getWorld() == at.getWorld() && prey.getLocation().distanceSquared(at) < 900
                        ? prey.getLocation() : at.clone().add(forward.clone().multiply(4));
                Location below = Visuals.floor(spot.clone().add(0, 0.5, 0), 40);
                mark[0] = below == null ? spot : below;
                strokes.circle(mark[0]::clone, 7, HOVER + 6, color);
                Fx.sound(at, Sound.BLOCK_RESPAWN_ANCHOR_SET_SPAWN, 1, 0.6);
            }
            if (time >= LEAP && time < slam) { // 달빛 아래에 멈추어 백호의 혼을 부른다
                summon(spirit, at, frame, time - LEAP, color);
                player.setVelocity(new Vector(0, 0.07, 0));
                if ((time - LEAP) % 8 == 0) {
                    Score.pulse(at, color, (double) (time - LEAP) / HOVER);
                    strokes.wave(mark[0], 7 - (time - LEAP) * 0.15, 4, color);
                }
                return true;
            }
            if (time < slam) {
                return true;
            }
            if (time == slam) {
                Fx.sound(at, Sound.ITEM_TRIDENT_RIPTIDE_3, 1.4, 0.7);
                Fx.sound(at, Sound.ITEM_MACE_SMASH_AIR, 1.2, 0.6);
                strokes.hoop(at.clone().add(0, 1, 0), new Vector(0, -1, 0.01), 3, color);
            }
            boolean landed = time > slam + 1 && (player.isOnGround() || player.isInWater());
            if (landed || time == slam + 39) {
                land(cast, at, frame);
                return false;
            }
            Vector dive = mark[0].toVector().subtract(at.toVector());
            Vector plunge = dive.lengthSquared() < 1 ? new Vector(0, -1.8, 0) : dive.normalize().multiply(1.9);
            player.setVelocity(plunge);
            Frame course = Frame.of(plunge);
            spirit.draw(course.at(at, 0, 0.6, 3.5), course, plunge, 2, 1); // 백호의 혼이 앞장서 떨어진다
            strokes.line(at.clone().add(0, 1, 0), at.clone().add(0, 3.5, 0).subtract(forward), color, 2);
            return true;
        });
    }

    /**
     * 시네마틱으로 볼 때의 백호 강림. 쓴 사람은 땅에서 도끼를 치켜들고, 밤하늘에 나타난 백호가 대신 내리꽂힌다.
     *
     * @return 1인칭으로 보여 주어야 하면 false
     */
    private boolean pounce(Cast cast, LivingEntity prey, Vector forward) {
        Player player = cast.player();
        Palette color = cast.color();
        Location start = player.getLocation();
        Location spot = prey == null ? start.clone().add(forward.clone().multiply(7)) : prey.getLocation();
        Location floor = Visuals.floor(spot.clone().add(0, 0.5, 0), 20);
        Location goal = floor == null ? spot : floor;
        Vector flat = goal.toVector().subtract(start.toVector()).setY(0);
        Vector front = flat.lengthSquared() < 1 ? forward : flat.normalize();
        Frame frame = Frame.of(front);
        Location neck = goal.clone().add(front.clone().multiply(3)).add(0, 8, 0);
        Frame gaze = Frame.of(frame.direction(0, -0.75, -1));
        double reach = Math.min(3, start.distance(goal) * 0.4); // 가까운 적이면 폭발이 쓴 사람을 덮지 않게 한다
        int slam = 46;
        int landing = slam + 8;
        if (GuardianFilms.descent(visuals.cinema(), player, front, goal, neck, slam, landing, landing + BITE) == null) {
            return false;
        }
        BeastHead spirit = new BeastHead(BeastHead.TIGER, color);
        Location mouth = gaze.at(neck, 0, 0, 2.5);
        Vector drop = goal.toVector().subtract(neck.toVector());
        visuals.sky().night(start, landing + 90);
        snare(cast, goal::clone, 9, landing + 1);
        strokes.circle(goal::clone, 7, landing, color);
        Fx.sound(start, Sound.ENTITY_WIND_CHARGE_WIND_BURST, 1.2, 0.7);
        Fx.sound(start, Sound.ENTITY_POLAR_BEAR_WARNING, 1.2, 0.8);
        strokes.wave(start, 5, 5, color);
        new Scene(cast)
                .during(LEAP, slam, time -> { // 달빛이 뭉쳐 백호의 머리가 된다
                    double grown = Fx.smooth(time / 14.0);
                    spirit.draw(neck, gaze, new Vector(), 1.6 + grown * 2, time < 14 ? 0.1 : Math.min(1, (time - 13) / 4.0));
                    strokes.inhale(mouth, 6, Particle.END_ROD, 5);
                    if (time % 8 == 0) {
                        Score.pulse(goal, color, (double) time / (slam - LEAP));
                        strokes.wave(goal, 7 - time * 0.15, 4, color);
                    }
                    if (time == 14) {
                        Fx.sound(goal, Sound.ENTITY_RAVAGER_ROAR, 1.7, 0.7);
                        Fx.sound(goal, Sound.ENTITY_POLAR_BEAR_WARNING, 1.8, 0.5);
                    }
                    if (time >= 14 && time % 4 == 2) {
                        strokes.hoop(gaze.at(neck, 0, 0, 3.5 + (time - 14) * 0.2), gaze.front(), 1.4 + (time - 14) * 0.15, color);
                    }
                })
                .at(slam, () -> {
                    Fx.sound(goal, Sound.ITEM_TRIDENT_RIPTIDE_3, 1.4, 0.7);
                    Fx.sound(goal, Sound.ITEM_MACE_SMASH_AIR, 1.2, 0.6);
                })
                .during(slam, landing, time -> { // 바람을 두르고 덮친다
                    double along = Math.pow((time + 1) / 8.0, 1.4);
                    Location at = neck.clone().add(drop.clone().multiply(along * 0.8));
                    Frame course = Frame.of(drop);
                    spirit.draw(at, course, drop.clone().multiply(0.11), 3.6, 1);
                    strokes.hoop(at, drop, 2.6, color);
                    Fx.particle(at, Particle.CLOUD, 12, 0.8, 0.05);
                })
                .at(landing, () -> land(cast, frame.at(goal, 0, 0, -reach), frame))
                .play();
        return true;
    }

    /** 내리꽂힐 대상. 바라보는 적이 없으면 앞쪽에서 가장 가까운 적. 없으면 null */
    private static LivingEntity prey(Player player, Vector forward) {
        LivingEntity aimed = Targets.aimed(player, 16);
        if (aimed != null) {
            return aimed;
        }
        Location front = player.getLocation().add(forward.clone().multiply(4));
        return Targets.around(player, front, 6).stream()
                .min(Comparator.comparingDouble(target -> target.getLocation().distanceSquared(player.getLocation()))).orElse(null);
    }

    /** 몸을 휘감는 바람 */
    private static void whirl(Location at, int time, Palette color) {
        for (int strand = 0; strand < 3; strand++) {
            double angle = time * 0.7 + Math.TAU * strand / 3;
            Fx.glow(at.clone().add(Math.cos(angle) * 1.1, 0.2 + strand * 0.6, Math.sin(angle) * 1.1), color.core(), color.main(), 1.5, 2, 0.1);
        }
        Fx.particle(at, Particle.CLOUD, 4, 0.4, 0.03);
    }

    /** 뛰어오른 사람과 마주 떠올라 울부짖는 백호의 머리 */
    private void summon(BeastHead spirit, Location at, Frame frame, int time, Palette color) {
        double grown = Fx.smooth(time / 14.0);
        Location neck = frame.at(at, 0, 1.2, 8.5);
        spirit.draw(neck, Frame.of(frame.direction(0, 0, -1)), new Vector(), 1 + grown * 1.4, time < 14 ? 0.1 : Math.min(1, (time - 13) / 4.0));
        strokes.inhale(at.clone().add(0, 1, 0), 5, Particle.END_ROD, 4);
        if (time == 14) {
            Fx.sound(at, Sound.ENTITY_RAVAGER_ROAR, 1.7, 0.7);
            Fx.sound(at, Sound.ENTITY_POLAR_BEAR_WARNING, 1.8, 0.5);
        }
        if (time >= 14 && time % 4 == 2) {
            strokes.hoop(frame.at(at, 0, 1, 5.5 - (time - 14) * 0.2), frame.front(), 1.3 + (time - 14) * 0.15, color);
        }
    }

    private void land(Cast cast, Location at, Frame frame) {
        Palette color = cast.color();
        Location chest = at.clone().add(0, 1.2, 0);
        Location prey = frame.at(at, 0, 0, 3);
        BeastHead jaws = new BeastHead(BeastHead.TIGER, color);
        Frame facing = Frame.of(frame.direction(0, -0.12, -1)); // 쓴 사람을 마주 보므로 얼굴이 보인다
        int bite = BITE - 5;
        snare(cast, prey::clone, 8, bite + 6);
        new Scene(cast)
                .at(0, () -> {
                    pureClimax(cast, at, 7, 6);
                    Fx.particle(at, Particle.GUST_EMITTER_LARGE, 1, 0, 0);
                    strokes.circle(at::clone, 7, 70, color);
                    strokes.rubble(at, 14, 4);
                    for (LivingEntity target : hitAround(cast, at.clone().add(0, 0.5, 0), 6.5)) {
                        Fx.push(target, at, 0.3, 0.8);
                    }
                })
                .every(7, 4, 6, turn -> { // 좌우로 몰아치는 거대한 발톱
                    double tilt = turn % 3 == 2 ? 88 : turn % 2 == 0 ? 42 : -42;
                    strokes.claws(chest, frame.front(), tilt, 6.5, 1.2, 3, color);
                    strokes.rubble(prey, 6, 2);
                    Fx.puff(frame.at(chest, Fx.random(-2, 2), 0, 4.5), 1.6);
                    Fx.sound(prey, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.4, 0.55 + turn * 0.04);
                    Fx.sound(prey, Sound.ENTITY_RAVAGER_ATTACK, 1, 0.7 + turn * 0.05);
                    Fx.sound(prey, Sound.ITEM_AXE_STRIP, 1, 0.5);
                    hitAround(cast.times(0.12), frame.at(at, 0, 0.8, 1.5), 6.5);
                })
                .during(30, bite, time -> { // 먹잇감 너머에 나타나 입을 벌린다
                    jaws.draw(frame.at(prey, 0, 2.4, 6.5), facing, new Vector(), 2.4, Math.min(1, time / 8.0));
                    strokes.inhale(prey.clone().add(0, 1.5, 0), 5, Particle.END_ROD, 5);
                    if (time == 4) {
                        Fx.sound(prey, Sound.ENTITY_RAVAGER_ROAR, 1.8, 0.6);
                        Fx.sound(prey, Sound.ENTITY_WARDEN_SONIC_BOOM, 0.9, 1.3);
                        Fx.particle(frame.at(prey, 0, 1.8, 3), Particle.SONIC_BOOM, 1, 0, 0);
                    }
                    if (time % 4 == 2) {
                        strokes.hoop(frame.at(prey, 0, 1.6, 2.5), facing.front(), 1.5 + time * 0.2, color);
                    }
                })
                .during(bite, bite + 6, time -> { // 덮쳐 물어뜯는다
                    Vector leap = frame.direction(0, -0.12, -1.0);
                    jaws.draw(frame.at(prey, 0, 2.4 - time * 0.12, 6.5 - time), facing, leap, 2.4, 1 - time / 5.0);
                })
                .at(bite + 5, () -> {
                    climaxBite(cast, prey, frame);
                    aftershock(cast, prey, 9, 3);
                })
                .during(bite + 5, bite + 34, time -> Fx.particle(prey.clone().add(0, 1, 0), Particle.END_ROD, 2, 3, 0.05))
                .play();
    }

    private void climaxBite(Cast cast, Location prey, Frame frame) {
        Location heart = prey.clone().add(0, 1.2, 0);
        Fx.flash(heart, 0xFFFFFF);
        strokes.claws(heart, frame.front(), 90, 5, 1.1, 2, cast.color());
        strokes.claws(heart, frame.front().clone().multiply(-1), 90, 5, 1.1, 2, cast.color());
        strokes.nova(heart, 6, 5, cast.color());
        strokes.wave(prey, 8, 6, cast.color());
        strokes.rubble(prey, 14, 3);
        strokes.burst(heart, Particle.CLOUD, 36, 0.6);
        Fx.ring(heart, 2.4, 8, point -> Fx.puff(point, 1.8));
        visuals.lightning(prey, false);
        Score.impact(prey, cast.color());
        Fx.sound(prey, Sound.ENTITY_EVOKER_FANGS_ATTACK, 1.8, 0.5);
        Fx.sound(prey, Sound.ENTITY_PHANTOM_BITE, 1.8, 0.5);
        for (LivingEntity target : hitAround(cast.times(0.5), heart, 6)) {
            Fx.push(target, frame.at(prey, 0, 0, -4), 0.9, 0.6);
        }
    }

    /** 붉은 달이 뜨고 백호의 혼이 몸에 깃든다. 그동안 때릴 때마다 발톱 자국이 남는다. */
    void hunt(Cast cast) {
        Player player = cast.player();
        Palette color = cast.color();
        int rush = 42;
        Film film = GuardianFilms.hunt(visuals.cinema(), player, Fx.forward(player), rush, rush + 8);
        int hunting = HUNT_TICKS + (film == null ? 0 : film.length()); // 시네마틱을 본 만큼 더 이어진다
        passives.give(player, Passives.Buff.HUNT, hunting);
        player.addPotionEffect(new PotionEffect(PotionEffectType.HASTE, hunting, 4, false, true));
        player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, hunting, 1, false, true));
        Location ground = player.getLocation();
        Frame frame = Frame.of(Fx.forward(player));
        Frame facing = Frame.of(frame.direction(0, -0.1, -1));
        BeastHead spirit = new BeastHead(BeastHead.TIGER, color);
        visuals.sky().night(ground, hunting);
        Fx.sound(ground, Sound.ENTITY_WOLF_GROWL, 1.2, 0.5);
        Fx.sound(ground, Sound.BLOCK_RESPAWN_ANCHOR_SET_SPAWN, 0.9, 0.6);
        strokes.circle(() -> feet(player), 4, 60, color);
        snare(cast, () -> feet(player), 7, rush + 9);
        new Scene(cast)
                .during(0, 70, time -> moon(frame.at(ground, 0, 3 + 5 * Fx.smooth(time / 40.0), 12), frame.front(), color)) // 떠오르는 달
                .during(8, rush, time -> { // 달빛에서 걸어 나온 백호가 울부짖는다
                    spirit.draw(frame.at(ground, 0, 2.2, 8), facing, new Vector(), 1 + Fx.smooth(time / 14.0) * 1.2, time < 16 ? 0.1 : Math.min(1, (time - 15) / 4.0));
                    if (time == 17) {
                        Fx.sound(ground, Sound.ENTITY_RAVAGER_ROAR, 1.6, 0.7);
                        Fx.sound(ground, Sound.ENTITY_POLAR_BEAR_WARNING, 1.6, 0.5);
                        Fx.particle(frame.at(ground, 0, 1.8, 5), Particle.SONIC_BOOM, 1, 0, 0);
                    }
                    if (time > 16 && time % 4 == 0) {
                        strokes.hoop(frame.at(ground, 0, 1.7, 5.5 - (time - 16) * 0.15), facing.front(), 1.2 + (time - 16) * 0.12, color);
                    }
                })
                .during(rush, rush + 8, time -> { // 몸으로 뛰어든다
                    Location body = feet(player);
                    double gone = (time + 1) / 8.0;
                    Location from = frame.at(ground, 0, 2.2, 8);
                    Location at = from.clone().add(body.toVector().subtract(from.toVector()).multiply(gone));
                    spirit.draw(at, facing, facing.front().clone().multiply(0.9), 2.2 - gone * 1.4, 0.8);
                })
                .at(rush + 8, () -> {
                    Location body = feet(player);
                    Location chest = body.clone().add(0, 1.1, 0);
                    Fx.flash(frame.at(chest, 0, 0, 3), 0xFFFFFF);
                    strokes.pillar(body, 18, 1.2, 7, color);
                    strokes.nova(chest, 5, 5, color);
                    strokes.wave(body, 9, 8, color);
                    strokes.burst(chest, Particle.CLOUD, 40, 0.6);
                    strokes.rubble(body, 12, 2.5);
                    strokes.claws(chest, frame.front(), 50, 5, 1, 3, color);
                    visuals.later(4, () -> strokes.claws(chest, frame.front(), -50, 5, 1, 3, color));
                    for (int i = 0; i < 4; i++) {
                        Location strike = chest.clone().add(new Vector(0, -1.1, 4.5).rotateAroundY(Math.TAU * i / 4 + 0.6));
                        visuals.later(i * 2, () -> visuals.lightning(strike, false));
                    }
                    Score.impact(body, color);
                    Fx.sound(body, Sound.PARTICLE_SOUL_ESCAPE, 2, 0.7);
                    Targets.around(player, body, 6).forEach(target -> Fx.push(target, body, 0.9, 0.4));
                })
                .during(0, hunting, time -> prowl(feet(player), time, color))
                .every(60, 20, (hunting - 60) / 20, turn -> Fx.sound(feet(player), Sound.ENTITY_WARDEN_HEARTBEAT, 0.8, 1.2)) // 사냥 내내 뛰는 심장
                .at(hunting - 1, () -> {
                    strokes.wave(feet(player), 4, 6, color);
                    strokes.burst(feet(player).add(0, 1, 0), Particle.CLOUD, 16, 0.25);
                    Fx.sound(feet(player), Sound.ENTITY_WOLF_GROWL, 0.8, 0.9);
                })
                .play();
    }

    /** 사냥하는 동안 몸을 도는 핏빛과 흰빛. 뒤로 발자국이 남는다. */
    private static void prowl(Location at, int time, Palette color) {
        double angle = time * 0.4;
        for (int way : new int[] {0, 1}) {
            double turn = angle + way * Math.PI;
            Fx.glow(at.clone().add(Math.cos(turn) * 0.8, 0.9 + Math.sin(angle * 0.7 + way) * 0.7, Math.sin(turn) * 0.8),
                    way == 0 ? BLOOD_COLOR : color.core(), way == 0 ? 0x3A0010 : color.main(), 1.4, 1, 0.04);
        }
        if (time % 5 == 0) {
            Frame frame = Frame.of(new Vector(-Math.sin(Math.toRadians(at.getYaw())), 0, Math.cos(Math.toRadians(at.getYaw()))));
            double side = time % 10 == 0 ? 0.35 : -0.35;
            Fx.glow(frame.at(at, side, 0.08, 0), color.core(), BLOOD_COLOR, 2, 2, 0.03);
            for (int toe = -1; toe <= 1; toe++) {
                Fx.glow(frame.at(at, side + toe * 0.16, 0.08, 0.25 - Math.abs(toe) * 0.07), color.core(), BLOOD_COLOR, 1.1, 1, 0);
            }
        }
    }

    /** 사냥의 시간에 때린 자리에 남는 발톱 자국 */
    void huntStrike(Player player, LivingEntity target) {
        int now = Bukkit.getCurrentTick();
        Integer before = strikes.put(player.getUniqueId(), now);
        if (before != null && now - before < 3) {
            return; // 여럿을 한꺼번에 때리는 스킬에는 한 번만 남긴다
        }
        Location middle = Fx.middle(target);
        Vector forward = Fx.forward(player);
        strokes.claws(middle.clone().subtract(forward.clone().multiply(1.8)), forward, Math.random() < 0.5 ? 48 : -48, 2.2, 0.4, 2, Palette.TIGER);
        Fx.glow(middle, BLOOD_COLOR, 0x3A0010, 1.6, 8, 0.35);
        Fx.sound(middle, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 0.6, 1.4);
        Fx.sound(middle, Sound.ITEM_AXE_STRIP, 0.4, 1.3);
    }

    /** 핏빛 초승달의 한순간 */
    private void moon(Location center, Vector forward, Palette color) {
        Frame frame = Frame.of(forward);
        for (int i = 0; i < 24; i++) {
            double bend = Fx.random(-2.2, 2.2);
            double away = 3.4 - Math.random() * 1.4 * Math.cos(bend / 2.2 * Math.PI / 2);
            Fx.glow(frame.at(center, -Math.cos(bend) * away, -Math.sin(bend) * away, 0), color.core(), BLOOD_COLOR, 2.2, 1, 0.02);
        }
    }
}

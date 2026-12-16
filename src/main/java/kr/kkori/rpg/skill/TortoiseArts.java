package kr.kkori.rpg.skill;

import kr.kkori.rpg.combat.CombatListener;
import kr.kkori.rpg.combat.StatEffects;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.HashSet;
import java.util.Set;

/** 현무의 창의 스킬 */
final class TortoiseArts extends Arts {

    private static final int SANCTUARY_TICKS = 200;
    private static final double SANCTUARY_RADIUS = 7;
    /** 파도 하나가 나아가는 시간과 한 틱의 거리 */
    private static final int WAVE_TICKS = 22;
    private static final double WAVE_SPEED = 0.75;

    TortoiseArts(Plugin plugin, CombatListener combat, Visuals visuals) {
        super(plugin, combat, visuals);
    }

    void frostThrust(Cast cast) {
        Fx.sound(cast.player().getLocation(), Sound.BLOCK_GLASS_BREAK, 0.4, 1.5);
        Fx.sound(cast.player().getLocation(), Sound.ITEM_TRIDENT_THROW, 0.8, 1.1);
        Fx.sound(cast.player().getLocation(), Sound.BLOCK_AMETHYST_CLUSTER_BREAK, 0.7, 1.4);
        Location eye = cast.player().getEyeLocation();
        Vector direction = eye.getDirection();
        Location from = eye.clone().subtract(0, 0.45, 0).add(direction.clone().multiply(0.8));
        strokes.drill(from, direction, 6, 0.6, 3, 3, cast.color());
        for (int ring = 0; ring < 3; ring++) {
            double away = 1.5 + ring * 1.7;
            double size = 1.2 - ring * 0.25;
            visuals.later(ring, () -> strokes.hoop(from.clone().add(direction.clone().multiply(away)), direction, size, cast.color()));
        }
        hitLine(cast, 6, 0.6, point -> {
            Fx.particle(point, Particle.SNOWFLAKE, 2, 0.08, 0.03);
            Targets.around(cast.player(), point, 0.6).forEach(target -> chill(target, 50, 2));
        });
        Location tip = from.clone().add(direction.clone().multiply(5.5));
        Frame frame = Frame.of(direction);
        for (int arm = 0; arm < 6; arm++) { // 창끝에 피어나는 눈꽃
            double angle = Math.TAU * arm / 6;
            strokes.line(frame.at(tip, Math.cos(angle) * 1.4, Math.sin(angle) * 1.4, 0), tip, Palette.FROST, 0.9);
            for (int way : new int[] {-1, 1}) {
                double bend = angle + way * 0.45;
                strokes.line(frame.at(tip, Math.cos(bend) * 1.15, Math.sin(bend) * 1.15, 0),
                        frame.at(tip, Math.cos(angle) * 0.8, Math.sin(angle) * 0.8, 0), Palette.FROST, 0.7);
            }
        }
        strokes.burst(tip, Particle.SNOWFLAKE, 16, 0.18);
        Fx.puff(tip, 0.9);
    }

    private static void chill(LivingEntity target, int ticks, int amplifier) {
        target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, ticks, amplifier));
        target.setFreezeTicks(Math.max(target.getFreezeTicks(), target.getMaxFreezeTicks()));
    }

    void shell(Cast cast) {
        Player player = cast.player();
        player.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, 160, 2, false, true));
        Location center = player.getLocation().add(0, 1, 0);
        strokes.shell(player.getLocation(), 2.6, 1, 14, cast.color());
        strokes.circle(player::getLocation, 2.6, 26, cast.color());
        strokes.wave(player.getLocation(), 4, 5, cast.color());
        strokes.helix(player::getLocation, 2, 2.8, 3, 9, cast.color());
        strokes.burst(center, Particle.CLOUD, 20, 0.3);
        int[] tick = {0};
        Fx.repeat(plugin, 160, () -> { // 보호막이 있는 동안 도는 등껍질 조각
            if (cast.isOver() || tick[0] > 2 && player.getAbsorptionAmount() <= 0) {
                return false;
            }
            if (tick[0]++ % 2 == 0) {
                for (int i = 0; i < 3; i++) {
                    double turn = tick[0] * 0.12 + Math.TAU * i / 3;
                    Vector out = new Vector(Math.cos(turn), 0, Math.sin(turn));
                    plate(feet(player).add(0, 1, 0).add(out.clone().multiply(1.3)), out, cast.color());
                }
            }
            return true;
        });
        Fx.sound(center, Sound.ITEM_SHIELD_BLOCK, 1, 0.5);
        Fx.sound(center, Sound.ITEM_ARMOR_EQUIP_TURTLE, 1.4, 0.6);
        Fx.sound(center, Sound.BLOCK_CONDUIT_ACTIVATE, 0.8, 1.4);
        for (LivingEntity target : Targets.around(player, center, 3)) {
            Fx.push(target, center, 0.7, 0.25);
        }
    }

    /** 바깥을 향한 육각형 조각 */
    private static void plate(Location center, Vector outward, Palette color) {
        Frame frame = Frame.of(outward);
        for (int i = 0; i < 6; i++) {
            double angle = Math.TAU * i / 6;
            Fx.glow(frame.at(center, Math.cos(angle) * 0.3, Math.sin(angle) * 0.3, 0), color.core(), color.main(), 0.8, 1, 0);
        }
    }

    /** 등 뒤에서 바다가 일어서고, 점점 커지는 파도 셋이 덮친 뒤 소용돌이 속에서 현무가 솟아오른다. */
    void tidalWave(Cast cast) {
        Player player = cast.player();
        Palette color = cast.color();
        Vector direction = Fx.forward(player);
        Frame frame = Frame.of(direction);
        Location start = player.getLocation();
        int gap = 18;
        int first = 26;
        int last = first + gap * 2;
        int crash = last + WAVE_TICKS;
        int whirl = crash + 8;
        int emerge = whirl + 16;
        int slam = emerge + 26;
        Location[] end = {null};
        BeastHead head = new BeastHead(BeastHead.TORTOISE, color);
        Frame facing = Frame.of(frame.direction(0, -0.15, -1));

        Location far = frame.at(start, 0, 0, 2.5 + WAVE_TICKS * WAVE_SPEED);
        Location shore = Visuals.floor(far.clone().add(0, 1.5, 0), 8);
        GuardianFilms.tidalWave(visuals.cinema(), player, direction, shore == null ? far : shore, first, crash, emerge, slam);
        visuals.sky().storm(start, slam + 46);
        Fx.sound(start, Sound.BLOCK_BUBBLE_COLUMN_WHIRLPOOL_AMBIENT, 1.8, 0.5);
        Fx.sound(start, Sound.AMBIENT_UNDERWATER_EXIT, 1.4, 0.5);
        strokes.circle(start::clone, 5, first, color);
        snareLine(cast, start, direction, 2.5 + WAVE_TICKS * WAVE_SPEED + 2, 5, slam + 1);
        Scene scene = new Scene(cast)
                .during(0, first, time -> { // 등 뒤에서 벽처럼 일어서는 바다
                    double tall = Fx.smooth(time / (double) first);
                    swell(frame.at(start, 0, 0, -3.5), frame, time, tall * 1.3, color);
                    Fx.ring(start.clone().add(0, 0.2, 0), 4 - time * 0.08, 6, point -> {
                        Fx.particle(point, Particle.SPLASH, 4, 0.5, 0);
                        Fx.drift(point, Particle.CLOUD, frame.direction(0, 0.04, -0.2));
                    });
                    if (time % 6 == 0) {
                        Score.pulse(start, color, tall);
                    }
                });
        for (int count = 0; count < 3; count++) {
            double size = 0.75 + count * 0.32;
            double power = count == 2 ? 0.5 : 0.3;
            Set<LivingEntity> done = new HashSet<>();
            scene.during(first + gap * count, first + gap * count + WAVE_TICKS, time -> {
                Location at = frame.at(start, 0, 0, 2.5 + time * WAVE_SPEED);
                surge(cast.times(power), at, frame, time, size, done);
            });
        }
        scene.at(crash, () -> {
                    Location at = frame.at(start, 0, 0, 2.5 + WAVE_TICKS * WAVE_SPEED);
                    Location floor = Visuals.floor(at.clone().add(0, 1.5, 0), 8);
                    end[0] = floor == null ? at : floor;
                    pureClimax(cast, end[0], 7, 4);
                    Fx.particle(end[0].clone().add(0, 1.5, 0), Particle.SPLASH, 200, 3, 0.5);
                    Fx.sound(end[0], Sound.BLOCK_BUBBLE_COLUMN_WHIRLPOOL_AMBIENT, 2, 0.7);
                    for (LivingEntity target : hitAround(cast.times(0.3), end[0].clone().add(0, 0.8, 0), 6)) {
                        chill(target, 80, 1);
                    }
                    strokes.circle(end[0]::clone, 7, slam - crash, color);
                })
                .during(whirl, slam, time -> { // 부서진 물이 소용돌이치며 끌어당긴다
                    strokes.vortex(end[0], 1.2, 6.5 - time * 0.05, 1.8 + time * 0.03, time * 0.55, 4, color);
                    Fx.particle(end[0].clone().add(0, 0.4, 0), Particle.BUBBLE_POP, 10, 3, 0.05);
                    strokes.inhale(end[0].clone().add(0, 0.6, 0), 7, Particle.CLOUD, 4);
                    Targets.around(player, end[0], 8).forEach(target -> drag(target, end[0], 0.3));
                    if (time % 8 == 0) {
                        Score.pulse(end[0], color, (double) time / (slam - whirl));
                    }
                })
                .during(emerge, slam, time -> { // 소용돌이 한가운데에서 현무가 고개를 든다
                    double up = Fx.smooth(time / 12.0);
                    head.draw(frame.at(end[0], 0, -2.5 + up * 6.5, 4), facing, new Vector(0, time < 12 ? 0.45 : 0, 0), 4.2, Math.clamp((time - 10) / 6.0, 0.05, 1));
                    if (time == 12) {
                        roar(end[0]);
                        strokes.hoop(frame.at(end[0], 0, 3, -3.5), facing.front(), 3.2, color);
                    }
                })
                .at(slam, () -> { // 물기둥이 터지며 모두 하늘로 솟구친다
                    strokes.pillar(end[0], 20, 2, 10, color);
                    strokes.nova(end[0].clone().add(0, 1, 0), 7, 6, color);
                    strokes.wave(end[0], 9, 7, color);
                    strokes.rubble(end[0], 14, 3);
                    strokes.burst(end[0].clone().add(0, 1, 0), Particle.CLOUD, 40, 0.6);
                    Fx.ring(end[0].clone().add(0, 1, 0), 3, 8, point -> Fx.puff(point, 1.9));
                    Fx.particle(end[0].clone().add(0, 2, 0), Particle.SPLASH, 250, 2.5, 0.8);
                    Score.impact(end[0], color);
                    Fx.sound(end[0], Sound.ITEM_TRIDENT_RIPTIDE_3, 1.4, 0.6);
                    for (LivingEntity target : hitAround(cast.times(0.4), end[0].clone().add(0, 1, 0), 7)) {
                        Fx.push(target, end[0], 0.2, 1.2);
                    }
                    aftershock(cast, end[0], 9, 3);
                })
                .during(slam, slam + 24, time -> Fx.particle(end[0].clone().add(0, 5, 0), Particle.SPLASH, 30, 3, 0))
                .play();
    }

    /** 나아가는 파도의 한순간. 닿은 적은 한 번씩 맞고 함께 쓸려 간다. */
    private void surge(Cast cast, Location at, Frame frame, int time, double size, Set<LivingEntity> done) {
        swell(at, frame, time, size * Math.min(1, (time + 4) / 7.0), cast.color());
        if (time == 0) {
            Fx.sound(at, Sound.ENTITY_PLAYER_SPLASH_HIGH_SPEED, 0.9 + size * 0.4, 1.05 - size * 0.3); // 큰 파도일수록 낮고 크게
            Fx.sound(at, Sound.ITEM_TRIDENT_RIPTIDE_1, 0.6 + size * 0.4, 0.9 - size * 0.25);
            strokes.wave(at, 4 * size, 4, cast.color());
        }
        if (time % 7 == 3) {
            Fx.sound(at, Sound.ENTITY_GENERIC_SPLASH, 0.9, 0.6);
        }
        Set<LivingEntity> touched = new HashSet<>();
        for (double across = -3.4 * size; across <= 3.4 * size; across += 1.5) {
            touched.addAll(Targets.around(cast.player(), frame.at(at, across, 1, 0), 1.5));
        }
        for (LivingEntity target : touched) {
            if (done.add(target)) {
                hit(cast, target);
                chill(target, 60, 1);
            }
            visuals.stun().carry(target, frame.front().clone().multiply(0.85).setY(0.22));
        }
    }

    /** 현무의 낮고 깊은 울음 */
    private static void roar(Location at) {
        Fx.sound(at, Sound.ENTITY_ELDER_GUARDIAN_DEATH, 1.6, 0.5);
        Fx.sound(at, Sound.ENTITY_RAVAGER_ROAR, 1.2, 0.5);
        Fx.sound(at, Sound.ENTITY_ELDER_GUARDIAN_CURSE, 0.6, 0.6);
    }

    /** 앞으로 말리며 밀려오는 물의 벽 */
    private static void swell(Location at, Frame frame, int time, double size, Palette color) {
        double half = 4.5 * Math.max(0.6, size);
        for (double across = -half; across <= half; across += 0.5) {
            double bend = -across * across * 0.05 / Math.max(0.6, size);
            double height = (3.4 + Math.sin(across * 1.3 + time * 0.5) * 0.5) * size;
            for (int part = 0; part < 9; part++) {
                double curl = part / 8.0;
                boolean crest = curl > 0.8;
                Fx.glow(frame.at(at, across + Fx.random(-0.15, 0.15), Math.sin(curl * 1.75) * height, bend + curl * curl * curl * 1.9 * size),
                        crest ? color.core() : color.main(), crest ? color.main() : color.deep(), 1.7, 1, 0);
            }
            if (Math.random() < 0.4) { // 물마루의 흰 거품
                Location crest = frame.at(at, across, height, bend + 1.6 * size);
                Fx.drift(crest, Particle.CLOUD, frame.direction(0, 0.05, 0.25));
                Fx.particle(crest, Particle.SPLASH, 5, 0.4, 0);
            }
        }
        Fx.particle(at.clone().add(0, 0.3, 0), Particle.BUBBLE_POP, 12, 2.5, 0.05);
    }

    /** 현무의 등껍질이 하늘을 덮고 뱀이 둘레를 감아 돈다. 끝나면 진이 오므라들며 폭발한다. */
    void sanctuary(Cast cast) {
        Player player = cast.player();
        Palette color = cast.color();
        Location center = player.getLocation();
        Location middle = center.clone().add(0, 1, 0);
        Frame frame = Frame.of(Fx.forward(player));
        Frame outward = Frame.of(frame.direction(0, 0.05, 1));
        BeastHead head = new BeastHead(BeastHead.TORTOISE, color);
        BeastHead serpent = new BeastHead(BeastHead.SERPENT, color);
        int close = SANCTUARY_TICKS - 26;

        GuardianFilms.sanctuary(visuals.cinema(), player, frame.front(), SANCTUARY_RADIUS, 24);
        visuals.sky().storm(center, SANCTUARY_TICKS + 30);
        Fx.sound(center, Sound.BLOCK_CONDUIT_ACTIVATE, 1.4, 0.7);
        Fx.sound(center, Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 0.9, 0.6);
        strokes.circle(center::clone, SANCTUARY_RADIUS, SANCTUARY_TICKS, color);
        snare(cast, middle::clone, SANCTUARY_RADIUS + 0.5, SANCTUARY_TICKS + 1);
        strokes.shell(center, SANCTUARY_RADIUS, 2, 44, color);
        strokes.rubble(center, 14, SANCTUARY_RADIUS * 0.9);
        strokes.dragon(time -> coil(center, time), SANCTUARY_TICKS, 0.8, color, (at, speed) ->
                serpent.draw(at, Frame.of(speed), speed, 1.3, 0.35 + Math.sin(Math.toRadians(at.getX() * 90)) * 0.3));
        new Scene(cast)
                .during(4, 60, time -> { // 진의 앞에서 현무가 고개를 들고 포효한다
                    double up = Fx.smooth(time / 16.0);
                    double gone = time > 46 ? (time - 46) / 10.0 : 0;
                    head.draw(frame.at(center, 0, -1.2 + up * 3.4 - gone * 3, SANCTUARY_RADIUS - 0.6), outward, new Vector(0, time < 16 ? 0.2 : 0, 0), 2.2,
                            Math.clamp((time - 18) / 6.0, 0.05, 1) * (1 - gone));
                    if (time == 20) {
                        roar(center);
                        strokes.wave(center, SANCTUARY_RADIUS + 2, 8, color);
                        strokes.hoop(frame.at(center, 0, 2, SANCTUARY_RADIUS + 3), outward.front(), 2, color);
                        visuals.lightning(frame.at(center, 0, 0, SANCTUARY_RADIUS + 1), false);
                    }
                })
                .every(0, 40, 5, turn -> Fx.ring(center, SANCTUARY_RADIUS * 0.95, 6, point -> { // 여섯 모서리의 물기둥
                    strokes.pillar(point, turn == 0 ? 14 : 7, 0.35, 5, color);
                    Fx.particle(point.clone().add(0, 0.4, 0), Particle.SPLASH, 12, 0.3, 0.2);
                }))
                .every(0, 20, 10, turn -> {
                    strokes.wave(center, SANCTUARY_RADIUS, 9, color);
                    Fx.sound(center, Sound.BLOCK_CONDUIT_AMBIENT_SHORT, 1, 0.8);
                    Fx.sound(center, Sound.ENTITY_GENERIC_SPLASH, 0.4, 0.8);
                    for (LivingEntity target : hitAround(cast, middle, SANCTUARY_RADIUS)) {
                        chill(target, 30, 2);
                    }
                    heal(player, center);
                })
                .during(0, SANCTUARY_TICKS, time -> shimmer(center, time, color))
                .at(close, () -> {
                    strokes.shell(center, SANCTUARY_RADIUS, 2, 24, color);
                    Fx.sound(center, Sound.BLOCK_CONDUIT_DEACTIVATE, 1.4, 0.6);
                })
                .during(close, SANCTUARY_TICKS, time -> { // 진이 오므라들며 물을 한데 모은다
                    strokes.orb(center.clone().add(0, 2.5, 0), 0.4 + time * 0.06, 18 + time, color);
                    strokes.inhale(center.clone().add(0, 2.5, 0), SANCTUARY_RADIUS, time % 2 == 0 ? Particle.CLOUD : Particle.END_ROD, 8);
                    Fx.ring(center.clone().add(0, 0.2, 0), SANCTUARY_RADIUS * (1 - time / 30.0), 24, point ->
                            Fx.glow(point, color.core(), color.main(), 1.6, 1, 0.02));
                    Targets.around(player, middle, SANCTUARY_RADIUS).forEach(target -> drag(target, center, 0.22));
                    if (time % 6 == 0) {
                        Score.pulse(center, color, time / 26.0);
                    }
                })
                .at(SANCTUARY_TICKS, () -> {
                    pureClimax(cast, center, SANCTUARY_RADIUS + 1, 8);
                    Fx.particle(middle, Particle.SPLASH, 200, 3, 0.8);
                    for (LivingEntity target : hitAround(cast.times(4), middle, SANCTUARY_RADIUS + 1)) {
                        Fx.push(target, center, 0.8, 0.7);
                    }
                    aftershock(cast, center, 10, 3);
                })
                .play();
    }

    /** 진의 가장자리를 감아 도는 뱀의 길 */
    private static Location coil(Location center, double time) {
        double angle = time * 0.115;
        double rise = Math.min(1, time / 20);
        return center.clone().add(Math.cos(angle) * (SANCTUARY_RADIUS + 0.4), (1.3 + Math.sin(angle * 2.3) * 0.9) * rise,
                Math.sin(angle) * (SANCTUARY_RADIUS + 0.4));
    }

    /** 진 안에서 피어오르는 물빛 */
    private static void shimmer(Location center, int time, Palette color) {
        if (time % 3 == 0) {
            double turn = Fx.random(0, Math.TAU);
            double away = Math.sqrt(Math.random()) * SANCTUARY_RADIUS;
            Location point = center.clone().add(Math.cos(turn) * away, 0.3, Math.sin(turn) * away);
            Fx.glow(point, color.core(), color.main(), 1.6, 3, 0.3);
            Fx.drift(point, Particle.END_ROD, new Vector(0, 0.12, 0));
        }
    }

    /** 진 안의 플레이어를 모두 회복시킨다. 쓴 사람이 시네마틱을 보느라 카메라로 나가 있어도 진 안에 있는 것으로 본다. */
    private void heal(Player caster, Location center) {
        Set<Player> players = new HashSet<>(center.getNearbyPlayers(SANCTUARY_RADIUS));
        if (feet(caster).distanceSquared(center) < SANCTUARY_RADIUS * SANCTUARY_RADIUS) {
            players.add(caster);
        }
        for (Player player : players) {
            if (!player.isDead()) {
                double max = StatEffects.maxHealth(player);
                player.setHealth(Math.min(max, player.getHealth() + max * 0.05));
                Fx.particle(feet(player).add(0, 1.2, 0), Particle.HEART, 2, 0.4, 0);
            }
        }
    }
}

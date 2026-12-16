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

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** 주작의 단검의 스킬 */
final class PhoenixArts extends Arts {

    private static final int BURN_TICKS = 80;
    private static final int REBIRTH_TICKS = 240;

    private final Passives passives;
    /** 환생을 준비한 플레이어와 되살아날 때의 폭발 */
    private final Map<UUID, Cast> rebirths = new HashMap<>();

    PhoenixArts(Plugin plugin, CombatListener combat, Visuals visuals, Passives passives) {
        super(plugin, combat, visuals);
        this.passives = passives;
    }

    static void ignite(LivingEntity target) {
        target.setFireTicks(Math.max(target.getFireTicks(), BURN_TICKS));
    }

    void feathers(Cast cast) {
        Location eye = cast.player().getEyeLocation();
        Fx.sound(eye, Sound.ENTITY_BLAZE_SHOOT, 0.5, 1.7);
        Fx.sound(eye, Sound.ENTITY_PHANTOM_FLAP, 0.6, 1.8);
        strokes.slash(eye.clone().subtract(0, 0.5, 0), eye.getDirection(), 0, 1.8, 110, 2, cast.color());
        for (int degrees : new int[] {-10, 0, 10}) {
            Vector direction = eye.getDirection().rotateAroundY(Math.toRadians(degrees));
            Frame frame = Frame.of(direction);
            fly(cast, direction, 1.5, 12, 0.4, point -> {
                for (int part = -3; part <= 3; part++) { // 앞이 뾰족한 깃털
                    Fx.glow(frame.at(point, part * 0.11, 0, -Math.abs(part) * 0.2), part == 0 ? cast.color().core() : cast.color().main(),
                            cast.color().deep(), 0.85, 1, 0);
                }
                Fx.drift(point, Particle.ELECTRIC_SPARK, direction);
                Fx.particle(point, Particle.SMALL_FLAME, 1, 0.03, 0.01);
            }, (end, target) -> {
                strokes.burst(end, Particle.FLAME, 14, 0.14);
                strokes.hoop(end, direction, 0.8, cast.color());
                Fx.glow(end, cast.color().core(), cast.color().main(), 1.4, 6, 0.2);
                if (target != null) {
                    hit(cast, target);
                    ignite(target);
                }
            });
        }
    }

    void glide(Cast cast) {
        Player player = cast.player();
        Fx.sound(player.getLocation(), Sound.ITEM_FIRECHARGE_USE, 1, 0.8);
        Fx.sound(player.getLocation(), Sound.ENTITY_PHANTOM_FLAP, 1.2, 1);
        Fx.sound(player.getLocation(), Sound.ITEM_TRIDENT_RIPTIDE_1, 0.7, 1.2);
        Vector forward = Fx.forward(player);
        strokes.wave(player.getLocation(), 3, 4, cast.color());
        strokes.hoop(player.getLocation().add(0, 1, 0), forward, 1.8, cast.color());
        int[] tick = {0};
        charge(cast, 1.9, 0.2, 11, 2, point -> {
            if (tick[0] % 2 == 0) {
                strokes.bird(point.clone().add(0, 0.3, 0), forward, forward, Math.sin(tick[0] * 0.9) * 0.8, 0.85, cast.color());
            }
            tick[0]++;
            Location ground = point.clone().subtract(0, 0.8, 0);
            for (int wait : new int[] {2, 8, 14}) { // 지나간 자리에 남아 타오르는 불길
                visuals.later(wait, () -> {
                    Fx.particle(ground, Particle.FLAME, 8, 0.5, 0.03);
                    Fx.glow(ground, cast.color().core(), cast.color().deep(), 2, 4, 0.5);
                });
            }
            Fx.particle(ground, Particle.LAVA, 2, 0.3, 0);
            Targets.around(player, point, 2).forEach(PhoenixArts::ignite);
        });
    }

    /** 하늘에 뜬 불의 알에서 주작이 깨어나 적진을 가르고, 하늘에 올라 불의 깃을 쏟은 뒤 내리꽂힌다. */
    void phoenix(Cast cast) {
        Player player = cast.player();
        Palette color = cast.color();
        Location start = player.getLocation();
        Vector aim = aimedGround(player, 22).toVector().subtract(start.toVector());
        Vector flat = aim.clone().setY(0);
        // 너무 가까우면 날아갈 자리가 없으므로 조금 앞으로 옮긴다
        Vector forward = flat.lengthSquared() < 1 ? Fx.forward(player) : flat.clone().normalize();
        Location spot = flat.length() < 8 ? start.clone().add(forward.clone().multiply(8)) : start.clone().add(aim);
        Location floor = Visuals.floor(spot.clone().add(0, 2, 0), 24);
        Location center = floor == null ? spot : floor;
        Location egg = start.clone().add(forward.clone().multiply(4)).add(0, 5, 0);
        Location sky = center.clone().add(forward.clone().multiply(3)).add(0, 9, 0);
        Location beyond = center.clone().add(forward.clone().multiply(9)).add(0, 4, 0);
        int hatch = 30;
        int swoop = hatch + 14;
        int rise = swoop + 22;
        int rain = rise + 18;
        int dive = rain + 42;
        int impact = dive + 8;
        Set<LivingEntity> swept = new HashSet<>();

        GuardianFilms.phoenix(visuals.cinema(), player, forward, center, egg, sky, time -> time < swoop ? egg.clone()
                : time < rise ? swoopPath(egg, center, beyond, (time - swoop) / (rise - swoop))
                : Fx.curve(beyond, beyond.clone().add(forward.clone().multiply(5)).add(0, 8, 0), sky, (time - rise) / (rain - rise)),
                hatch, swoop, rain, dive, impact);
        visuals.sky().night(center, impact + 36);
        strokes.circle(start::clone, 3.5, hatch, color);
        strokes.circle(center::clone, 7, impact, color);
        snare(cast, center::clone, 8.5, impact + 1);
        snareLine(cast, center, forward, 9, 4, rise); // 주작이 스쳐 가는 길
        Fx.sound(start, Sound.ENTITY_BLAZE_BURN, 1.4, 0.6);
        Fx.sound(start, Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 1, 0.6);
        new Scene(cast)
                .during(0, hatch, time -> { // 불길이 모여 알이 된다
                    double grown = Fx.smooth(time / (double) hatch);
                    strokes.orb(egg, 0.4 + grown * 1.5, 22 + (int) (grown * 24), color);
                    strokes.inhale(egg, 5.5, time % 2 == 0 ? Particle.FLAME : Particle.CLOUD, 7);
                    for (int strand = 0; strand < 3; strand++) { // 땅에서 감겨 오르는 세 줄기 불
                        double along = (time % 10 + strand / 3.0) / 10;
                        double angle = along * 5 + Math.TAU * strand / 3;
                        Location base = start.clone().add(forward.clone().multiply(4 * along)).add(0, 5 * along, 0);
                        Fx.glow(base.add(Math.cos(angle) * 2 * (1 - along), 0, Math.sin(angle) * 2 * (1 - along)), color.core(), color.main(), 1.6, 3, 0.1);
                    }
                    if (time % 8 == 0) {
                        strokes.hoop(egg, forward, 2.2 + grown, color);
                        Score.pulse(egg, color, grown);
                    }
                })
                .at(hatch, () -> {
                    Fx.flash(egg, color.core());
                    strokes.nova(egg, 4.5, 5, color);
                    strokes.burst(egg, Particle.FLAME, 80, 0.5);
                    strokes.burst(egg, Particle.CLOUD, 24, 0.5);
                    Fx.ring(egg, 1.6, 6, point -> Fx.puff(point, 1.6));
                    Fx.sound(egg, Sound.ENTITY_GENERIC_EXPLODE, 1.2, 1);
                    Fx.sound(egg, Sound.ENTITY_TURTLE_EGG_HATCH, 1.8, 0.5);
                    cry(egg, 1.25);
                })
                .during(hatch, swoop, time -> { // 날개를 활짝 편다
                    double grown = Fx.smooth(time / 10.0);
                    if (time == 4) {
                        Fx.sound(egg, Sound.ENTITY_ENDER_DRAGON_FLAP, 1.6, 0.6);
                    }
                    if (time % 2 == 0) {
                        strokes.bird(egg, forward, 0.2 + Math.sin(time * 0.5) * 0.9, 0.9 + grown * 0.9, color);
                    }
                })
                .during(swoop, rise, time -> { // 땅을 스치며 적진을 가른다
                    double along = (time + 1) / 22.0;
                    Location at = swoopPath(egg, center, beyond, along);
                    if (time == 0) {
                        Fx.sound(at, Sound.ITEM_TRIDENT_RIPTIDE_3, 1.4, 0.8);
                        Fx.sound(at, Sound.ENTITY_BLAZE_BURN, 1.4, 1);
                    }
                    Vector speed = swoopPath(egg, center, beyond, along + 0.045).toVector().subtract(at.toVector());
                    Vector heading = speed.lengthSquared() < 1e-4 ? forward : speed;
                    strokes.bird(at, heading, speed, Math.sin(time * 0.8) * 1.1, 1.7, color);
                    Fx.particle(at, Particle.FLAME, 16, 1.5, 0.05);
                    Fx.particle(at, Particle.LAVA, 4, 1, 0);
                    if (time % 5 == 0) {
                        strokes.hoop(at, heading, 3, color);
                        Fx.sound(at, Sound.ENTITY_ENDER_DRAGON_FLAP, 1.2, 0.9);
                    }
                    for (LivingEntity target : Targets.around(player, at, 4)) {
                        if (swept.add(target)) {
                            hit(cast, target);
                            ignite(target);
                            Fx.push(target, at, 0.3, 0.5);
                        }
                    }
                })
                .during(rise, rain, time -> { // 되돌아 하늘로 솟구친다
                    double along = (time + 1) / 18.0;
                    Location via = beyond.clone().add(forward.clone().multiply(5)).add(0, 8, 0);
                    Location at = Fx.curve(beyond, via, sky, along);
                    Vector speed = Fx.curve(beyond, via, sky, Math.min(1, along + 0.05)).toVector().subtract(at.toVector());
                    strokes.bird(at, along > 0.75 || speed.lengthSquared() < 1e-4 ? facing(forward) : speed, speed, Math.sin(time * 0.8), 1.7, color);
                    Fx.particle(at, Particle.FLAME, 8, 1.2, 0.04);
                })
                .during(rain, dive, time -> { // 하늘을 덮은 날개에서 불의 깃이 쏟아진다
                    if (time % 2 == 0) {
                        strokes.bird(sky, facing(forward), 0.35 + Math.sin(time * 0.35) * 0.8, 1.8 + Fx.smooth(time / 12.0) * 0.6, color);
                    }
                    if (time == 3) {
                        cry(sky, 1);
                    }
                    if (time % 14 == 0) {
                        Fx.sound(sky, Sound.ENTITY_ENDER_DRAGON_FLAP, 1.6, 0.6);
                    }
                    if (time > 5) {
                        for (int i = 0; i < 2; i++) {
                            rainFeather(center, sky, color);
                        }
                    }
                    if (time % 6 == 5) {
                        strokes.wave(center, 6, 4, color);
                        Fx.sound(center, Sound.ENTITY_BLAZE_SHOOT, 0.8, 1.1 + Fx.random(0, 0.3));
                        Fx.sound(center, Sound.ENTITY_GENERIC_EXPLODE, 0.35, 1.5);
                        for (LivingEntity target : hitAround(cast.times(0.1), center.clone().add(0, 0.5, 0), 6)) {
                            ignite(target);
                        }
                    }
                })
                .during(dive, impact, time -> { // 날개를 접고 떨어진다
                    double along = Math.pow((time + 1) / 8.0, 1.5);
                    Vector drop = center.toVector().subtract(sky.toVector());
                    Location at = sky.clone().add(drop.clone().multiply(along));
                    strokes.bird(at, drop, drop.clone().multiply(0.16), -1.2, 2 - along * 0.5, color);
                    Fx.particle(at, Particle.FLAME, 24, 1.2, 0.08);
                    if (time == 0) {
                        Fx.sound(center, Sound.ITEM_TRIDENT_RIPTIDE_3, 1.5, 1.1);
                        cry(center, 1.5);
                    }
                })
                .at(impact, () -> {
                    pureClimax(cast, center, 8, 6);
                    strokes.burst(center.clone().add(0, 1, 0), Particle.FLAME, 140, 0.6);
                    for (LivingEntity target : hitAround(cast.times(0.5), center.clone().add(0, 1, 0), 7)) {
                        ignite(target);
                        Fx.push(target, center, 0.6, 0.7);
                    }
                    aftershock(cast, center, 9, 3);
                })
                .during(impact, impact + 44, time -> smolder(cast, center, time))
                .play();
    }

    /** 불새의 긴 울음. 높은 소리와 낮은 소리를 겹친다. */
    private static void cry(Location at, double pitch) {
        Fx.sound(at, Sound.ENTITY_PHANTOM_DEATH, 1.8, pitch);
        Fx.sound(at, Sound.ENTITY_ENDER_DRAGON_GROWL, 0.7, Math.min(2, pitch * 1.5));
    }

    /** 얼굴을 쓴 사람에게 돌리고 조금 내려다보는 방향 */
    private static Vector facing(Vector forward) {
        return forward.clone().multiply(-1).setY(-0.35).normalize();
    }

    /** 알에서 땅으로 내려왔다가 다시 떠오르는 길. 가운데에서 center를 지난다. */
    private static Location swoopPath(Location egg, Location center, Location beyond, double along) {
        Location low = center.clone().add(0, 1.8, 0);
        Vector via = low.toVector().multiply(2).subtract(egg.toVector().add(beyond.toVector()).multiply(0.5));
        return Fx.curve(egg, via.toLocation(egg.getWorld()), beyond, along);
    }

    private void rainFeather(Location center, Location sky, Palette color) {
        double angle = Fx.random(0, Math.TAU);
        double away = Math.sqrt(Math.random()) * 6.5;
        Location land = center.clone().add(Math.cos(angle) * away, 0.1, Math.sin(angle) * away);
        Location from = sky.clone().add(Math.cos(angle) * away * 0.8, 0, Math.sin(angle) * away * 0.8);
        Vector fall = land.toVector().subtract(from.toVector());
        Frame frame = Frame.of(fall);
        int[] tick = {0};
        Fx.repeat(plugin, 7, () -> {
            double along = ++tick[0] / 7.0;
            Location at = from.clone().add(fall.clone().multiply(along));
            for (double back = 0; back < 1.4; back += 0.2) {
                Fx.glow(frame.at(at, Math.sin(back * 4) * 0.1, 0, -back), back < 0.5 ? color.core() : color.main(), color.deep(), 1.5 - back * 0.6, 1, 0);
            }
            Fx.drift(at, Particle.ELECTRIC_SPARK, fall.clone().multiply(4 / 7.0));
            if (tick[0] == 7) {
                strokes.burst(land, Particle.FLAME, 6, 0.14);
                Fx.puff(land.clone().add(0, 0.3, 0), 0.8);
            }
            return true;
        });
    }

    /** 폭발한 자리에 남아 타오르는 불기둥. 들어서면 불이 붙는다. */
    private void smolder(Cast cast, Location center, int time) {
        double left = 1 - time / 44.0;
        strokes.vortex(center, 3.2 * left + 0.4, 1.2 * left + 0.2, 8 * left + 1, time * 0.5, 3, cast.color());
        Fx.particle(center.clone().add(0, 0.4, 0), Particle.FLAME, 10, 2 * left + 0.3, 0.05);
        if (time % 10 == 0) {
            Targets.around(cast.player(), center, 4).forEach(PhoenixArts::ignite);
            Fx.sound(center, Sound.ENTITY_BLAZE_BURN, 0.4 + left, 0.8);
        }
    }

    /** 불의 알에 감싸였다가 날개를 펴며 깨어난다. 쓰러지면 한 번 되살아난다. */
    void prepareRebirth(Cast cast) {
        Player player = cast.player();
        Palette color = cast.color();
        Vector forward = Fx.forward(player);
        int crack = 40;
        Film film = GuardianFilms.rebirth(visuals.cinema(), player, forward, crack);
        int ready = REBIRTH_TICKS + (film == null ? 0 : film.length()); // 시네마틱을 본 만큼 더 이어진다
        passives.give(player, Passives.Buff.REBIRTH, ready);
        rebirths.put(player.getUniqueId(), cast);
        Fx.sound(feet(player), Sound.ENTITY_BLAZE_BURN, 1.2, 0.7);
        Fx.sound(feet(player), Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 1, 0.8);
        strokes.circle(() -> feet(player), 3.6, crack + 10, color);
        strokes.circle(() -> feet(player), 1.8, ready, color);
        snare(cast, () -> feet(player), 6, crack + 1);
        new Scene(cast)
                .during(0, crack, time -> { // 알 껍데기가 위아래에서 닫혀 온다
                    Location chest = feet(player).add(0, 1.1, 0);
                    double closed = Fx.smooth(time / 24.0);
                    for (int i = 0; i < 26; i++) {
                        double height = Fx.random(-1, 1) * closed;
                        double wide = Math.sqrt(Math.max(0, 1 - height * height)) * (height > 0 ? 1.7 : 1.9);
                        double angle = time * 0.25 + i * 2.39996;
                        Location shell = chest.clone().add(Math.cos(angle) * wide, height * 2.3 * (height > 0 ? 1.15 : 0.7), Math.sin(angle) * wide);
                        Fx.glow(shell, i % 5 == 0 ? color.core() : color.main(), color.deep(), 1.3, 1, 0);
                    }
                    if (time % 2 == 0) {
                        strokes.inhale(chest, 5, Particle.FLAME, 5);
                    }
                    if (time % 10 == 0) {
                        Score.pulse(chest, color, (double) time / crack);
                        strokes.wave(feet(player), 3 + time * 0.05, 5, color);
                    }
                })
                .at(crack, () -> {
                    Location body = feet(player);
                    Location chest = body.clone().add(0, 1.1, 0);
                    strokes.pillar(body, 20, 1.1, 8, color);
                    strokes.nova(chest, 5, 5, color);
                    strokes.wave(body, 7, 7, color);
                    strokes.burst(chest, Particle.FLAME, 70, 0.45);
                    strokes.burst(chest, Particle.END_ROD, 20, 0.35);
                    Fx.sound(body, Sound.ENTITY_TURTLE_EGG_HATCH, 1.8, 0.6);
                    Fx.sound(body, Sound.ENTITY_DRAGON_FIREBALL_EXPLODE, 0.9, 1.1);
                    cry(body, 1.35);
                    Targets.around(player, body, 5).forEach(target -> {
                        ignite(target);
                        Fx.push(target, body, 0.7, 0.35);
                    });
                })
                .during(crack, crack + 34, time -> { // 등 뒤에 돋아 크게 펄럭이는 불의 날개
                    if (time % 2 == 0) {
                        strokes.bird(feet(player).add(0, 1.5 + time * 0.05, 0).subtract(forward.clone().multiply(1.3)), forward,
                                Math.sin(time * 0.35) * 1.2, 1.1 + Fx.smooth(time / 12.0) * 0.5, color);
                    }
                    if (time % 9 == 0) {
                        Fx.sound(feet(player), Sound.ENTITY_ENDER_DRAGON_FLAP, 0.9, 1);
                    }
                })
                .play();
        int[] tick = {0};
        Fx.repeat(plugin, ready, () -> {
            if (cast.isOver() || !passives.has(player, Passives.Buff.REBIRTH)) {
                return false;
            }
            int time = tick[0]++;
            Location center = feet(player).add(0, 0.2 + time % 40 * 0.05, 0);
            for (int i = 0; i < 3; i++) {
                double turn = time * 0.35 + Math.TAU * i / 3;
                Fx.glow(center.clone().add(Math.cos(turn) * 0.9, 0, Math.sin(turn) * 0.9), color.core(), color.main(), 1.2, 1, 0.02);
            }
            if (time % 3 == 0) {
                Fx.particle(feet(player).add(0, 0.2, 0), Particle.FLAME, 1, 0.4, 0.02);
            }
            return true;
        });
    }

    /** 죽을 피해를 받았을 때 대신 되살아난다. 흩어진 불씨가 모여 알이 되고, 깨지면서 주작이 솟아오른다. */
    void rebirth(Player player) {
        passives.end(player, Passives.Buff.REBIRTH);
        player.setHealth(StatEffects.maxHealth(player) / 2);
        player.setFireTicks(0);
        player.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 80, 4, false, true));
        Palette color = Palette.PHOENIX;
        Location ground = player.getLocation();
        Location heart = ground.clone().add(0, 1.2, 0);
        Vector forward = Fx.forward(player);
        Cast cast = rebirths.remove(player.getUniqueId());
        int burst = 26;
        GuardianFilms.revival(visuals.cinema(), player, forward, burst);
        visuals.sky().night(ground, 80);
        Fx.sound(ground, Sound.BLOCK_BEACON_DEACTIVATE, 1.2, 0.6);
        Fx.sound(ground, Sound.BLOCK_FIRE_EXTINGUISH, 1, 0.6);
        Fx.sound(ground, Sound.PARTICLE_SOUL_ESCAPE, 2, 0.6);
        Fx.particle(heart, Particle.TOTEM_OF_UNDYING, 60, 0.6, 0.5);
        strokes.burst(heart, Particle.LARGE_SMOKE, 24, 0.2);
        strokes.circle(ground::clone, 8, 80, color);
        if (cast != null) {
            snare(cast, ground::clone, 8, burst + 1);
        }
        int[] tick = {0};
        Fx.repeat(plugin, burst + 60, () -> {
            int time = tick[0]++;
            if (time < burst) {
                strokes.orb(heart, 0.5 + time * 0.06, 20 + time, color);
                strokes.inhale(heart, 7, time % 2 == 0 ? Particle.FLAME : Particle.CLOUD, 9);
                if (time % 6 == 0) {
                    strokes.wave(ground, 8 - time * 0.2, 4, color);
                    Score.pulse(ground, color, (double) time / burst);
                }
                return true;
            }
            if (time == burst) {
                erupt(player, cast, ground, heart);
            }
            int flown = time - burst;
            if (flown % 2 == 0) {
                double up = Fx.smooth(flown / 46.0);
                strokes.bird(ground.clone().add(0, 2 + up * 10, 0), flown < 30 ? forward : facing(forward), new Vector(0, 0.2, 0),
                        Math.sin(flown * 0.4) * 1.4, 1.4 + up * 1.2, color);
            }
            if (flown < 40) {
                strokes.vortex(ground, 1.2, 3.5, 7, flown * 0.5, 3, color);
            }
            if (flown % 12 == 0) {
                Fx.sound(ground, Sound.ENTITY_ENDER_DRAGON_FLAP, 1.2, 0.8);
            }
            return true;
        });
    }

    private void erupt(Player player, Cast cast, Location ground, Location heart) {
        Fx.flash(heart, Palette.PHOENIX.core());
        strokes.burst(heart, Particle.FLAME, 150, 0.6);
        cry(ground, 1);
        Fx.sound(ground, Sound.ITEM_TOTEM_USE, 1.2, 1);
        if (cast != null && player.isOnline()) {
            pureClimax(cast, ground, 8, 8);
            for (LivingEntity target : hitAround(cast, heart, 7.5)) {
                ignite(target);
                Fx.push(target, ground, 1, 0.6);
            }
            aftershock(cast, ground, 9, 3);
        }
    }
}

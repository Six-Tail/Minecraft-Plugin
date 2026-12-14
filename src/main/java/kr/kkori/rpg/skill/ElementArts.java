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
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** 주작의 단검과 현무의 창의 스킬 */
final class ElementArts extends Arts {

    private static final int BURN_TICKS = 80;
    private static final int REBIRTH_TICKS = 240;
    private static final int SANCTUARY_TICKS = 200;
    private static final double SANCTUARY_RADIUS = 7;
    /** 불새가 날아가기 전에 날개를 펴는 시간 */
    private static final int SPREAD = 10;

    private final Passives passives;
    /** 환생을 준비한 플레이어와 되살아날 때의 폭발 */
    private final Map<UUID, Cast> rebirths = new HashMap<>();

    ElementArts(Plugin plugin, CombatListener combat, Visuals visuals, Passives passives) {
        super(plugin, combat, visuals);
        this.passives = passives;
    }

    static void ignite(LivingEntity target) {
        target.setFireTicks(Math.max(target.getFireTicks(), BURN_TICKS));
    }

    // 주작

    void feathers(Cast cast) {
        Location eye = cast.player().getEyeLocation();
        Fx.sound(eye, Sound.ENTITY_BLAZE_SHOOT, 0.5, 1.7);
        for (int degrees : new int[] {-10, 0, 10}) {
            Vector direction = eye.getDirection().rotateAroundY(Math.toRadians(degrees));
            Frame frame = Frame.of(direction);
            fly(cast, direction, 1.5, 12, 0.4, point -> {
                for (int part = -2; part <= 2; part++) { // 앞이 뾰족한 깃털
                    Fx.glow(frame.at(point, part * 0.12, 0, -Math.abs(part) * 0.2), part == 0 ? cast.color().core() : cast.color().main(),
                            cast.color().deep(), 0.8, 1, 0);
                }
                Fx.particle(point, Particle.SMALL_FLAME, 1, 0.03, 0.01);
            }, (end, target) -> {
                strokes.burst(end, Particle.FLAME, 12, 0.12);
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
        Fx.sound(player.getLocation(), Sound.ENTITY_PHANTOM_FLAP, 1, 1.2);
        Vector forward = Fx.forward(player);
        strokes.wave(player.getLocation(), 3, 4, cast.color());
        int[] tick = {0};
        charge(cast, 1.9, 0.2, 11, 2, point -> {
            if (tick[0] % 2 == 0) {
                strokes.bird(point.clone().add(0, 0.3, 0), forward, Math.sin(tick[0] * 0.9) * 0.8, 0.75, cast.color());
            }
            tick[0]++;
            Location ground = point.clone().subtract(0, 0.8, 0);
            visuals.later(2, () -> { // 지나간 자리에 남아 타오르는 불길
                Fx.particle(ground, Particle.FLAME, 14, 0.5, 0.03);
                Fx.glow(ground, cast.color().core(), cast.color().deep(), 2, 6, 0.5);
            });
            Fx.particle(ground, Particle.LAVA, 2, 0.3, 0);
            Targets.around(player, point, 2).forEach(ElementArts::ignite);
        });
    }

    void phoenix(Cast cast) {
        Player player = cast.player();
        Location eye = player.getEyeLocation();
        Vector direction = eye.getDirection();
        Location behind = player.getLocation().subtract(Fx.forward(player));
        Location perch = behind.clone().add(0, 3.4, 0);
        Fx.sound(perch, Sound.ENTITY_PHANTOM_DEATH, 1.2, 1.4);
        Fx.sound(perch, Sound.ENTITY_BLAZE_SHOOT, 1, 0.5);
        strokes.helix(player::getLocation, 2.2, 5, 4, 9, cast.color());
        visuals.light(behind, 24, 2.4, 6, cast.color());
        Location at = eye.clone().add(direction.clone().multiply(2));
        Set<LivingEntity> done = new HashSet<>();
        int[] tick = {0};
        Fx.repeat(plugin, SPREAD + 27, () -> {
            if (!player.isOnline()) {
                return false;
            }
            int time = tick[0]++;
            if (time < SPREAD) { // 등 뒤에서 날개를 펴며 떠오른다
                if (time % 2 == 0) {
                    strokes.bird(perch.clone().add(0, time * 0.12, 0), direction, 0.4 + time * 0.1, 0.5 + time * 0.09, cast.color());
                    Fx.particle(perch, Particle.FLAME, 14, 1.2, 0.05);
                }
                return true;
            }
            if (time == SPREAD) {
                Fx.sound(at, Sound.ENTITY_ENDER_DRAGON_FLAP, 1.2, 0.8);
                Fx.sound(at, Sound.ENTITY_GHAST_SHOOT, 1, 0.6);
                strokes.hoop(at, direction, 2.6, cast.color());
            }
            if (time == SPREAD + 26 || !at.getBlock().isPassable()) {
                Location floor = Visuals.floor(at.clone().subtract(direction), 4);
                climax(cast, floor == null ? at : floor, 6.5, 5);
                strokes.burst(at, Particle.FLAME, 90, 0.4);
                for (LivingEntity target : hitAround(cast.times(0.5), at, 6)) {
                    ignite(target);
                    Fx.push(target, at, 0.6, 0.5);
                }
                return false;
            }
            strokes.bird(at, direction, Math.sin(time * 0.75) * 1.3, 1.25, cast.color());
            Fx.particle(at, Particle.FLAME, 16, 1.3, 0.04);
            Fx.particle(at.clone().subtract(direction.clone().multiply(2)), Particle.LAVA, 3, 0.8, 0);
            if (time % 5 == 0) {
                strokes.hoop(at.clone().subtract(direction), direction, 3, cast.color());
                Fx.sound(at, Sound.ENTITY_ENDER_DRAGON_FLAP, 0.8, 1.2);
            }
            for (LivingEntity target : Targets.around(player, at, 3)) {
                if (done.add(target)) {
                    hit(cast, target);
                    ignite(target);
                    Fx.push(target, at, 0.3, 0.4);
                }
            }
            at.add(direction);
            return true;
        });
    }

    void prepareRebirth(Cast cast) {
        Player player = cast.player();
        passives.give(player, Passives.Buff.REBIRTH, REBIRTH_TICKS);
        rebirths.put(player.getUniqueId(), cast);
        Fx.sound(player.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1, 1.4);
        Vector forward = Fx.forward(player);
        strokes.helix(player::getLocation, 1.6, 4, 4, 10, cast.color());
        visuals.light(player.getLocation(), 26, 2.6, 8, cast.color());
        strokes.wave(player.getLocation(), 5, 6, cast.color());
        strokes.circle(player::getLocation, 1.8, REBIRTH_TICKS, cast.color());
        Fx.sound(player.getLocation(), Sound.ENTITY_PHANTOM_DEATH, 0.8, 1.6);
        int[] tick = {0};
        Fx.repeat(plugin, REBIRTH_TICKS, () -> {
            if (cast.isOver() || !passives.has(player, Passives.Buff.REBIRTH)) {
                return false;
            }
            int time = tick[0]++;
            if (time < 24 && time % 3 == 0) { // 등 뒤에 돋았다 사라지는 불새의 날개
                strokes.bird(player.getLocation().add(0, 1.6, 0).subtract(forward.clone().multiply(1.2)), forward,
                        Math.sin(time * 0.4), 0.95, cast.color());
            }
            Location center = player.getLocation().add(0, 0.2 + time % 40 * 0.05, 0);
            for (int i = 0; i < 3; i++) {
                double turn = time * 0.35 + Math.TAU * i / 3;
                Fx.glow(center.clone().add(Math.cos(turn) * 0.9, 0, Math.sin(turn) * 0.9), cast.color().core(), cast.color().main(), 1.2, 1, 0.02);
            }
            if (time % 3 == 0) {
                Fx.particle(player.getLocation().add(0, 0.2, 0), Particle.FLAME, 1, 0.4, 0.02);
            }
            return true;
        });
    }

    /** 죽을 피해를 받았을 때 대신 되살아난다. */
    void rebirth(Player player) {
        passives.end(player, Passives.Buff.REBIRTH);
        player.setHealth(StatEffects.maxHealth(player) / 2);
        player.setFireTicks(0);
        player.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 40, 3, false, true));
        Location center = player.getLocation().add(0, 1, 0);
        Location ground = player.getLocation();
        Vector forward = Fx.forward(player);
        int[] tick = {0};
        Fx.repeat(plugin, 26, () -> { // 쓰러진 자리에서 불새가 솟아오른다
            int time = tick[0]++;
            if (time % 2 == 0) {
                strokes.bird(ground.clone().add(0, 2 + time * 0.22, 0), forward, Math.sin(time * 0.6) * 1.4, 1.4, Palette.PHOENIX);
            }
            strokes.vortex(ground, 1.2, 3.5, 5, time * 0.5, 2, Palette.PHOENIX);
            return true;
        });
        Fx.flash(center, Palette.PHOENIX.core());
        strokes.burst(center, Particle.FLAME, 120, 0.5);
        Fx.particle(center, Particle.TOTEM_OF_UNDYING, 60, 0.6, 0.5);
        Fx.sound(center, Sound.ITEM_TOTEM_USE, 1, 1);
        Cast cast = rebirths.remove(player.getUniqueId());
        if (cast != null) {
            climax(cast, ground, 8, 6);
            for (LivingEntity target : hitAround(cast, center, 7)) {
                ignite(target);
                Fx.push(target, center, 1, 0.5);
            }
        }
    }

    // 현무

    void frostThrust(Cast cast) {
        Fx.sound(cast.player().getLocation(), Sound.BLOCK_GLASS_BREAK, 0.5, 1.5);
        Location eye = cast.player().getEyeLocation();
        Vector direction = eye.getDirection();
        Location from = eye.clone().subtract(0, 0.45, 0).add(direction.clone().multiply(0.8));
        strokes.drill(from, direction, 6, 0.6, 2, 3, cast.color());
        strokes.hoop(from.clone().add(direction.clone().multiply(2.5)), direction, 1.1, cast.color());
        hitLine(cast, 6, 0.6, point -> {
            Fx.particle(point, Particle.SNOWFLAKE, 1, 0.05, 0.02);
            Targets.around(cast.player(), point, 0.6).forEach(target -> chill(target, 50, 2));
        });
        Location tip = from.clone().add(direction.clone().multiply(5.5));
        Frame frame = Frame.of(direction);
        for (int arm = 0; arm < 6; arm++) { // 창끝에 피어나는 눈꽃
            double angle = Math.TAU * arm / 6;
            strokes.line(frame.at(tip, Math.cos(angle) * 1.1, Math.sin(angle) * 1.1, 0), tip, Palette.FROST, 0.9);
        }
        strokes.burst(tip, Particle.SNOWFLAKE, 12, 0.15);
    }

    private static void chill(LivingEntity target, int ticks, int amplifier) {
        target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, ticks, amplifier));
        target.setFreezeTicks(Math.max(target.getFreezeTicks(), target.getMaxFreezeTicks()));
    }

    void shell(Cast cast) {
        Player player = cast.player();
        player.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, 160, 2, false, true));
        Location center = player.getLocation().add(0, 1, 0);
        strokes.shell(player.getLocation(), 2.6, 1, 9, cast.color());
        strokes.circle(player::getLocation, 2.6, 26, cast.color());
        strokes.wave(player.getLocation(), 4, 5, cast.color());
        int[] tick = {0};
        Fx.repeat(plugin, 160, () -> { // 보호막이 있는 동안 도는 등껍질 조각
            if (cast.isOver() || tick[0] > 2 && player.getAbsorptionAmount() <= 0) {
                return false;
            }
            if (tick[0]++ % 2 == 0) {
                for (int i = 0; i < 3; i++) {
                    double turn = tick[0] * 0.12 + Math.TAU * i / 3;
                    Vector out = new Vector(Math.cos(turn), 0, Math.sin(turn));
                    plate(player.getLocation().add(0, 1, 0).add(out.clone().multiply(1.3)), out, cast.color());
                }
            }
            return true;
        });
        Fx.sound(center, Sound.ITEM_SHIELD_BLOCK, 1, 0.5);
        Fx.sound(center, Sound.ENTITY_TURTLE_EGG_CRACK, 1, 0.6);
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

    void tidalWave(Cast cast) {
        Player player = cast.player();
        Vector direction = Fx.forward(player);
        Vector side = Fx.side(direction);
        Location at = player.getLocation().add(direction);
        Fx.sound(at, Sound.ENTITY_PLAYER_SPLASH_HIGH_SPEED, 1.2, 0.6);
        Fx.sound(at, Sound.ENTITY_ELDER_GUARDIAN_CURSE, 0.4, 1.4);
        Set<LivingEntity> done = new HashSet<>();
        strokes.wave(player.getLocation(), 4, 5, cast.color());
        int[] tick = {0};
        Fx.repeat(plugin, 21, () -> {
            if (!player.isOnline()) {
                return false;
            }
            int time = tick[0]++;
            if (time == 20) {
                crash(cast, at);
                return false;
            }
            swell(at, Frame.of(direction), time, cast.color());
            if (time % 4 == 0) {
                Fx.sound(at, Sound.ENTITY_GENERIC_SPLASH, 1.2, 0.6);
            }
            for (double across = -3.2; across <= 3.2; across += 1.6) {
                Location point = at.clone().add(side.clone().multiply(across)).add(0, 1, 0);
                for (LivingEntity target : Targets.around(player, point, 1.4)) {
                    if (done.add(target)) {
                        hit(cast, target);
                        chill(target, 60, 1);
                    }
                    target.setVelocity(direction.clone().multiply(0.9).setY(0.25));
                }
            }
            at.add(direction.clone().multiply(0.9));
            return true;
        });
    }

    /** 앞으로 말리며 밀려오는 물의 벽 */
    private static void swell(Location at, Frame frame, int time, Palette color) {
        double tall = Math.min(1, (time + 3) / 7.0);
        for (double across = -4.5; across <= 4.5; across += 0.45) {
            double bend = -across * across * 0.05;
            double height = (3.4 + Math.sin(across * 1.3 + time * 0.5) * 0.5) * tall;
            for (int part = 0; part < 9; part++) {
                double curl = part / 8.0;
                boolean crest = curl > 0.8;
                Fx.glow(frame.at(at, across + Fx.random(-0.15, 0.15), Math.sin(curl * 1.75) * height, bend + curl * curl * curl * 1.9),
                        crest ? color.core() : color.main(), crest ? color.main() : color.deep(), 2.6, 1, 0);
            }
            if (Math.random() < 0.35) { // 물마루의 흰 거품
                Location crest = frame.at(at, across, height, bend + 1.6);
                Fx.drift(crest, Particle.CLOUD, frame.direction(0, 0.05, 0.25));
                Fx.particle(crest, Particle.SPLASH, 5, 0.4, 0);
            }
        }
        Fx.particle(at.clone().add(0, 0.3, 0), Particle.BUBBLE_POP, 12, 2.5, 0.05);
    }

    /** 물결이 한곳에서 부서진다. */
    private void crash(Cast cast, Location at) {
        Location floor = Visuals.floor(at.clone().add(0, 1, 0), 5);
        climax(cast, floor == null ? at : floor, 6.5, 5);
        Fx.particle(at.clone().add(0, 1.5, 0), Particle.SPLASH, 200, 3, 0.5);
        Fx.sound(at, Sound.ENTITY_PLAYER_SPLASH_HIGH_SPEED, 1.4, 0.8);
        for (LivingEntity target : hitAround(cast.times(0.5), at.clone().add(0, 0.8, 0), 6)) {
            chill(target, 60, 1);
            Fx.push(target, at, 0.6, 0.7);
        }
    }

    void sanctuary(Cast cast) {
        Player player = cast.player();
        Location center = player.getLocation();
        Location middle = center.clone().add(0, 1, 0);
        Fx.sound(center, Sound.BLOCK_CONDUIT_ACTIVATE, 1.2, 0.8);
        Fx.sound(center, Sound.ENTITY_ELDER_GUARDIAN_CURSE, 0.5, 0.8);
        strokes.circle(center::clone, SANCTUARY_RADIUS, SANCTUARY_TICKS, cast.color());
        strokes.shell(center, SANCTUARY_RADIUS, 2, 24, cast.color()); // 진을 펼칠 때 현무의 등껍질이 하늘을 덮는다
        Fx.ring(center, SANCTUARY_RADIUS * 0.95, 6, point -> { // 여섯 모서리에 창이 꽂힌다
            visuals.plunge(cast.weapon(), point, 3.4, 10, 5, SANCTUARY_TICKS - 8);
            visuals.later(7, () -> {
                Fx.particle(point.clone().add(0, 0.5, 0), Particle.EXPLOSION, 2, 0.3, 0);
                visuals.light(point, 22, 1.3, 6, cast.color());
            });
        });
        Location front = center.clone().add(Fx.forward(player).multiply(SANCTUARY_RADIUS));
        visuals.later(7, () -> {
            visuals.lightning(front, true);
            visuals.debris(center, 12, 4, 1);
            Fx.sound(center, Sound.BLOCK_ANVIL_LAND, 0.7, 0.5);
        });
        int[] tick = {0};
        Fx.repeat(plugin, SANCTUARY_TICKS + 1, () -> {
            if (!player.isOnline()) {
                return false;
            }
            int time = tick[0]++;
            if (time == SANCTUARY_TICKS) { // 진이 거두어지며 갇혀 있던 물이 터진다
                climax(cast, center, SANCTUARY_RADIUS, 6);
                for (LivingEntity target : hitAround(cast.times(4), middle, SANCTUARY_RADIUS)) {
                    Fx.push(target, center, 0.8, 0.6);
                }
                return false;
            }
            shimmer(center, time, cast.color());
            if (time % 20 == 0) {
                strokes.wave(center, SANCTUARY_RADIUS, 9, cast.color());
                for (LivingEntity target : hitAround(cast, middle, SANCTUARY_RADIUS)) {
                    chill(target, 30, 2);
                }
                heal(center);
            }
            return true;
        });
    }

    /** 진의 가장자리를 헤엄치는 물줄기와 안에서 피어오르는 물빛 */
    private static void shimmer(Location center, int time, Palette color) {
        for (int i = 0; i < 4; i++) {
            double turn = time * 0.09 + Math.TAU * i / 4;
            Fx.glow(center.clone().add(Math.cos(turn) * SANCTUARY_RADIUS, 0.8 + Math.sin(turn * 3 + time * 0.1) * 0.6,
                    Math.sin(turn) * SANCTUARY_RADIUS), color.core(), color.main(), 1.8, 2, 0.08);
        }
        if (time % 4 == 0) {
            double turn = Fx.random(0, Math.TAU);
            double away = Math.sqrt(Math.random()) * SANCTUARY_RADIUS;
            Location point = center.clone().add(Math.cos(turn) * away, 0.3, Math.sin(turn) * away);
            Fx.glow(point, color.core(), color.main(), 1.6, 3, 0.3);
            Fx.drift(point, Particle.END_ROD, new Vector(0, 0.12, 0));
        }
    }

    /** 진 안의 플레이어를 모두 회복시킨다. */
    private static void heal(Location center) {
        List<Player> players = List.copyOf(center.getNearbyPlayers(SANCTUARY_RADIUS));
        for (Player player : players) {
            if (!player.isDead()) {
                double max = StatEffects.maxHealth(player);
                player.setHealth(Math.min(max, player.getHealth() + max * 0.05));
                Fx.particle(player.getLocation().add(0, 1.2, 0), Particle.HEART, 2, 0.4, 0);
            }
        }
    }
}

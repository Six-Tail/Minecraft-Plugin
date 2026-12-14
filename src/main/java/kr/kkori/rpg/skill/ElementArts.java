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

    private static final int FLAME_COLOR = 0xFF6A1E;
    private static final int GOLD_COLOR = 0xFFD76A;
    private static final int WATER_COLOR = 0x2E7BE0;
    private static final int ICE_COLOR = 0xBFEBFF;
    private static final int BURN_TICKS = 80;
    private static final int REBIRTH_TICKS = 240;
    private static final int SANCTUARY_TICKS = 200;
    private static final double SANCTUARY_RADIUS = 7;

    private final Passives passives;
    /** 환생을 준비한 플레이어와 되살아날 때의 폭발 */
    private final Map<UUID, Cast> rebirths = new HashMap<>();

    ElementArts(Plugin plugin, CombatListener combat, Passives passives) {
        super(plugin, combat);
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
            fly(cast, direction, 1.5, 12, 0.4, point -> {
                Fx.dust(point, FLAME_COLOR, 2, 0.05);
                Fx.particle(point, Particle.SMALL_FLAME, 1, 0.03, 0.01);
            }, (end, target) -> {
                Fx.particle(end, Particle.FLAME, 8, 0.15, 0.05);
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
        charge(cast, 1.9, 0.2, 11, 2, point -> {
            Fx.particle(point, Particle.FLAME, 18, 0.4, 0.03);
            Fx.particle(point.clone().subtract(0, 0.9, 0), Particle.LAVA, 2, 0.3, 0);
            Targets.around(player, point, 2).forEach(ElementArts::ignite);
        });
    }

    void phoenix(Cast cast) {
        Player player = cast.player();
        Location at = player.getEyeLocation();
        Vector direction = at.getDirection();
        Vector side = new Vector(-direction.getZ(), 0, direction.getX()).normalize();
        at.add(direction.clone().multiply(2));
        Fx.sound(at, Sound.ENTITY_PHANTOM_DEATH, 1.2, 1.4);
        Fx.sound(at, Sound.ENTITY_BLAZE_SHOOT, 1, 0.5);
        Set<LivingEntity> done = new HashSet<>();
        int[] tick = {0};
        Fx.repeat(plugin, 26, () -> {
            if (!player.isOnline() || !at.getBlock().isPassable()) {
                Fx.particle(at, Particle.EXPLOSION, 6, 1.2, 0);
                Fx.particle(at, Particle.FLAME, 60, 1, 0.15);
                Fx.sound(at, Sound.ENTITY_GENERIC_EXPLODE, 1, 1.1);
                return false;
            }
            double flap = Math.sin(tick[0]++ * 0.8) * 1.2;
            for (double wing = -3; wing <= 3; wing += 0.3) { // 펄럭이는 날개
                double bend = Math.abs(wing) / 3;
                Location point = at.clone().add(side.clone().multiply(wing)).subtract(direction.clone().multiply(bend * bend * 1.5))
                        .add(0, bend * flap, 0);
                Fx.dust(point, bend > 0.6 ? GOLD_COLOR : FLAME_COLOR, 2, 0.1);
                Fx.particle(point, Particle.FLAME, 1, 0.05, 0.01);
            }
            for (double tail = 0.5; tail < 3; tail += 0.5) {
                Fx.dust(at.clone().subtract(direction.clone().multiply(tail)), GOLD_COLOR, 2, 0.12);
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
        int[] tick = {0};
        Fx.repeat(plugin, REBIRTH_TICKS, () -> {
            if (cast.isOver() || !passives.has(player, Passives.Buff.REBIRTH)) {
                return false;
            }
            double angle = tick[0]++ * 0.35;
            Location center = player.getLocation().add(0, 0.2 + tick[0] % 40 * 0.05, 0);
            Fx.dust(center.clone().add(Math.cos(angle) * 0.8, 0, Math.sin(angle) * 0.8), GOLD_COLOR, 1, 0.02);
            Fx.dust(center.clone().add(-Math.cos(angle) * 0.8, 0, -Math.sin(angle) * 0.8), FLAME_COLOR, 1, 0.02);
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
        Fx.particle(center, Particle.EXPLOSION_EMITTER, 1, 0, 0);
        Fx.particle(center, Particle.FLAME, 150, 1.5, 0.25);
        Fx.particle(center, Particle.TOTEM_OF_UNDYING, 60, 0.6, 0.5);
        Fx.sound(center, Sound.ITEM_TOTEM_USE, 1, 1);
        Cast cast = rebirths.remove(player.getUniqueId());
        if (cast != null) {
            for (LivingEntity target : hitAround(cast, center, 7)) {
                ignite(target);
                Fx.push(target, center, 1, 0.5);
            }
        }
    }

    // 현무

    void frostThrust(Cast cast) {
        Fx.sound(cast.player().getLocation(), Sound.BLOCK_GLASS_BREAK, 0.5, 1.5);
        Location front = cast.player().getEyeLocation();
        hitLine(cast, 6, 0.6, point -> {
            Fx.dust(point, ICE_COLOR, 2, 0.06);
            Fx.particle(point, Particle.SNOWFLAKE, 1, 0.05, 0.01);
            Targets.around(cast.player(), point, 0.6).forEach(target -> chill(target, 50, 2));
        });
        Fx.particle(front.add(front.getDirection().multiply(2)), Particle.ITEM_SNOWBALL, 8, 0.3, 0);
    }

    private static void chill(LivingEntity target, int ticks, int amplifier) {
        target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, ticks, amplifier));
        target.setFreezeTicks(Math.max(target.getFreezeTicks(), target.getMaxFreezeTicks()));
    }

    void shell(Cast cast) {
        Player player = cast.player();
        player.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, 160, 2, false, true));
        Location center = player.getLocation().add(0, 1, 0);
        for (double height : new double[] {-0.6, 0.1, 0.8}) { // 육각형이 겹친 등껍질
            for (int corner = 0; corner < 6; corner++) {
                double from = Math.TAU * corner / 6;
                double to = Math.TAU * (corner + 1) / 6;
                for (double t = 0; t < 1; t += 0.2) {
                    Fx.dust(center.clone().add(1.2 * (Math.cos(from) * (1 - t) + Math.cos(to) * t), height,
                            1.2 * (Math.sin(from) * (1 - t) + Math.sin(to) * t)), WATER_COLOR, 1, 0.01);
                }
            }
        }
        Fx.sound(center, Sound.ITEM_SHIELD_BLOCK, 1, 0.5);
        Fx.sound(center, Sound.ENTITY_TURTLE_EGG_CRACK, 1, 0.6);
        for (LivingEntity target : Targets.around(player, center, 3)) {
            Fx.push(target, center, 0.7, 0.25);
        }
    }

    void tidalWave(Cast cast) {
        Player player = cast.player();
        Vector direction = Fx.forward(player);
        Vector side = new Vector(-direction.getZ(), 0, direction.getX());
        Location at = player.getLocation().add(direction);
        Fx.sound(at, Sound.ENTITY_PLAYER_SPLASH_HIGH_SPEED, 1.2, 0.6);
        Fx.sound(at, Sound.ENTITY_ELDER_GUARDIAN_CURSE, 0.4, 1.4);
        Set<LivingEntity> done = new HashSet<>();
        Fx.repeat(plugin, 18, () -> {
            if (!player.isOnline()) {
                return false;
            }
            for (double across = -4; across <= 4; across += 0.5) { // 앞으로 말리는 물결
                for (double height = 0; height <= 2.8; height += 0.4) {
                    Location point = at.clone().add(side.clone().multiply(across)).add(direction.clone().multiply(height * height * 0.15))
                            .add(0, height, 0);
                    Fx.dust(point, height > 2.2 ? ICE_COLOR : WATER_COLOR, 1, 0.08);
                }
                Fx.particle(at.clone().add(side.clone().multiply(across)).add(0, 2.6, 0), Particle.SPLASH, 3, 0.2, 0);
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

    void sanctuary(Cast cast) {
        Player player = cast.player();
        Location center = player.getLocation();
        Fx.sound(center, Sound.BLOCK_CONDUIT_ACTIVATE, 1.2, 0.8);
        int[] tick = {0};
        Fx.repeat(plugin, SANCTUARY_TICKS, () -> {
            if (!player.isOnline()) {
                return false;
            }
            if (tick[0] % 5 == 0) {
                Fx.ring(center.clone().add(0, 0.15, 0), SANCTUARY_RADIUS, 60, point -> Fx.dust(point, WATER_COLOR, 1, 0.02));
                for (int corner = 0; corner < 6; corner++) { // 안쪽의 육각 무늬
                    Vector from = corner(corner);
                    Vector to = corner(corner + 1);
                    for (double t = 0; t < 1; t += 0.1) {
                        Fx.dust(center.clone().add(from.clone().multiply(1 - t)).add(to.clone().multiply(t)).add(0, 0.15, 0),
                                ICE_COLOR, 1, 0.01);
                    }
                }
            }
            if (tick[0]++ % 20 == 0) {
                for (LivingEntity target : hitAround(cast, center.clone().add(0, 1, 0), SANCTUARY_RADIUS)) {
                    chill(target, 30, 2);
                }
                heal(center);
            }
            return true;
        });
    }

    private static Vector corner(int index) {
        double angle = Math.TAU * index / 6;
        return new Vector(Math.cos(angle) * SANCTUARY_RADIUS * 0.6, 0, Math.sin(angle) * SANCTUARY_RADIUS * 0.6);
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

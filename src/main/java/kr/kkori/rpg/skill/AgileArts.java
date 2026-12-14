package kr.kkori.rpg.skill;

import kr.kkori.rpg.combat.CombatListener;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.List;

/** 단검과 창의 스킬 */
final class AgileArts extends Arts {

    private static final int SHADOW_COLOR = 0x9A5CFF;
    private static final int DRAGON_COLOR = 0x49D2FF;
    private static final int VEIL_TICKS = 120;

    private final Passives passives;

    AgileArts(Plugin plugin, CombatListener combat, Passives passives) {
        super(plugin, combat);
        this.passives = passives;
    }

    void twinStab(Cast cast) {
        LivingEntity target = Targets.aimed(cast.player(), 4);
        if (target == null) {
            return;
        }
        for (int i = 0; i < 2; i++) {
            later(2 + i * 3, cast, () -> {
                hit(cast, target);
                Fx.particle(Fx.middle(target), Particle.CRIT, 8, 0.2, 0.3);
                Fx.sound(target.getLocation(), Sound.ENTITY_PLAYER_ATTACK_WEAK, 0.8, 1.7);
            });
        }
    }

    private void later(int ticks, Cast cast, Runnable action) {
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (!cast.isOver()) {
                action.run();
            }
        }, ticks);
    }

    /** @return 쓰지 못했으면 그 이유, 썼으면 null */
    String shadowStep(Cast cast) {
        LivingEntity target = Targets.aimed(cast.player(), 14);
        if (target == null) {
            return "바라보는 곳에 대상이 없습니다";
        }
        if (!stepBehind(cast.player(), target)) {
            return "대상 주변에 설 자리가 없습니다";
        }
        hit(cast, target);
        return null;
    }

    private static boolean stepBehind(Player player, LivingEntity target) {
        Location destination = behind(target, player);
        if (destination == null) {
            return false;
        }
        Location start = player.getLocation().add(0, 1, 0);
        player.teleport(destination);
        player.setFallDistance(0);
        for (Location point : new Location[] {start, destination.clone().add(0, 1, 0)}) {
            Fx.particle(point, Particle.LARGE_SMOKE, 15, 0.35, 0.02);
            Fx.dust(point, SHADOW_COLOR, 12, 0.35);
            Fx.sound(point, Sound.ENTITY_ENDERMAN_TELEPORT, 0.4, 1.7);
        }
        Fx.particle(Fx.middle(target), Particle.CRIT, 20, 0.3, 0.3);
        Fx.sound(destination, Sound.ENTITY_PLAYER_ATTACK_CRIT, 1, 1.3);
        return true;
    }

    /** 대상의 등 뒤부터 빙 돌아가며 서 있을 수 있는 곳을 찾는다. 없으면 null */
    private static Location behind(LivingEntity target, Player player) {
        double distance = target.getWidth() / 2 + 1;
        for (int turn : new int[] {180, 135, 225, 90, 270, 45, 315, 0}) {
            Vector offset = new Vector(0, 0, distance)
                    .rotateAroundY(-Math.toRadians(target.getLocation().getYaw() + turn));
            for (int up : new int[] {0, 1, -1}) {
                Location place = target.getLocation().add(offset).add(0, up, 0);
                if (canStand(place)) {
                    Vector eye = place.toVector().add(new Vector(0, player.getEyeHeight(), 0));
                    return place.setDirection(Fx.middle(target).toVector().subtract(eye));
                }
            }
        }
        return null;
    }

    private static boolean canStand(Location place) {
        Block feet = place.getBlock();
        return feet.isPassable() && !feet.isLiquid() && feet.getRelative(0, 1, 0).isPassable()
                && !feet.getRelative(0, -1, 0).isPassable();
    }

    /** @return 쓰지 못했으면 그 이유, 썼으면 null */
    String shadowDance(Cast cast) {
        Player player = cast.player();
        Location start = player.getLocation();
        if (Targets.around(player, start, 9).isEmpty()) {
            return "주변에 대상이 없습니다";
        }
        int[] count = {0};
        Fx.repeat(plugin, 8 * 3, () -> {
            if (cast.isOver()) {
                return false;
            }
            if (count[0]++ % 3 != 0) {
                return true;
            }
            List<LivingEntity> targets = danceTargets(player, start);
            if (targets.isEmpty()) {
                return false;
            }
            LivingEntity target = targets.get(count[0] / 3 % targets.size());
            stepBehind(player, target);
            hit(cast, target);
            return true;
        });
        return null;
    }

    /** 몬스터가 있으면 몬스터만 쫓아다니고, 없으면 가까운 모두를 노린다. */
    private static List<LivingEntity> danceTargets(Player player, Location center) {
        List<LivingEntity> all = Targets.around(player, center, 9);
        List<LivingEntity> hostile = all.stream().filter(target -> Targets.isHostile(player, target)).toList();
        return hostile.isEmpty() ? all : hostile;
    }

    void smokeVeil(Cast cast) {
        Player player = cast.player();
        passives.give(player, Passives.Buff.VEIL, VEIL_TICKS);
        player.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, VEIL_TICKS, 0, false, false));
        player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, VEIL_TICKS, 1, false, false));
        for (Entity entity : player.getNearbyEntities(24, 12, 24)) {
            if (entity instanceof Mob mob && player.equals(mob.getTarget())) {
                mob.setTarget(null);
            }
        }
        Location center = player.getLocation().add(0, 1, 0);
        Fx.particle(center, Particle.CAMPFIRE_COSY_SMOKE, 40, 1, 0.02);
        Fx.dust(center, SHADOW_COLOR, 40, 0.9);
        Fx.sound(center, Sound.ENTITY_FIREWORK_ROCKET_LARGE_BLAST, 0.6, 0.6);
        Fx.sound(center, Sound.BLOCK_FIRE_EXTINGUISH, 0.6, 0.8);
    }

    void flurry(Cast cast) {
        for (int i = 0; i < 2; i++) {
            later(3 + i * 4, cast, () -> {
                hitLine(cast, 4.5, 0.5, point -> Fx.particle(point, Particle.CRIT, 1, 0.03, 0.02));
                Fx.sound(cast.player().getLocation(), Sound.ENTITY_PLAYER_ATTACK_WEAK, 0.8, 1.4);
            });
        }
    }

    void pierce(Cast cast) {
        Fx.sound(cast.player().getLocation(), Sound.ITEM_TRIDENT_THROW, 1, 0.9);
        hitLine(cast, 7, 0.7, point -> {
            Fx.particle(point, Particle.CRIT, 2, 0.04, 0.02);
            Fx.dust(point, DRAGON_COLOR, 2, 0.05);
        });
    }

    void dragonCharge(Cast cast) {
        Location start = cast.player().getLocation();
        Fx.sound(start, Sound.ENTITY_ENDER_DRAGON_GROWL, 0.6, 1.5);
        Fx.sound(start, Sound.ITEM_TRIDENT_RIPTIDE_3, 0.8, 0.8);
        charge(cast, 2.5, 0.3, 14, 2.6, point -> {
            Fx.dust(point, DRAGON_COLOR, 25, 0.7);
            Fx.particle(point, Particle.END_ROD, 4, 0.5, 0.03);
        });
    }

    void spearRain(Cast cast) {
        Location center = aimedGround(cast.player(), 24);
        Fx.sound(center, Sound.ITEM_TRIDENT_THUNDER, 0.5, 1.5);
        rain(cast, center, 4.5, 6, 6, point -> {
            for (double height = 0; height < 5; height += 0.5) {
                Fx.dust(point.clone().add(0, height, 0), DRAGON_COLOR, 1, 0.02);
            }
            Fx.particle(point.clone().add(0, 0.2, 0), Particle.CRIT, 6, 0.2, 0.2);
            Fx.sound(point, Sound.ITEM_TRIDENT_HIT_GROUND, 0.6, 1.1);
        });
    }
}

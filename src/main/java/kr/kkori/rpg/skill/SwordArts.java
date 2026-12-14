package kr.kkori.rpg.skill;

import kr.kkori.rpg.combat.CombatListener;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.HashSet;
import java.util.Set;

/** 검과 대검의 스킬 */
final class SwordArts extends Arts {

    private static final int SLASH_COLOR = 0xFF5A4A;

    SwordArts(Plugin plugin, CombatListener combat) {
        super(plugin, combat);
    }

    void bladeWave(Cast cast) {
        Player player = cast.player();
        Vector direction = player.getEyeLocation().getDirection();
        Vector side = new Vector(-direction.getZ(), 0, direction.getX());
        Location at = player.getEyeLocation().subtract(0, 0.5, 0).add(direction);
        Fx.sound(at, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 0.8, 1.5);
        Set<LivingEntity> done = new HashSet<>();
        Fx.repeat(plugin, 8, () -> {
            if (cast.isOver() || !at.getBlock().isPassable()) {
                return false;
            }
            for (double offset = -1.2; offset <= 1.2; offset += 0.3) { // 앞으로 볼록한 초승달
                Fx.dust(at.clone().add(side.clone().multiply(offset)).subtract(direction.clone().multiply(offset * offset * 0.5)),
                        SLASH_COLOR, 1, 0.03);
            }
            for (LivingEntity target : Targets.around(player, at, 1.3)) {
                if (done.add(target)) {
                    hit(cast, target);
                }
            }
            at.add(direction);
            return true;
        });
    }

    void whirlwind(Cast cast) {
        Location center = cast.player().getLocation().add(0, 1, 0);
        spin(center, 2.4);
        for (LivingEntity target : hitAround(cast, center, 3.5)) {
            Fx.push(target, center, 0.5, 0.25);
        }
    }

    private static void spin(Location center, double radius) {
        Fx.ring(center, radius, 10, point -> Fx.particle(point, Particle.SWEEP_ATTACK, 1, 0, 0));
        Fx.sound(center, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1, 0.8);
    }

    void dashSlash(Cast cast) {
        Fx.sound(cast.player().getLocation(), Sound.ITEM_TRIDENT_RIPTIDE_3, 0.8, 1.3);
        charge(cast, 2.3, 0.25, 12, 2.4, point -> {
            Fx.particle(point, Particle.SWEEP_ATTACK, 2, 0.5, 0);
            Fx.dust(point, SLASH_COLOR, 12, 0.5);
        });
    }

    void bladeStorm(Cast cast) {
        int[] tick = {0};
        Fx.repeat(plugin, 60, () -> {
            if (cast.isOver()) {
                return false;
            }
            Location center = cast.player().getLocation().add(0, 1, 0);
            Fx.ring(center.clone().add(0, Math.sin(tick[0] * 0.5) * 0.6, 0), 3.6, 14, point -> Fx.dust(point, SLASH_COLOR, 1, 0.1));
            if (tick[0]++ % 6 == 0) {
                spin(center, 3);
                hitAround(cast, center, 4.5);
            }
            return true;
        });
    }

    void heavyBlow(Cast cast) {
        LivingEntity target = Targets.aimed(cast.player(), 4.5);
        if (target != null) {
            hit(cast, target);
            target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 30, 4));
            Fx.particle(Fx.middle(target), Particle.CRIT, 25, 0.3, 0.4);
            Fx.sound(target.getLocation(), Sound.ITEM_MACE_SMASH_AIR, 0.9, 0.8);
        }
    }

    void smash(Cast cast) {
        Player player = cast.player();
        Location center = player.getLocation().add(Fx.forward(player).multiply(2.5));
        Fx.ring(center.clone().add(0, 0.2, 0), 2.4, 24, debris(center));
        Fx.particle(center.clone().add(0, 0.5, 0), Particle.EXPLOSION, 3, 0.8, 0);
        Fx.sound(center, Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 1, 0.9);
        for (LivingEntity target : hitAround(cast, center, 3.2)) {
            Fx.push(target, player.getLocation(), 0.3, 0.65);
        }
    }

    /** 발밑 블록의 조각이 튀는 효과 */
    private static Fx.PointAction debris(Location ground) {
        Material type = ground.clone().subtract(0, 0.5, 0).getBlock().getType();
        BlockData block = (type.isSolid() ? type : Material.STONE).createBlockData();
        return point -> point.getWorld().spawnParticle(Particle.BLOCK, point, 8, 0.3, 0.3, 0.3, 0, block);
    }

    void earthSplitter(Cast cast) {
        Player player = cast.player();
        Vector direction = Fx.forward(player);
        Location at = player.getLocation().add(direction);
        Set<LivingEntity> done = new HashSet<>();
        Fx.sound(at, Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 1.2, 0.6);
        Fx.repeat(plugin, 14, () -> {
            if (!player.isOnline()) {
                return false;
            }
            debris(at).at(at.clone().add(0, 0.5, 0));
            Fx.particle(at.clone().add(0, 0.4, 0), Particle.LAVA, 5, 0.4, 0);
            Fx.particle(at.clone().add(0, 0.8, 0), Particle.EXPLOSION, 1, 0.3, 0);
            Fx.sound(at, Sound.BLOCK_DEEPSLATE_BREAK, 1, 0.6);
            for (LivingEntity target : Targets.around(player, at.clone().add(0, 0.8, 0), 2.2)) {
                if (done.add(target)) {
                    hit(cast, target);
                    Fx.push(target, at, 0.1, 0.9);
                }
            }
            at.add(direction);
            return true;
        });
    }

    void endure(Cast cast) {
        Player player = cast.player();
        player.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 160, 2, false, true));
        Location center = player.getLocation().add(0, 1, 0);
        for (LivingEntity target : Targets.around(player, center, 10)) {
            if (target instanceof Mob mob && Targets.isHostile(player, mob)) {
                mob.setTarget(player);
                Fx.particle(Fx.middle(mob).add(0, mob.getHeight() / 2 + 0.3, 0), Particle.ANGRY_VILLAGER, 1, 0, 0);
            }
        }
        for (double height : new double[] {0.2, 1, 1.8}) {
            Fx.ring(player.getLocation().add(0, height, 0), 1.1, 20, point -> Fx.particle(point, Particle.WAX_ON, 2, 0.1, 0.5));
        }
        Fx.sound(center, Sound.ITEM_SHIELD_BLOCK, 1, 0.6);
        Fx.sound(center, Sound.BLOCK_BEACON_POWER_SELECT, 0.7, 1.2);
    }
}

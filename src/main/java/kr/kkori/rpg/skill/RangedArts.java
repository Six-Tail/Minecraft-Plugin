package kr.kkori.rpg.skill;

import kr.kkori.rpg.combat.CombatListener;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.HashSet;
import java.util.Set;

/** 활과 지팡이의 스킬 */
final class RangedArts extends Arts {

    private static final double ARROW_SPEED = 3;
    private static final int ARROW_COLOR = 0x7BE85A;
    private static final int BOLT_COLOR = 0x7FB8FF;

    private final NamespacedKey arrowKey;

    RangedArts(Plugin plugin, CombatListener combat) {
        super(plugin, combat);
        this.arrowKey = new NamespacedKey(plugin, "skill_arrow");
    }

    void leapBack(Cast cast) {
        Player player = cast.player();
        shoot(cast, 0, Skill.LEAP_BACK);
        player.setVelocity(Fx.forward(player).multiply(-1.2).setY(0.45));
        Fx.particle(player.getLocation(), Particle.CLOUD, 15, 0.3, 0.05);
        Fx.sound(player.getLocation(), Sound.ENTITY_BREEZE_JUMP, 0.7, 1.2);
        Fx.sound(player.getLocation(), Sound.ENTITY_ARROW_SHOOT, 0.8, 1.3);
    }

    /** 플레이어가 쏜 화살 양옆으로 네 발을 더 쏜다. */
    void volley(Cast cast) {
        for (int degrees : new int[] {-14, -7, 7, 14}) {
            shoot(cast, degrees, Skill.VOLLEY);
        }
        Fx.sound(cast.player().getLocation(), Sound.ENTITY_ARROW_SHOOT, 1, 1.3);
    }

    void blastArrow(Cast cast) {
        shoot(cast, 0, Skill.BLAST_ARROW).setGlowing(true);
        Fx.sound(cast.player().getLocation(), Sound.ENTITY_ARROW_SHOOT, 1, 0.6);
        Fx.sound(cast.player().getLocation(), Sound.ITEM_FIRECHARGE_USE, 0.7, 1.1);
    }

    private Arrow shoot(Cast cast, double degrees, Skill skill) {
        Vector velocity = cast.player().getEyeLocation().getDirection()
                .rotateAroundY(Math.toRadians(degrees)).multiply(ARROW_SPEED);
        return cast.player().launchProjectile(Arrow.class, velocity, arrow -> {
            arrow.setWeapon(cast.weapon());
            arrow.setDamage(cast.damage() / ARROW_SPEED); // 화살의 피해는 속도 × 이 값
            arrow.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
            arrow.getPersistentDataContainer().set(arrowKey, PersistentDataType.STRING, skill.name());
        });
    }

    /** @return 스킬로 쏜 화살이 아니면 null */
    Skill skillOf(AbstractArrow arrow) {
        String name = arrow.getPersistentDataContainer().get(arrowKey, PersistentDataType.STRING);
        return name == null ? null : Skill.valueOf(name);
    }

    void explode(AbstractArrow arrow, Player player) {
        ItemStack weapon = arrow.getWeapon();
        int power = weapon == null ? 0 : weapon.getEnchantmentLevel(Enchantment.POWER);
        Cast cast = new Cast(player, weapon, arrow.getDamage() * ARROW_SPEED * (1 + power * 0.1), true);
        Location center = arrow.getLocation();
        arrow.remove();
        Fx.particle(center, Particle.EXPLOSION_EMITTER, 1, 0, 0);
        Fx.particle(center, Particle.FLAME, 70, 1, 0.15);
        Fx.sound(center, Sound.ENTITY_GENERIC_EXPLODE, 1, 1);
        for (LivingEntity target : hitAround(cast, center, 5)) {
            Fx.push(target, center, 0.6, 0.45);
        }
    }

    void arrowRain(Cast cast) {
        Location center = aimedGround(cast.player(), 30);
        Fx.sound(cast.player().getLocation(), Sound.ENTITY_ARROW_SHOOT, 1, 0.6);
        rain(cast, center, 5, 8, 6, point -> {
            for (double height = 0; height < 6; height += 0.6) {
                Fx.dust(point.clone().add(height * 0.15, height, 0), ARROW_COLOR, 1, 0.02);
            }
            Fx.particle(point.clone().add(0, 0.2, 0), Particle.CRIT, 4, 0.2, 0.15);
            Fx.sound(point, Sound.ENTITY_ARROW_HIT, 0.5, 1.2);
        });
    }

    void magicBolt(Cast cast) {
        Fx.sound(cast.player().getLocation(), Sound.ENTITY_ILLUSIONER_CAST_SPELL, 0.5, 1.8);
        fly(cast, 1.6, 20, 0.35, point -> Fx.dust(point, BOLT_COLOR, 3, 0.05), (end, target) -> {
            Fx.particle(end, Particle.ENCHANTED_HIT, 10, 0.15, 0.2);
            if (target != null) {
                hit(cast, target);
            }
        });
    }

    void fireball(Cast cast) {
        Fx.sound(cast.player().getLocation(), Sound.ENTITY_BLAZE_SHOOT, 0.8, 0.9);
        fly(cast, 1.1, 28, 0.5, point -> {
            Fx.particle(point, Particle.FLAME, 8, 0.15, 0.02);
            Fx.particle(point, Particle.LAVA, 1, 0.05, 0);
        }, (end, target) -> burst(cast, end, target, 3));
    }

    /** 터지면서 범위 안의 적과 직접 맞은 대상을 불태운다. */
    private void burst(Cast cast, Location center, LivingEntity direct, double radius) {
        Fx.particle(center, Particle.EXPLOSION, (int) (radius * 2), radius / 4, 0);
        Fx.particle(center, Particle.FLAME, (int) (radius * 20), radius / 4, 0.1);
        Fx.sound(center, Sound.ENTITY_GENERIC_EXPLODE, 0.9, 1.1);
        Set<LivingEntity> targets = new HashSet<>(Targets.around(cast.player(), center, radius));
        if (direct != null) {
            targets.add(direct);
        }
        for (LivingEntity target : targets) {
            hit(cast, target);
            target.setFireTicks(Math.max(target.getFireTicks(), 80));
        }
    }

    void meteor(Cast cast) {
        Location ground = aimedGround(cast.player(), 28);
        Location at = ground.clone().add(5, 15, 0);
        Vector step = ground.toVector().subtract(at.toVector()).multiply(1 / 20.0);
        Fx.sound(ground, Sound.ENTITY_WITHER_SHOOT, 0.8, 0.5);
        int[] tick = {0};
        Fx.repeat(plugin, 21, () -> {
            if (!cast.player().isOnline()) {
                return false;
            }
            Fx.ring(ground.clone().add(0, 0.15, 0), 5, 24, point -> Fx.dust(point, 0xFF6A2A, 1, 0.02));
            if (tick[0]++ == 20) {
                Fx.particle(ground, Particle.EXPLOSION_EMITTER, 2, 1, 0);
                Fx.sound(ground, Sound.ENTITY_DRAGON_FIREBALL_EXPLODE, 1.2, 0.7);
                burst(cast, ground.clone().add(0, 0.5, 0), null, 5.5);
                return false;
            }
            Fx.particle(at, Particle.FLAME, 30, 0.6, 0.02);
            Fx.particle(at, Particle.LAVA, 6, 0.5, 0);
            Fx.particle(at, Particle.LARGE_SMOKE, 12, 0.6, 0.02);
            at.add(step);
            return true;
        });
    }

    void frost(Cast cast) {
        Location center = cast.player().getLocation().add(0, 0.6, 0);
        for (int radius = 1; radius <= 7; radius++) {
            Fx.ring(center, radius, radius * 8, point -> Fx.particle(point, Particle.SNOWFLAKE, 2, 0.1, 0.03));
        }
        Fx.sound(center, Sound.BLOCK_GLASS_BREAK, 1, 0.6);
        Fx.sound(center, Sound.ENTITY_PLAYER_HURT_FREEZE, 1, 0.8);
        for (LivingEntity target : hitAround(cast, center, 7)) {
            target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 80, 6));
            target.setFreezeTicks(Math.max(target.getFreezeTicks(), target.getMaxFreezeTicks() + 80));
        }
    }
}

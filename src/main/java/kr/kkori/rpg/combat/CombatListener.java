package kr.kkori.rpg.combat;

import kr.kkori.rpg.Chance;
import kr.kkori.rpg.RpgSettings;
import kr.kkori.rpg.gear.GearBonuses;
import kr.kkori.rpg.gear.GearStat;
import kr.kkori.rpg.profile.Field;
import kr.kkori.rpg.profile.Profile;
import kr.kkori.rpg.profile.ProfileService;
import kr.kkori.rpg.profile.Stat;
import kr.kkori.rpg.profile.Talent;
import kr.kkori.rpg.skill.Passives;
import kr.kkori.rpg.training.TrainingBots;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.inventory.ItemStack;

import java.util.EnumSet;
import java.util.Set;

/** 피해량 보너스, 치명타, 흡혈, 피해 감소. 힘 스탯의 근접 공격력은 속성으로 이미 적용돼 있다. */
public final class CombatListener implements Listener {

    /** @param ranged 화살처럼 원거리 공격 보너스를 받는지 */
    private record Strike(ItemStack weapon, boolean ranged) {
    }

    private static final Set<DamageCause> UNAVOIDABLE =
            EnumSet.of(DamageCause.VOID, DamageCause.KILL, DamageCause.SUICIDE, DamageCause.STARVATION);

    private static final Set<DamageCause> FIRE =
            EnumSet.of(DamageCause.FIRE, DamageCause.FIRE_TICK, DamageCause.LAVA, DamageCause.HOT_FLOOR, DamageCause.CAMPFIRE);

    private final ProfileService profiles;
    private final RpgSettings settings;
    private final GearBonuses gear;
    private final Passives passives;
    private final Chance chance;
    /** 스킬로 주고 있는 피해. 스킬이 아니면 null */
    private Strike strike;
    /** 행운으로 치명타가 난 마지막 공격 */
    private EntityDamageByEntityEvent lastCritical;

    public CombatListener(ProfileService profiles, RpgSettings settings, GearBonuses gear, Passives passives,
                          Chance chance) {
        this.profiles = profiles;
        this.settings = settings;
        this.gear = gear;
        this.passives = passives;
        this.chance = chance;
    }

    /**
     * 스킬로 피해를 준다. 일반 공격처럼 스탯, 특성, 장비, 치명타가 적용되고 대상의 무적 시간은 무시한다.
     *
     * @param weapon 스킬을 쓸 때의 무기
     */
    public void strike(Player attacker, LivingEntity target, double damage, ItemStack weapon, boolean ranged) {
        strike = new Strike(weapon, ranged);
        try {
            target.setNoDamageTicks(0);
            target.damage(damage, DamageSource.builder(DamageType.PLAYER_ATTACK)
                    .withCausingEntity(attacker).withDirectEntity(attacker).build());
        } finally {
            strike = null;
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onAttack(EntityDamageByEntityEvent event) {
        Player attacker = attacker(event);
        if (attacker == null) {
            return;
        }
        boolean melee = strike == null ? event.getDamager() == attacker : !strike.ranged();
        ItemStack weapon = weapon(event, attacker);
        Profile profile = profiles.get(attacker.getUniqueId());
        double percent = settings.effect(profile, melee ? Talent.FURY : Talent.MARKSMAN)
                + gear.of(attacker, weapon, GearStat.ATTACK) + passives.attack(attacker, weapon, event.getEntity());
        if (event.getEntity() instanceof Enemy || TrainingBots.isBot(event.getEntity())) {
            percent += settings.bonus(profile, Field.COMBAT);
        }
        if (!melee) {
            percent += settings.effect(profile, Stat.STRENGTH);
        }
        double multiplier = (1 + percent / 100) * gear.multiplier(attacker, weapon, strike != null);
        boolean critical = chance.roll(settings.effect(profile, Stat.LUCK)
                + settings.effect(profile, Talent.PRECISION) + gear.of(attacker, weapon, GearStat.CRITICAL)
                + passives.critical(attacker));
        if (critical) {
            lastCritical = event;
            multiplier *= settings.criticalDamage();
        }
        if (multiplier != 1) {
            event.setDamage(event.getDamage() * Math.max(0, multiplier));
        }
        if (critical) {
            Location center = event.getEntity().getLocation().add(0, event.getEntity().getHeight() / 2, 0);
            center.getWorld().spawnParticle(Particle.ENCHANTED_HIT, center, 16, 0.3, 0.4, 0.3, 0.2);
            attacker.playSound(center, Sound.ENTITY_PLAYER_ATTACK_CRIT, 1f, 0.8f);
        }
    }

    public boolean wasCritical(EntityDamageByEntityEvent event) {
        return event == lastCritical;
    }

    /** 방어구까지 계산된 최종 피해량으로 회복한다. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDealtDamage(EntityDamageByEntityEvent event) {
        Player attacker = attacker(event);
        if (attacker == null || attacker.isDead()) {
            return;
        }
        double lifesteal = settings.effect(profiles.get(attacker.getUniqueId()), Talent.LIFESTEAL)
                + gear.of(attacker, weapon(event, attacker), GearStat.LIFESTEAL) + passives.lifesteal(attacker);
        double healing = event.getFinalDamage() * lifesteal / 100;
        if (healing > 0) {
            attacker.setHealth(Math.min(StatEffects.maxHealth(attacker), attacker.getHealth() + healing));
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHurt(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player player && !UNAVOIDABLE.contains(event.getCause())) {
            if (FIRE.contains(event.getCause()) && passives.isFireproof(player)) {
                event.setCancelled(true);
                player.setFireTicks(0);
                return;
            }
            double reduction = settings.effect(profiles.get(player.getUniqueId()), Talent.TOUGHNESS)
                    + gear.of(player, GearStat.TOUGHNESS) - passives.taken(player);
            if (reduction != 0) {
                event.setDamage(event.getDamage() * Math.max(0, 1 - reduction / 100));
            }
        }
    }

    /** 공격에 쓴 무기. 화살은 쏠 때의 활이며, 알 수 없으면 null */
    private ItemStack weapon(EntityDamageByEntityEvent event, Player attacker) {
        if (strike != null) {
            return strike.weapon();
        }
        return event.getDamager() instanceof AbstractArrow arrow
                ? arrow.getWeapon() : attacker.getInventory().getItemInMainHand();
    }

    /** 받은 피해의 일부를 공격한 대상에게 돌려준다. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onReflect(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player player) || event.getCause() == DamageCause.THORNS) {
            return;
        }
        Entity source = event.getDamageSource().getCausingEntity();
        double reflected = event.getFinalDamage() * passives.reflect(player) / 100;
        if (reflected > 0 && source instanceof LivingEntity attacker && attacker != player) {
            attacker.damage(reflected, DamageSource.builder(DamageType.THORNS)
                    .withCausingEntity(player).withDirectEntity(player).build());
            attacker.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, attacker.getLocation().add(0, 1, 0), 10, 0.3, 0.4, 0.3, 0.1);
        }
    }

    /** 직접 공격이나 화살로 때린 플레이어. 가시나 휩쓸기 같은 부가 피해는 제외한다. */
    private static Player attacker(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Player player && event.getCause() == DamageCause.ENTITY_ATTACK) {
            return player;
        }
        return event.getDamager() instanceof AbstractArrow arrow && arrow.getShooter() instanceof Player shooter
                ? shooter : null;
    }
}

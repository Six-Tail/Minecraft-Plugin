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
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Enemy;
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

    private static final Set<DamageCause> UNAVOIDABLE =
            EnumSet.of(DamageCause.VOID, DamageCause.KILL, DamageCause.SUICIDE, DamageCause.STARVATION);

    private final ProfileService profiles;
    private final RpgSettings settings;
    private final GearBonuses gear;
    private final Chance chance;
    /** 행운으로 치명타가 난 마지막 공격 */
    private EntityDamageByEntityEvent lastCritical;

    public CombatListener(ProfileService profiles, RpgSettings settings, GearBonuses gear, Chance chance) {
        this.profiles = profiles;
        this.settings = settings;
        this.gear = gear;
        this.chance = chance;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onAttack(EntityDamageByEntityEvent event) {
        Player attacker = attacker(event);
        if (attacker == null) {
            return;
        }
        boolean melee = event.getDamager() == attacker;
        ItemStack weapon = weapon(event, attacker);
        Profile profile = profiles.get(attacker.getUniqueId());
        double percent = settings.effect(profile, melee ? Talent.FURY : Talent.MARKSMAN)
                + gear.of(attacker, weapon, GearStat.ATTACK);
        if (event.getEntity() instanceof Enemy) {
            percent += settings.bonus(profile, Field.COMBAT);
        }
        if (!melee) {
            percent += settings.effect(profile, Stat.STRENGTH);
        }
        double multiplier = 1 + percent / 100;
        boolean critical = chance.roll(settings.effect(profile, Stat.LUCK)
                + settings.effect(profile, Talent.PRECISION) + gear.of(attacker, weapon, GearStat.CRITICAL));
        if (critical) {
            lastCritical = event;
            multiplier *= settings.criticalDamage();
        }
        if (multiplier != 1) {
            event.setDamage(event.getDamage() * multiplier);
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
                + gear.of(attacker, weapon(event, attacker), GearStat.LIFESTEAL);
        double healing = event.getFinalDamage() * lifesteal / 100;
        if (healing > 0) {
            attacker.setHealth(Math.min(StatEffects.maxHealth(attacker), attacker.getHealth() + healing));
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHurt(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player player && !UNAVOIDABLE.contains(event.getCause())) {
            double reduction = settings.effect(profiles.get(player.getUniqueId()), Talent.TOUGHNESS)
                    + gear.of(player, GearStat.TOUGHNESS);
            if (reduction > 0) {
                event.setDamage(event.getDamage() * Math.max(0, 1 - reduction / 100));
            }
        }
    }

    /** 공격에 쓴 무기. 화살은 쏠 때의 활이며, 알 수 없으면 null */
    private static ItemStack weapon(EntityDamageByEntityEvent event, Player attacker) {
        return event.getDamager() instanceof AbstractArrow arrow
                ? arrow.getWeapon() : attacker.getInventory().getItemInMainHand();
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

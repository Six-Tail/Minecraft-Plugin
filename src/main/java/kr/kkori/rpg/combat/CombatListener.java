package kr.kkori.rpg.combat;

import kr.kkori.rpg.RpgSettings;
import kr.kkori.rpg.profile.Profile;
import kr.kkori.rpg.profile.ProfileService;
import kr.kkori.rpg.profile.Stat;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;

import java.util.function.DoubleSupplier;

/** 화살의 공격력 보너스와 치명타. 근접 공격력은 속성으로 이미 적용돼 있다. */
public final class CombatListener implements Listener {

    private final ProfileService profiles;
    private final RpgSettings settings;
    private final DoubleSupplier random;

    /** @param random 0 이상 1 미만의 난수 */
    public CombatListener(ProfileService profiles, RpgSettings settings, DoubleSupplier random) {
        this.profiles = profiles;
        this.settings = settings;
        this.random = random;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {
        boolean melee = event.getCause() == DamageCause.ENTITY_ATTACK && event.getDamager() instanceof Player;
        Player attacker;
        if (melee) {
            attacker = (Player) event.getDamager();
        } else if (event.getDamager() instanceof AbstractArrow arrow && arrow.getShooter() instanceof Player shooter) {
            attacker = shooter;
        } else {
            return;
        }

        Profile profile = profiles.get(attacker.getUniqueId());
        double multiplier = melee ? 1 : 1 + settings.effect(Stat.STRENGTH, profile.stat(Stat.STRENGTH)) / 100;
        boolean critical = random.getAsDouble() * 100 < settings.effect(Stat.LUCK, profile.stat(Stat.LUCK));
        if (critical) {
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
}

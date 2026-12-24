package kr.kkori.rpg.mob;

import com.destroystokyo.paper.event.entity.EntityAddToWorldEvent;
import kr.kkori.rpg.mob.MobLevels.Growth;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Boss;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.plugin.Plugin;

/** 나타난 몬스터에게 레벨을 주고, 레벨에 맞게 주고받는 피해를 바꾼다. */
public final class MobLevelListener implements Listener {

    private final Plugin plugin;
    private final MobLevels levels;

    public MobLevelListener(Plugin plugin, MobLevels levels) {
        this.plugin = plugin;
        this.levels = levels;
    }

    /** 플러그인이 켜지기 전에 나타나 있던 몬스터 */
    public void applyToLoaded() {
        for (World world : plugin.getServer().getWorlds()) {
            world.getLivingEntities().forEach(this::apply);
        }
    }

    /** 새로 나타날 때와 청크가 다시 불려 올 때 모두 부른다. */
    @EventHandler
    public void onAppear(EntityAddToWorldEvent event) {
        apply(event.getEntity());
    }

    private void apply(Entity entity) {
        if (!(entity instanceof LivingEntity mob)) {
            return;
        }
        Location spawn = plugin.getServer().getWorlds().getFirst().getSpawnLocation();
        levels.apply(mob, spawn);
        if (mob instanceof Boss && levels.level(mob) > 0 && mob.customName() == null) { // 보스바에 이름이 나온다
            mob.customName(Component.textOfChildren(Component.text("Lv." + levels.level(mob) + " "),
                    Component.translatable(mob.getType())));
        }
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        Entity source = event.getDamageSource().getCausingEntity();
        if (event.getEntity() instanceof Player) {
            if (source != null && levels.level(source) > 1) {
                boolean explosion = event.getCause() == DamageCause.ENTITY_EXPLOSION;
                event.setDamage(event.getDamage() * levels.multiplier(source, explosion ? Growth.EXPLOSION : Growth.DAMAGE));
            }
        } else if (source == null && event.getEntity() instanceof LivingEntity mob && event.getCause() != DamageCause.KILL) {
            hurtByNature(event, mob);
        }
    }

    /** 불, 독, 추락, 햇빛처럼 공격한 이가 없는 피해는 늘어난 체력만큼 키워, 레벨이 높아도 원래와 같은 비율로 깎는다. */
    private void hurtByNature(EntityDamageEvent event, LivingEntity mob) {
        double ratio = levels.healthRatio(mob);
        if (ratio == 1) {
            return;
        }
        double damage = event.getDamage() * ratio;
        if (event.getCause() == DamageCause.POISON) { // 독으로는 죽지 않는다
            damage = Math.min(damage, Math.max(0, mob.getHealth() - 1));
        }
        event.setDamage(damage);
    }

    /** 위더가 소환되며 채우는 체력이나 엔드 수정의 회복도 같은 비율로 키운다. */
    @EventHandler(ignoreCancelled = true)
    public void onRegain(EntityRegainHealthEvent event) {
        if (event.getEntity() instanceof LivingEntity mob) {
            double ratio = levels.healthRatio(mob);
            if (ratio != 1) {
                event.setAmount(event.getAmount() * ratio);
            }
        }
    }
}

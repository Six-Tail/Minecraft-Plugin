package kr.kkori.rpg.indicator;

import kr.kkori.rpg.combat.CombatListener;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/** 플레이어가 준 피해를 맞은 자리에서 떠오르는 숫자로 보여 준다. */
public final class DamageNumbers implements Listener {

    private static final float SCALE = 0.6f;
    private static final float CRITICAL_SCALE = 0.95f;
    private static final int POP_TICKS = 3;
    private static final int HOLD_TICKS = 6;
    private static final int FADE_TICKS = 10;
    private static final double POP_RISE = 0.2;
    private static final double FADE_RISE = 0.7;

    private final Plugin plugin;
    private final DamageSkins skins;
    private final CombatListener combat;
    private final boolean visibleToAll;
    private final Set<TextDisplay> shown = new HashSet<>();

    public DamageNumbers(Plugin plugin, DamageSkins skins, CombatListener combat, boolean visibleToAll) {
        this.plugin = plugin;
        this.skins = skins;
        this.combat = combat;
        this.visibleToAll = visibleToAll;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {
        if (event.getFinalDamage() > 0 && event.getEntity() instanceof LivingEntity victim
                && event.getDamageSource().getCausingEntity() instanceof Player attacker && attacker != victim) {
            show(attacker, victim, event.getFinalDamage(), event.isCritical() || combat.wasCritical(event));
        }
    }

    private void show(Player attacker, LivingEntity victim, double damage, boolean critical) {
        float scale = critical ? CRITICAL_SCALE : SCALE;
        TextDisplay display = victim.getWorld().spawn(position(attacker, victim), TextDisplay.class, spawned -> {
            spawned.setPersistent(false);
            spawned.setVisibleByDefault(visibleToAll);
            spawned.text(skins.get(attacker).render(damage, critical));
            spawned.setBillboard(Display.Billboard.CENTER);
            spawned.setBackgroundColor(Color.fromARGB(0));
            spawned.setBrightness(new Display.Brightness(15, 15));
            spawned.setTransformation(transformation(0, scale * 0.4f));
        });
        shown.add(display);
        if (!visibleToAll) {
            attacker.showEntity(plugin, display);
        }
        // 생성된 다음 틱부터 변화를 주어야 클라이언트가 부드럽게 이어 그린다
        later(display, 2, () -> animate(display, POP_TICKS, POP_RISE, scale));
        later(display, 2 + POP_TICKS + HOLD_TICKS, () -> {
            animate(display, FADE_TICKS, FADE_RISE, scale * 0.8f);
            display.setTextOpacity((byte) 30);
        });
        later(display, 2 + POP_TICKS + HOLD_TICKS + FADE_TICKS, () -> {
            shown.remove(display);
            display.remove();
        });
    }

    /** 맞은 대상의 몸통에서 공격자 쪽으로 조금 나온 위치. 여러 숫자가 겹치지 않게 흩뜨린다. */
    private static Location position(Player attacker, LivingEntity victim) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        Location center = victim.getLocation().add(0, victim.getHeight() * random.nextDouble(0.55, 0.85), 0);
        Vector toAttacker = attacker.getEyeLocation().toVector().subtract(center.toVector());
        if (toAttacker.lengthSquared() > 0.01) {
            center.add(toAttacker.normalize().multiply(victim.getWidth() / 2 + 0.2));
        }
        center.add(random.nextDouble(-0.35, 0.35), 0, random.nextDouble(-0.35, 0.35));
        center.setYaw(0);
        center.setPitch(0);
        return center;
    }

    private static void animate(TextDisplay display, int ticks, double rise, float scale) {
        display.setInterpolationDelay(0);
        display.setInterpolationDuration(ticks);
        display.setTransformation(transformation(rise, scale));
    }

    private static Transformation transformation(double rise, float scale) {
        return new Transformation(new Vector3f(0, (float) rise, 0), new Quaternionf(),
                new Vector3f(scale), new Quaternionf());
    }

    private void later(TextDisplay display, int ticks, Runnable action) {
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (display.isValid()) {
                action.run();
            } else {
                shown.remove(display);
            }
        }, ticks);
    }

    public void removeAll() {
        shown.forEach(TextDisplay::remove);
        shown.clear();
    }
}

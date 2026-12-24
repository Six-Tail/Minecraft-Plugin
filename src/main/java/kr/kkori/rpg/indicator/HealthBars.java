package kr.kkori.rpg.indicator;

import kr.kkori.rpg.Text;
import kr.kkori.rpg.mob.MobLevels;
import kr.kkori.rpg.skill.Stunt;
import kr.kkori.rpg.training.TrainingBots;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Boss;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * 때리거나 바라본 몬스터와 동물의 머리 위에 잠시 나타나는 체력바.
 * 대상에 태우면 말처럼 탈 수 있는 동물에 플레이어가 타지 못하므로, 매 틱 위치를 따라가게 한다.
 */
public final class HealthBars implements Listener {

    private static final int LOOK_INTERVAL = 4;
    private static final double HEIGHT_ABOVE_HEAD = 0.25;
    private static final float SCALE = 0.6f;
    /** 월드에서 보이는 크기에 맞춘 폰트 */
    private static final Key FONT = Key.key("kkori", "world");

    private static final class Bar {

        private final TextDisplay display;
        private int ticksLeft;
        private double health = -1;
        private double maxHealth = -1;

        private Bar(TextDisplay display) {
            this.display = display;
        }
    }

    private final Plugin plugin;
    private final MobLevels levels;
    private final int visibleTicks;
    private final int lookDistance;
    private final Map<LivingEntity, Bar> bars = new HashMap<>();
    private int tick;

    /** @param lookDistance 바라봤을 때 표시하는 거리. 0이면 때렸을 때만 표시한다. */
    public HealthBars(Plugin plugin, MobLevels levels, int visibleSeconds, int lookDistance) {
        this.plugin = plugin;
        this.levels = levels;
        this.visibleTicks = Math.max(1, visibleSeconds) * 20;
        this.lookDistance = Math.clamp(lookDistance, 0, 32);
    }

    public void start() {
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 1, 1);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {
        if (event.getDamageSource().getCausingEntity() instanceof Player) {
            show(event.getEntity(), visibleTicks);
        }
    }

    private void tick() {
        if (lookDistance > 0 && ++tick % LOOK_INTERVAL == 0) {
            for (Player player : Bukkit.getOnlinePlayers()) {
                show(player.getTargetEntity(lookDistance), LOOK_INTERVAL * 3);
            }
        }
        for (Iterator<Map.Entry<LivingEntity, Bar>> iterator = bars.entrySet().iterator(); iterator.hasNext(); ) {
            Map.Entry<LivingEntity, Bar> entry = iterator.next();
            LivingEntity entity = entry.getKey();
            Bar bar = entry.getValue();
            if (--bar.ticksLeft <= 0 || !canShow(entity) || !bar.display.isValid()
                    || bar.display.getWorld() != entity.getWorld()) {
                bar.display.remove();
                iterator.remove();
            } else {
                bar.display.teleport(above(entity));
                update(bar, entity);
            }
        }
    }

    private void show(Entity target, int ticks) {
        if (!(target instanceof LivingEntity entity) || !canShow(entity)) {
            return;
        }
        Bar bar = bars.get(entity);
        if (bar == null) {
            bar = new Bar(entity.getWorld().spawn(above(entity), TextDisplay.class, display -> {
                display.setPersistent(false);
                display.setBillboard(Display.Billboard.CENTER);
                display.setBackgroundColor(Color.fromARGB(0));
                display.setShadowed(true);
                display.setBrightness(new Display.Brightness(15, 15));
                display.setTeleportDuration(2);
                display.setViewRange(0.4f);
                display.setTransformation(new Transformation(new Vector3f(), new Quaternionf(),
                        new Vector3f(SCALE), new Quaternionf()));
            }));
            bars.put(entity, bar);
            update(bar, entity);
        }
        bar.ticksLeft = Math.max(bar.ticksLeft, ticks);
    }

    /**
     * 보스는 전용 보스바가 있고, 훈련용 봇은 피해 기록이 떠 있고, 시네마틱의 분신은 다치지 않고,
     * 투명한 대상은 위치가 드러나면 안 되므로 제외한다.
     */
    private static boolean canShow(LivingEntity entity) {
        return entity.isValid() && !entity.isDead() && !entity.isInvisible() && !(entity instanceof Player)
                && !(entity instanceof ArmorStand) && !(entity instanceof Boss) && !TrainingBots.isBot(entity)
                && !Stunt.isStunt(entity);
    }

    private static Location above(LivingEntity entity) {
        Location location = entity.getLocation();
        // 이름표가 있으면 그 위에 표시한다
        double nameTag = entity.customName() != null && entity.isCustomNameVisible() ? 0.3 : 0;
        location.add(0, entity.getHeight() + HEIGHT_ABOVE_HEAD + nameTag, 0);
        location.setYaw(0);
        location.setPitch(0);
        return location;
    }

    private void update(Bar bar, LivingEntity entity) {
        AttributeInstance attribute = entity.getAttribute(Attribute.MAX_HEALTH);
        double maxHealth = attribute == null ? entity.getHealth() : attribute.getValue();
        if (bar.health == entity.getHealth() && bar.maxHealth == maxHealth) {
            return;
        }
        bar.health = entity.getHealth();
        bar.maxHealth = maxHealth;
        Component name = entity.customName() != null ? entity.customName() : Component.translatable(entity.getType());
        int level = levels.level(entity);
        Component title = Component.textOfChildren(level == 0 ? Component.empty() : Text.of("<#FFD76A>Lv.%s ", level), name,
                Text.of("  <#D8D8E4>%s / %s", (long) Math.ceil(bar.health), (long) Math.ceil(maxHealth))).font(FONT);
        bar.display.text(Component.textOfChildren(title, Component.newline(), HealthBarText.render(bar.health, maxHealth)));
    }

    public void removeAll() {
        bars.values().forEach(bar -> bar.display.remove());
        bars.clear();
    }
}

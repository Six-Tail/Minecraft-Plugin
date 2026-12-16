package kr.kkori.rpg.skill;

import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import kr.kkori.rpg.training.TrainingBots;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Allay;
import org.bukkit.entity.Bat;
import org.bukkit.entity.Bee;
import org.bukkit.entity.Blaze;
import org.bukkit.entity.Breeze;
import org.bukkit.entity.Creeper;
import org.bukkit.entity.EnderDragon;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Flying;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Parrot;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Vex;
import org.bukkit.entity.Wither;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 궁극기 범위 안의 적이 빠져나가지 못하게 하는 기절. 몬스터는 그 자리에 멈추고, 플레이어는 걷거나 뛰거나 공격할 수 없다.
 * 풀리는 순간 그때까지 받은 힘으로 날아가므로 마지막 일격에는 밀려난다.
 */
public final class Stun implements Listener {

    /** 멈춰 둔 몬스터의 표시. 서버가 갑자기 꺼져도 다시 불러올 때 풀어 준다. */
    private static final String TAG = "kkori_stunned";
    private static final int STAR_COLOR = 0xFFE27A;
    /** 멈춘 몬스터가 한 틱에 내려앉는 높이 */
    private static final double[] SINKS = {0.4, 0.1};

    private static final class Daze {

        private int end;
        /** 이 기절 때문에 멈춘 몬스터인지. 원래 움직이지 않던 몬스터는 풀 때도 그대로 둔다. */
        private final boolean halted;

        private Daze(boolean halted) {
            this.halted = halted;
        }
    }

    private final Plugin plugin;
    private final NamespacedKey key;
    private final boolean players;
    private final Map<LivingEntity, Daze> dazes = new HashMap<>();

    Stun(Plugin plugin) {
        this.plugin = plugin;
        this.key = new NamespacedKey(plugin, "stun");
        this.players = plugin.getConfig().getBoolean("stun.players");
    }

    void start() {
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 1, 1);
        for (World world : Bukkit.getWorlds()) {
            world.getEntitiesByClass(Mob.class).forEach(Stun::recover);
        }
    }

    /** ticks 동안 기절시킨다. 이미 기절했으면 더 긴 쪽을 따른다. */
    void hold(LivingEntity target, int ticks) {
        if (target instanceof Player && !players) {
            return;
        }
        Daze daze = dazes.get(target);
        if (daze == null) {
            daze = new Daze(target instanceof Mob mob && mob.hasAI());
            dazes.put(target, daze);
            if (daze.halted) {
                target.addScoreboardTag(TAG);
                ((Mob) target).setAI(false);
            } else if (target instanceof Player player) {
                root(player, Attribute.MOVEMENT_SPEED);
                root(player, Attribute.JUMP_STRENGTH);
                player.setGliding(false);
            }
        }
        daze.end = Math.max(daze.end, Bukkit.getCurrentTick() + ticks);
    }

    private void root(Player player, Attribute attribute) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance != null && instance.getModifier(key) == null) {
            instance.addTransientModifier(new AttributeModifier(key, -1, AttributeModifier.Operation.MULTIPLY_SCALAR_1));
        }
    }

    public boolean isStunned(Entity entity) {
        return entity instanceof LivingEntity && dazes.containsKey(entity);
    }

    /** 수평으로 끌거나 쓸어 간다. 멈춘 몬스터는 힘으로 움직이지 않으므로 직접 옮긴다. */
    void carry(LivingEntity target, Vector way) {
        Daze daze = dazes.get(target);
        if (daze == null || !daze.halted) {
            target.setVelocity(way);
            return;
        }
        for (double step : new double[] {0, 1.05}) { // 한 칸짜리 턱은 넘는다
            Location to = target.getLocation().add(way.getX(), step, way.getZ());
            if (!target.collidesAt(to)) {
                target.teleport(to);
                return;
            }
        }
    }

    private void tick() {
        int now = Bukkit.getCurrentTick();
        for (Map.Entry<LivingEntity, Daze> entry : List.copyOf(dazes.entrySet())) {
            LivingEntity target = entry.getKey();
            if (now >= entry.getValue().end || !target.isValid() || target.isDead()) {
                release(target);
                continue;
            }
            if (entry.getValue().halted) {
                sink(target);
                if (target instanceof Creeper creeper) {
                    creeper.setFuseTicks(0); // 멈춰 있어도 심지는 계속 탄다
                }
            }
            if (now % 2 == 0 && !TrainingBots.isBot(target)) {
                stars(target, now);
            }
        }
    }

    /** 공중에서 멈추면 떠 있게 되므로 천천히 내려앉힌다. */
    private static void sink(LivingEntity target) {
        if (target instanceof Flying || target instanceof Blaze || target instanceof Vex || target instanceof Bee || target instanceof Bat
                || target instanceof Allay || target instanceof Parrot || target instanceof Breeze || target instanceof Wither
                || target instanceof EnderDragon || !target.hasGravity() || target.isInWater() || target.isInsideVehicle()) {
            return;
        }
        for (double depth : SINKS) {
            Location below = target.getLocation().subtract(0, depth, 0);
            if (!target.collidesAt(below)) {
                target.teleport(below);
                return;
            }
        }
    }

    /** 머리 위를 도는 별 */
    private static void stars(LivingEntity target, int now) {
        double wide = Math.max(0.35, target.getWidth() * 0.6);
        Location head = target.getLocation().add(0, target.getHeight() + 0.3, 0);
        for (int i = 0; i < 3; i++) {
            double turn = now * 0.28 + Math.TAU * i / 3;
            Fx.glow(head.clone().add(Math.cos(turn) * wide, 0, Math.sin(turn) * wide), 0xFFFFFF, STAR_COLOR, 0.7, 1, 0);
        }
    }

    private void release(LivingEntity target) {
        Daze daze = dazes.remove(target);
        if (daze == null) {
            return;
        }
        if (daze.halted) {
            recover((Mob) target);
        } else if (target instanceof Player player) {
            for (Attribute attribute : new Attribute[] {Attribute.MOVEMENT_SPEED, Attribute.JUMP_STRENGTH}) {
                AttributeInstance instance = player.getAttribute(attribute);
                if (instance != null) {
                    instance.removeModifier(key);
                }
            }
        }
    }

    private static void recover(Mob mob) {
        if (mob.removeScoreboardTag(TAG)) {
            mob.setAI(true);
        }
    }

    void releaseAll() {
        List.copyOf(dazes.keySet()).forEach(this::release);
    }

    @EventHandler
    public void onLoad(EntitiesLoadEvent event) {
        for (Entity entity : event.getEntities()) {
            if (entity instanceof Mob mob && !dazes.containsKey(mob)) {
                recover(mob);
            }
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        release(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInteract(PlayerInteractEvent event) {
        if (isStunned(event.getPlayer())) {
            event.setUseItemInHand(Event.Result.DENY);
            event.setUseInteractedBlock(Event.Result.DENY);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInteractEntity(PlayerInteractEntityEvent event) {
        event.setCancelled(event.isCancelled() || isStunned(event.getPlayer()));
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onSwing(PrePlayerAttackEntityEvent event) {
        event.setCancelled(event.isCancelled() || isStunned(event.getPlayer()));
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onShoot(EntityShootBowEvent event) {
        event.setCancelled(event.isCancelled() || isStunned(event.getEntity()));
    }

    /** 멈추기 직전에 휘두른 공격도 막는다. 이미 날아간 화살은 그대로 맞는다. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onAttack(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Projectile) && isStunned(event.getDamager())) {
            event.setCancelled(true);
        }
    }
}

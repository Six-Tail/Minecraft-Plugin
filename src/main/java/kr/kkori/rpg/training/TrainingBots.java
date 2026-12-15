package kr.kkori.rpg.training;

import kr.kkori.rpg.Text;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** 스킬과 무기를 시험하는 훈련용 봇. 죽지 않고 받은 피해를 머리 위에 보여 주며, 밀려나면 제자리로 돌아온다. */
public final class TrainingBots implements Listener {

    public static final int MAX_AT_ONCE = 10;

    private static final int MAX_TOTAL = 30;
    private static final String TAG = "kkori_training_bot";
    private static final String NAME = "<#FFD76A>훈련용 봇";
    private static final double HEALTH = 1024;
    private static final int PERIOD = 4;
    /** 이만큼 맞지 않으면 결과를 알리고 제자리로 돌아간다 */
    private static final int REST_TICKS = 60;
    private static final double SPACING = 1.8;
    private static final double REACH = 16;
    private static final double NEAR = 4;

    private static final Set<DamageCause> REMOVING = EnumSet.of(DamageCause.KILL, DamageCause.VOID);
    private static final Set<DamageCause> IGNORED = EnumSet.of(DamageCause.FALL, DamageCause.CRAMMING, DamageCause.DROWNING,
            DamageCause.SUFFOCATION, DamageCause.FLY_INTO_WALL);

    private static final class Bot {

        private final Location home;
        private final DamageTally tally = new DamageTally();
        /** 마지막으로 때린 플레이어. 불과 독의 피해도 이 플레이어의 것으로 본다. */
        private UUID attacker;

        private Bot(Location home) {
            this.home = home;
        }
    }

    private final Plugin plugin;
    private final Map<Mannequin, Bot> bots = new HashMap<>();

    public TrainingBots(Plugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, PERIOD, PERIOD);
    }

    public static boolean isBot(Entity entity) {
        return entity instanceof Mannequin && entity.getScoreboardTags().contains(TAG);
    }

    /**
     * 바라보는 땅에 나란히 세운다. 멀거나 허공이면 바로 앞에 세운다.
     *
     * @return 세운 봇의 수. 이미 너무 많으면 count보다 적다.
     */
    public int summon(Player player, int count) {
        prune();
        int allowed = Math.min(Math.min(count, MAX_AT_ONCE), MAX_TOTAL - bots.size());
        Location eye = player.getEyeLocation();
        Vector forward = new Vector(-Math.sin(Math.toRadians(eye.getYaw())), 0, Math.cos(Math.toRadians(eye.getYaw())));
        Vector side = new Vector(-forward.getZ(), 0, forward.getX());
        RayTraceResult aimed = player.getWorld().rayTraceBlocks(eye, eye.getDirection(), REACH, FluidCollisionMode.NEVER, true);
        Location center = aimed == null ? player.getLocation().add(forward.clone().multiply(NEAR))
                : aimed.getHitPosition().toLocation(player.getWorld()).subtract(eye.getDirection().multiply(0.4));
        for (int i = 0; i < allowed; i++) {
            Location place = stand(center.clone().add(side.clone().multiply((i - (allowed - 1) / 2.0) * SPACING)));
            place.setYaw(eye.getYaw() + 180);
            place.setPitch(0);
            spawn(place);
        }
        return Math.max(0, allowed);
    }

    /** 바로 아래의 땅. 없으면 그 자리 */
    private static Location stand(Location at) {
        RayTraceResult ground = at.getWorld().rayTraceBlocks(at.clone().add(0, 1, 0), new Vector(0, -1, 0), 12,
                FluidCollisionMode.NEVER, true);
        if (ground != null) {
            at.setY(ground.getHitPosition().getY());
        }
        return at;
    }

    private void spawn(Location home) {
        Mannequin bot = home.getWorld().spawn(home, Mannequin.class, spawned -> {
            spawned.setPersistent(false);
            spawned.addScoreboardTag(TAG);
            spawned.customName(Text.of(NAME));
            spawned.setCustomNameVisible(true);
            spawned.setDescription(null);
            spawned.setSilent(true);
            spawned.getAttribute(Attribute.MAX_HEALTH).setBaseValue(HEALTH);
            spawned.setHealth(spawned.getAttribute(Attribute.MAX_HEALTH).getValue());
            spawned.getEquipment().setHelmet(new ItemStack(Material.TARGET));
        });
        bots.put(bot, new Bot(home));
        home.getWorld().spawnParticle(Particle.CLOUD, home.clone().add(0, 1, 0), 16, 0.3, 0.6, 0.3, 0.03);
        home.getWorld().playSound(home, Sound.ENTITY_ARMOR_STAND_PLACE, 1, 1);
    }

    /** @return 없앤 봇의 수 */
    public int removeAll() {
        prune();
        int count = bots.size();
        bots.keySet().forEach(Entity::remove);
        bots.clear();
        return count;
    }

    private void prune() {
        bots.keySet().removeIf(bot -> !bot.isValid());
    }

    /** 한 방마다 가득 찬 체력에서 시작하게 해 아무리 세게 때려도 버틴다. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onHurt(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Mannequin bot) || !bots.containsKey(bot) || REMOVING.contains(event.getCause())) {
            return;
        }
        if (IGNORED.contains(event.getCause())) {
            event.setCancelled(true);
        } else {
            heal(bot);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamaged(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Mannequin mannequin) || REMOVING.contains(event.getCause())
                || event.getFinalDamage() <= 0) {
            return;
        }
        Bot bot = bots.get(mannequin);
        if (bot == null) {
            return;
        }
        if (event.getDamageSource().getCausingEntity() instanceof Player player) {
            bot.attacker = player.getUniqueId();
        }
        bot.tally.add(event.getFinalDamage(), Bukkit.getCurrentTick());
    }

    /** 체력보다 큰 한 방에도 쓰러지지 않는다. /kill로 없앨 때는 아이템을 남기지 않는다. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onDeath(EntityDeathEvent event) {
        if (!(event.getEntity() instanceof Mannequin bot) || !bots.containsKey(bot)) {
            return;
        }
        EntityDamageEvent last = bot.getLastDamageCause();
        if (last != null && REMOVING.contains(last.getCause())) {
            event.getDrops().clear();
            bots.remove(bot);
        } else {
            event.setReviveHealth(bot.getAttribute(Attribute.MAX_HEALTH).getValue());
            event.setCancelled(true);
        }
    }

    private static void heal(Mannequin bot) {
        bot.setHealth(bot.getAttribute(Attribute.MAX_HEALTH).getValue());
    }

    private void tick() {
        prune();
        int now = Bukkit.getCurrentTick();
        Map<UUID, DamageTally> totals = new HashMap<>(); // 같은 사람이 때린 봇은 함께 세고 함께 쉰다
        Map<UUID, Integer> counts = new HashMap<>();
        bots.values().stream().filter(bot -> !bot.tally.isEmpty()).forEach(bot -> {
            totals.computeIfAbsent(bot.attacker, id -> new DamageTally()).add(bot.tally);
            counts.merge(bot.attacker, 1, Integer::sum);
        });
        totals.values().removeIf(total -> total.idleTicks(now) < REST_TICKS);
        totals.forEach((attacker, total) -> report(attacker, counts.get(attacker), total));
        bots.forEach((mannequin, bot) -> {
            if (bot.tally.isEmpty()) {
                return;
            }
            if (totals.containsKey(bot.attacker)) {
                rest(mannequin, bot);
            } else {
                mannequin.customName(Text.of("<white>총 <#FF8A5C>%s <#8A8A99>| <white>초당 <#FFD76A>%s",
                        number(bot.tally.total()), number(bot.tally.perSecond())));
            }
        });
    }

    private static void report(UUID attacker, int count, DamageTally total) {
        Player player = attacker == null ? null : Bukkit.getPlayer(attacker);
        if (player != null) {
            Text.send(player, "<#FFD76A>● <white>훈련 결과%s  총 <#FF8A5C>%s <#8A8A99>| <white>%s번, 최고 <#FF8A5C>%s "
                            + "<#8A8A99>| <white>%s초 동안 초당 <#FFD76A>%s", count > 1 ? " (봇 " + count + "명)" : "",
                    number(total.total()), total.hits(), number(total.highest()), Text.number(total.seconds()),
                    number(total.perSecond()));
        }
    }

    /** 처음 모습으로 되돌린다. */
    private static void rest(Mannequin mannequin, Bot bot) {
        bot.tally.clear();
        bot.attacker = null;
        mannequin.customName(Text.of(NAME));
        mannequin.setFireTicks(0);
        mannequin.setFreezeTicks(0);
        mannequin.getActivePotionEffects().stream().map(PotionEffect::getType).forEach(mannequin::removePotionEffect);
        mannequin.setVelocity(new Vector());
        mannequin.teleport(bot.home);
        heal(mannequin);
    }

    private static String number(double value) {
        return value < 100 ? Text.number(value) : "%,d".formatted(Math.round(value));
    }
}

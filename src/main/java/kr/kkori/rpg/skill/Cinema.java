package kr.kkori.rpg.skill;

import com.destroystokyo.paper.event.player.PlayerStartSpectatingEntityEvent;
import com.destroystokyo.paper.event.player.PlayerStopSpectatingEntityEvent;
import kr.kkori.rpg.Text;
import kr.kkori.rpg.skill.Shot.View;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.IntConsumer;

/**
 * 궁극기를 쓴 사람에게만 보여 주는 3인칭 시네마틱. 관전 모드로 보이지 않는 카메라에 시점을 붙이고,
 * 몸은 {@link Stunt 분신}이 대신한다. 그동안은 움직일 수 없고 다치지 않으며, Shift를 누르면 건너뛴다.
 */
public final class Cinema implements Listener {

    /** 시네마틱 동안 가릴 화면 */
    public interface Screen {

        void show(Player player, boolean visible);
    }

    /** 카메라와 분신이 화면에 나타난 뒤에 시점을 옮긴다 */
    private static final int ENTER = 2;
    /**
     * 회전은 1.4도 단위로만 전해지므로, 조금씩 자주 보내면 화면이 떨린다.
     * 2틱마다 보내고 7틱에 걸쳐 따라가게 하면 부드럽다. 그만큼 늦어지므로 앞선 시간의 화면을 보낸다.
     */
    private static final int STEP = 2;
    private static final int SMOOTH = 7;
    private static final int LEAD = 5;
    /** 벽에 막혀 당겨졌던 카메라가 한 번에 물러나는 정도 */
    private static final double RELEASE = 0.05;
    /** 시선에서 이만큼 안에 있으면 화면을 막는다 */
    private static final double BLOCKING = 0.9;

    private record Act(int from, int until, IntConsumer action) {
    }

    /** 상영 중인 시네마틱 하나 */
    final class Take {

        private final Player player;
        private final Location home;
        private final int length;
        private final Stunt stunt;
        private final ItemDisplay camera;
        private final List<Shot> shots = new ArrayList<>();
        private final List<Act> acts = new ArrayList<>();
        private final Set<Entity> hidden = new HashSet<>();
        private Exit exit;
        private int time;
        /** 궁극기를 쓸 때 누른 Shift를 뗐는지 */
        private boolean released;
        private boolean skipped;
        private double reach = 1;
        private int shakeEnd;
        private int shakeTicks;
        private double shakePower;

        private Take(Player player, int length) {
            this.player = player;
            this.home = player.getLocation();
            this.length = length;
            this.stunt = new Stunt(plugin, player, home);
            this.camera = visuals.spawn(player.getEyeLocation(), ItemDisplay.class, display -> display.setTeleportDuration(SMOOTH));
        }

        Stunt stunt() {
            return stunt;
        }

        /** 장면이 끝나면 돌아오는 곳 */
        Location home() {
            return home.clone();
        }

        /** 쓴 사람의 눈으로 보는 화면. 처음과 끝을 이것으로 하면 1인칭과 매끄럽게 이어진다. */
        View eyes(double distance) {
            return View.through(home.clone().add(0, player.getEyeHeight(), 0), distance);
        }

        /** 시간 순서대로 넣는다. */
        Take shot(Shot shot) {
            shots.add(shot);
            return this;
        }

        /** 분신의 연기. from부터 until 전까지 매 틱 한다. action은 from부터 흐른 시간을 받는다. */
        Take act(int from, int until, IntConsumer action) {
            acts.add(new Act(from, until, action));
            return this;
        }

        Take act(int tick, Runnable action) {
            return act(tick, tick + 1, now -> action.run());
        }

        /** 지금부터 화면을 흔든다. 점점 잦아든다. */
        void shake(int ticks, double power) {
            shakeTicks = ticks;
            shakeEnd = time + ticks;
            shakePower = power;
        }

        private void tick() {
            if (time == ENTER) {
                enter();
            }
            if (exit != null && !player.isSneaking()) {
                released = true;
            }
            for (Act act : acts) {
                if (time >= act.from && time < act.until) {
                    act.action.accept(time - act.from);
                }
            }
            shoot();
            time++;
        }

        private void enter() {
            exit = Exit.of(player, home());
            player.getPersistentDataContainer().set(exitKey, PersistentDataType.STRING, exit.save());
            player.setGameMode(GameMode.SPECTATOR);
            if (player.getGameMode() == GameMode.SPECTATOR) {
                switching = true;
                player.setSpectatorTarget(camera);
                switching = false;
                screen.show(player, false);
                player.sendActionBar(Text.of("<#B8B8C8>Shift <#8A8A99>건너뛰기    <#B8B8C8>/스킬 연출 <#8A8A99>켜고 끄기"));
            }
        }

        private void shoot() {
            boolean shaking = time < shakeEnd;
            int next = index(time + 1);
            if (next != index(time)) { // 화면이 넘어가기 직전에 부드러운 이동을 꺼 두어야 한 번에 바뀐다
                camera.setTeleportDuration(0);
                return;
            }
            boolean cut = time > 0 && index(time - 1) != index(time);
            if (cut || shaking || time % STEP == 0) {
                Shot shot = shots.get(index(time));
                int until = next + 1 < shots.size() ? shots.get(next + 1).from() : length;
                View view = shot.path().apply(cut ? time : Math.min(time + (shaking ? 1 : LEAD), until));
                camera.teleport(place(view, cut, shaking));
                camera.setTeleportDuration(shaking ? 2 : SMOOTH);
            }
        }

        private int index(int at) {
            int index = 0;
            while (index + 1 < shots.size() && shots.get(index + 1).from() <= at) {
                index++;
            }
            return index;
        }

        /** 카메라 바로 앞에서 화면을 막는 대상은 보는 사람에게만 잠시 감춘다. */
        private void clear(Location eye, Vector focus) {
            Vector way = focus.clone().subtract(eye.toVector());
            double depth = Math.min(6, way.length() * 0.6);
            Vector step = way.normalize();
            Set<Entity> blocking = new HashSet<>();
            for (double at = 0; at <= depth; at += 1.5) {
                Location point = eye.clone().add(step.clone().multiply(at));
                for (LivingEntity entity : point.getNearbyLivingEntities(BLOCKING)) {
                    if (!Stunt.isStunt(entity) && !entity.equals(player)) {
                        blocking.add(entity);
                    }
                }
            }
            hidden.removeIf(entity -> {
                boolean over = !blocking.contains(entity);
                if (over) {
                    player.showEntity(plugin, entity);
                }
                return over;
            });
            for (Entity entity : blocking) {
                if (player.canSee(entity)) {
                    player.hideEntity(plugin, entity);
                    hidden.add(entity);
                }
            }
        }

        private Location place(View view, boolean cut, boolean shaking) {
            World world = home.getWorld();
            Vector back = view.eye().clone().subtract(view.focus());
            double open = open(world, view.focus(), back);
            reach = cut || open < reach ? open : Math.min(open, reach + RELEASE);
            Location eye = view.focus().clone().add(back.multiply(reach)).toLocation(world);
            Vector direction = view.direction();
            if (shaking) {
                double power = shakePower * (shakeEnd - time) / shakeTicks;
                eye.add(Fx.random(-power, power), Fx.random(-power, power), Fx.random(-power, power));
                direction.add(new Vector(Fx.random(-power, power), Fx.random(-power, power), Fx.random(-power, power)).multiply(0.12));
            }
            clear(eye, view.focus());
            return eye.setDirection(direction);
        }

        private boolean isOver() {
            return skipped || time >= length || player.isDead() || !camera.isValid() || exit != null
                    && (player.getGameMode() != GameMode.SPECTATOR || !camera.equals(player.getSpectatorTarget()));
        }

        private void close() {
            hidden.forEach(entity -> player.showEntity(plugin, entity));
            hidden.clear();
            if (exit != null) {
                exit.apply(player);
                player.getPersistentDataContainer().remove(exitKey);
                screen.show(player, true);
            }
            stunt.remove();
            visuals.remove(camera);
        }
    }

    private final Plugin plugin;
    private final Visuals visuals;
    private final Screen screen;
    private final boolean enabled;
    private final NamespacedKey offKey;
    private final NamespacedKey exitKey;
    private final Map<UUID, Take> takes = new HashMap<>();
    /** 직접 시점을 옮기고 있는지 */
    private boolean switching;

    Cinema(Plugin plugin, Visuals visuals, Screen screen) {
        this.plugin = plugin;
        this.visuals = visuals;
        this.screen = screen;
        this.enabled = plugin.getConfig().getBoolean("cinematic.enabled");
        this.offKey = new NamespacedKey(plugin, "cinematic_off");
        this.exitKey = new NamespacedKey(plugin, "cinematic_exit");
    }

    void start() {
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 1, 1);
    }

    /** @return 시네마틱을 보게 되었으면 true */
    public boolean toggle(Player player) {
        boolean on = player.getPersistentDataContainer().has(offKey);
        if (on) {
            player.getPersistentDataContainer().remove(offKey);
        } else {
            player.getPersistentDataContainer().set(offKey, PersistentDataType.BOOLEAN, true);
        }
        return on;
    }

    /**
     * 시네마틱을 시작한다. 컷은 돌려받은 것에 바로 넣어야 한다.
     *
     * @param length 전체 길이(틱)
     * @return 꺼 두었거나 지금은 할 수 없으면 null
     */
    Take roll(Player player, int length) {
        if (!enabled || player.getPersistentDataContainer().has(offKey) || player.getGameMode() == GameMode.SPECTATOR
                || player.isInsideVehicle() || player.isGliding() || takes.containsKey(player.getUniqueId())) {
            return null;
        }
        Take take = new Take(player, length);
        takes.put(player.getUniqueId(), take);
        return take;
    }

    /** 플레이어가 서 있는 곳. 시네마틱 중에는 카메라가 아니라 돌아올 자리다. */
    Location feet(Player player) {
        Take take = takes.get(player.getUniqueId());
        return take == null ? player.getLocation() : take.home();
    }

    /** from에서 way만큼 가는 길 중 벽에 막히지 않은 비율(0~1) */
    static double open(World world, Vector from, Vector way) {
        double length = way.length();
        if (length < 0.5) {
            return 1;
        }
        RayTraceResult wall = world.rayTraceBlocks(from.toLocation(world), way, length, FluidCollisionMode.NEVER, true);
        return wall == null ? 1 : Math.clamp((wall.getHitPosition().distance(from) - 0.4) / length, 0.1, 1);
    }

    private void tick() {
        for (Take take : List.copyOf(takes.values())) {
            if (take.isOver()) {
                finish(take.player);
            } else {
                take.tick();
            }
        }
    }

    private void finish(Player player) {
        Take take = takes.remove(player.getUniqueId());
        if (take != null) {
            take.close();
        }
    }

    void closeAll() {
        List.copyOf(takes.values()).forEach(take -> finish(take.player));
    }

    private Take watching(Player player) {
        Take take = takes.get(player.getUniqueId());
        return take == null || take.exit == null || switching ? null : take;
    }

    /** Shift를 누르면 관전이 풀린다. 궁극기를 쓸 때부터 누르고 있던 것은 무시한다. */
    @EventHandler
    public void onStopSpectating(PlayerStopSpectatingEntityEvent event) {
        Take take = watching(event.getPlayer());
        // 다른 이유로 게임 모드가 바뀌어 풀리는 것은 막지 않는다
        if (take != null && event.getPlayer().getGameMode() == GameMode.SPECTATOR) {
            take.skipped |= take.released;
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onStartSpectating(PlayerStartSpectatingEntityEvent event) {
        if (watching(event.getPlayer()) != null) {
            event.setCancelled(true);
        }
    }

    /** 다른 이유로 이동하게 되면 시네마틱을 끝내고 그곳으로 간다. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        Take take = watching(event.getPlayer());
        if (take == null) {
            return;
        }
        event.setCancelled(true);
        if (event.getCause() != TeleportCause.SPECTATE) {
            take.exit = new Exit(take.exit.mode(), take.exit.allowFlight(), take.exit.flying(), event.getTo().clone());
            take.skipped = true;
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onQuit(PlayerQuitEvent event) {
        finish(event.getPlayer());
    }

    /** 시네마틱 도중에 서버가 멈췄다면 여기서 되돌린다. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        String saved = player.getPersistentDataContainer().get(exitKey, PersistentDataType.STRING);
        if (saved == null) {
            return;
        }
        player.getPersistentDataContainer().remove(exitKey);
        Exit exit = Exit.load(saved);
        if (exit != null) {
            exit.apply(player);
        } else if (player.getGameMode() == GameMode.SPECTATOR) {
            player.setGameMode(plugin.getServer().getDefaultGameMode());
        }
    }
}

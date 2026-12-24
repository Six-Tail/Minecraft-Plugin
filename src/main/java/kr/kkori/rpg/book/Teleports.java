package kr.kkori.rpg.book;

import kr.kkori.rpg.Text;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Particle.DustOptions;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.LongSupplier;

/** 상대가 수락하면 그 곁으로 이동하는 순간이동 요청 */
public final class Teleports implements Listener {

    private static final String PREFIX = "<#C9A6FF>[순간이동] <white>";
    private static final DustOptions VIOLET = new DustOptions(Color.fromRGB(0xA66BFF), 1.1f);
    private static final DustOptions GOLD = new DustOptions(Color.fromRGB(0xFFD76A), 0.9f);
    /** 마법진을 그리는 간격(틱) */
    private static final int STEP = 2;

    /** 수락받은 뒤 마법진 위에서 기다리는 중 */
    private final class Cast implements Runnable {

        private final Player traveller;
        private final Player host;
        private final Location start;
        private final BukkitTask task;
        private int time;

        private Cast(Player traveller, Player host) {
            this.traveller = traveller;
            this.host = host;
            this.start = traveller.getLocation();
            this.task = plugin.getServer().getScheduler().runTaskTimer(plugin, this, 1, STEP);
        }

        @Override
        public void run() {
            Location now = traveller.getLocation();
            if (!host.isOnline() || host.isDead()) {
                stop("%s님에게 갈 수 없게 되어 취소했습니다.", host.getName());
            } else if (!now.getWorld().equals(start.getWorld()) || now.distanceSquared(start) > 0.3) {
                stop("움직여서 취소했습니다.");
            } else if (time >= settings.warmup() * 20) {
                finish(this);
            } else {
                drawCircle(start, time);
                drawCircle(host.getLocation(), time);
                if (time % 20 == 0) {
                    float pitch = 0.9f + time / 20 * 0.2f;
                    traveller.playSound(start, Sound.BLOCK_BEACON_AMBIENT, 1, pitch + 0.6f);
                    traveller.playSound(start, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1, pitch);
                }
                time += STEP;
            }
        }

        private void end() {
            task.cancel();
            casts.remove(traveller.getUniqueId(), this);
        }

        private void stop(String reason, Object... args) {
            end();
            Text.send(traveller, Text.FAIL + reason, args);
            traveller.playSound(traveller.getLocation(), Sound.BLOCK_FIRE_EXTINGUISH, 0.5f, 1.4f);
        }
    }

    private final Plugin plugin;
    private final TeleportSettings settings;
    private final Quiet quiet;
    private final LongSupplier clock;
    /** 요청받은 사람 → 요청한 사람 → 끝나는 시각 */
    private final Map<UUID, Map<UUID, Long>> requests = new HashMap<>();
    private final Map<UUID, Cast> casts = new HashMap<>();
    private final Map<UUID, Long> readyAt = new HashMap<>();
    private final Map<UUID, Long> fightEnd = new HashMap<>();

    /** @param clock 지금 시각 (밀리초) */
    public Teleports(Plugin plugin, TeleportSettings settings, Quiet quiet, LongSupplier clock) {
        this.plugin = plugin;
        this.settings = settings;
        this.quiet = quiet;
        this.clock = clock;
    }

    public void request(Player from, Player to) {
        if (from.equals(to)) {
            Text.send(from, Text.FAIL + "자신에게는 요청할 수 없습니다.");
        } else if (quiet.blocks(to, from)) {
            Text.send(from, Text.FAIL + "%s님은 지금 방해 금지 중입니다.", to.getName());
        } else if (isReady(from)) {
            requests.computeIfAbsent(to.getUniqueId(), id -> new HashMap<>())
                    .put(from.getUniqueId(), clock.getAsLong() + settings.request() * 1000L);
            Text.send(from, Text.OK + "%s님에게 순간이동을 요청했습니다.", to.getName());
            Text.send(to, PREFIX + "<#FFD76A>%1$s<white>님이 이곳으로 오고 싶어 합니다.  "
                            + "<click:run_command:'/순간이동 수락 %1$s'><#6BE585>[수락]</#6BE585></click> "
                            + "<click:run_command:'/순간이동 거절 %1$s'><#FF6B5E>[거절]</#FF6B5E></click> <#8A8A99>(%2$s초)",
                    from.getName(), settings.request());
            to.playSound(to.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1, 0.8f);
        }
    }

    /** 지금 이동해도 되는지. 안 되면 이유를 알린다. */
    private boolean isReady(Player player) {
        long now = clock.getAsLong();
        long fight = fightEnd.getOrDefault(player.getUniqueId(), 0L) - now;
        long wait = readyAt.getOrDefault(player.getUniqueId(), 0L) - now;
        if (casts.containsKey(player.getUniqueId())) {
            Text.send(player, Text.FAIL + "이미 이동하는 중입니다.");
        } else if (fight > 0) {
            Text.send(player, Text.FAIL + "싸우는 중에는 이동할 수 없습니다. <#8A8A99>(%s초)", Math.ceilDiv(fight, 1000L));
        } else if (wait > 0) {
            Text.send(player, Text.FAIL + "%s초 뒤에 다시 이동할 수 있습니다.", Math.ceilDiv(wait, 1000L));
        } else {
            return true;
        }
        return false;
    }

    /** 아직 답할 수 있는 요청을 보낸, 접속 중인 사람들 */
    List<Player> requesters(Player to) {
        Map<UUID, Long> received = requests.getOrDefault(to.getUniqueId(), new HashMap<>());
        received.values().removeIf(end -> end <= clock.getAsLong());
        return received.keySet().stream().map(plugin.getServer()::getPlayer).filter(Objects::nonNull).toList();
    }

    /** @param name 요청한 사람. 받은 요청이 하나뿐이면 null이어도 된다. */
    void answer(Player host, String name, boolean accept) {
        List<Player> found = requesters(host).stream()
                .filter(requester -> name == null || requester.getName().equalsIgnoreCase(name)).toList();
        if (found.size() != 1) {
            Text.send(host, Text.FAIL + (found.isEmpty() ? "받은 요청이 없거나 시간이 지났습니다."
                    : "요청이 여러 개입니다. 요청한 사람의 닉네임도 입력하세요."));
            return;
        }
        Player traveller = found.getFirst();
        requests.get(host.getUniqueId()).remove(traveller.getUniqueId());
        if (!accept) {
            Text.send(host, Text.OK + "%s님의 요청을 거절했습니다.", traveller.getName());
            Text.send(traveller, PREFIX + "%s님이 요청을 거절했습니다.", host.getName());
        } else if (!isReady(traveller)) {
            Text.send(host, Text.FAIL + "%s님이 지금은 이동할 수 없습니다.", traveller.getName());
        } else {
            Text.send(host, Text.OK + "%s님의 요청을 수락했습니다.", traveller.getName());
            Text.send(traveller, PREFIX + "%s님이 수락했습니다. %s초 동안 움직이지 마세요.", host.getName(), settings.warmup());
            casts.put(traveller.getUniqueId(), new Cast(traveller, host));
        }
    }

    private void finish(Cast cast) {
        Player traveller = cast.traveller;
        Location goal = cast.host.getLocation();
        if (!isSafe(goal)) {
            cast.stop("%s님이 공중이나 용암에 있어 취소했습니다.", cast.host.getName());
            return;
        }
        cast.end();
        traveller.leaveVehicle();
        traveller.teleportAsync(goal).thenAccept(moved -> {
            if (!moved) {
                Text.send(traveller, Text.FAIL + "지금은 이동할 수 없습니다.");
                return;
            }
            readyAt.put(traveller.getUniqueId(), clock.getAsLong() + settings.cooldown() * 1000L);
            for (Location at : List.of(cast.start, goal)) {
                at.getWorld().playSound(at, Sound.ENTITY_ENDERMAN_TELEPORT, 0.8f, 1.3f);
                at.getWorld().spawnParticle(Particle.REVERSE_PORTAL, at.clone().add(0, 1, 0), 60, 0.3, 0.6, 0.3, 0.08);
                at.getWorld().spawnParticle(Particle.END_ROD, at.clone().add(0, 1, 0), 15, 0.3, 0.6, 0.3, 0.05);
            }
            Text.send(cast.host, PREFIX + "%s님이 도착했습니다.", traveller.getName());
        });
    }

    /** 바로 아래에 딛고 설 땅이나 물이 있는지 */
    private static boolean isSafe(Location at) {
        Block block = at.getBlock();
        for (int down = 0; down <= 4; down++) {
            Material below = block.getRelative(BlockFace.DOWN, down).getType();
            if (below == Material.LAVA) {
                return false;
            }
            if (below.isSolid() || below == Material.WATER) {
                return true;
            }
        }
        return false;
    }

    /** 발밑에서 천천히 도는 마법진. 두 겹의 원 안에 별이 있다. */
    private static void drawCircle(Location center, int time) {
        double turn = time * 0.06;
        for (int i = 0; i < 24; i++) {
            double angle = turn + Math.PI * 2 * i / 24;
            dust(center, Math.cos(angle) * 1.4, Math.sin(angle) * 1.4, VIOLET);
        }
        for (int point = 0; point < 5; point++) { // 두 칸 건너 꼭짓점을 이으면 별이 된다
            double from = Math.PI * 2 * point / 5 - turn;
            double to = Math.PI * 2 * (point + 2) / 5 - turn;
            for (int i = 0; i < 7; i++) {
                double along = i / 7.0;
                dust(center, (Math.cos(from) * (1 - along) + Math.cos(to) * along) * 1.2,
                        (Math.sin(from) * (1 - along) + Math.sin(to) * along) * 1.2, GOLD);
            }
        }
        center.getWorld().spawnParticle(Particle.ENCHANT, center.clone().add(0, 1.6, 0), 8, 0.6, 0.4, 0.6, 0.6);
    }

    private static void dust(Location center, double x, double z, DustOptions color) {
        center.getWorld().spawnParticle(Particle.DUST, center.clone().add(x, 0.08, z), 1, 0, 0, 0, 0, color);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        long end = clock.getAsLong() + settings.combat() * 1000L;
        boolean fight = event.getDamageSource().getCausingEntity() instanceof LivingEntity;
        if (event.getEntity() instanceof Player victim) {
            Cast cast = casts.get(victim.getUniqueId());
            if (cast != null) {
                cast.stop("다쳐서 취소했습니다.");
            }
            if (fight) {
                fightEnd.put(victim.getUniqueId(), end);
            }
        }
        if (event.getDamageSource().getCausingEntity() instanceof Player attacker && event.getEntity() instanceof LivingEntity) {
            fightEnd.put(attacker.getUniqueId(), end);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        requests.remove(id);
        requests.values().forEach(received -> received.remove(id));
        fightEnd.remove(id);
        Cast cast = casts.get(id);
        if (cast != null) {
            cast.end();
        }
    }
}

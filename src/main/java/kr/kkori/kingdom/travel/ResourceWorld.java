package kr.kkori.kingdom.travel;

import kr.kkori.kingdom.SaveFile;
import kr.kkori.kingdom.Text;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.GameRule;
import org.bukkit.GameRules;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.stream.Stream;

/** 마음껏 캐고 베는 월드. 정해진 날이 지나면 아무도 없을 때 지우고 새로 만들어, 사는 땅의 풍경을 지킨다. */
public final class ResourceWorld implements Listener {

    private static final NamespacedKey KEY = new NamespacedKey("kingdom", "resource");
    private static final long CHECK_TICKS = 5 * 60 * 20;
    private static final int TRIES = 12;
    private static final Set<Material> BURNING = EnumSet.of(Material.MAGMA_BLOCK, Material.CACTUS, Material.CAMPFIRE, Material.SOUL_CAMPFIRE,
            Material.POWDER_SNOW);

    /** 사는 월드에서 바꾸면 자원 월드에도 똑같이 적용할 규칙 */
    private static final List<GameRule<?>> SHARED_RULES = List.of(GameRules.KEEP_INVENTORY, GameRules.MOB_GRIEFING,
            GameRules.SPAWN_MOBS, GameRules.SPAWN_PHANTOMS, GameRules.FALL_DAMAGE);

    private final Plugin plugin;
    private final Places places;
    private final SaveFile file;
    private final Consumer<World> onCreate;
    private final long resetMillis;
    private final int size;
    /** 들어갔던 자원 월드. 그사이 새로 만들어졌으면 예전 자리는 땅속일 수 있다. */
    private final NamespacedKey visitKey;
    private World world;

    /** @param onCreate 월드를 불러오거나 새로 만들 때마다 부른다 */
    public ResourceWorld(Plugin plugin, ConfigurationSection config, Places places, SaveFile file, Consumer<World> onCreate) {
        this.plugin = plugin;
        this.places = places;
        this.file = file;
        this.onCreate = onCreate;
        this.resetMillis = TimeUnit.DAYS.toMillis(Math.max(0, config.getInt("resource-world.reset-days")));
        this.size = Math.max(500, config.getInt("resource-world.size"));
        this.visitKey = new NamespacedKey(plugin, "resource_visit");
    }

    public void start() {
        open();
        if (isDue()) {
            renew();
        }
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::check, CHECK_TICKS, CHECK_TICKS);
    }

    private void open() {
        boolean created = places.resourceCreated() == 0;
        world = new WorldCreator(KEY).seed(ThreadLocalRandom.current().nextLong()).createWorld(); // 이미 있으면 그대로 불러온다
        if (created) {
            places.setResourceCreated(System.currentTimeMillis());
            file.changed();
        }
        world.getWorldBorder().setCenter(0, 0);
        world.getWorldBorder().setSize(size);
        World main = Bukkit.getWorlds().getFirst();
        world.setDifficulty(main.getDifficulty());
        for (GameRule<?> rule : SHARED_RULES) {
            copy(rule, main);
        }
        onCreate.accept(world);
    }

    private <T> void copy(GameRule<T> rule, World main) {
        T value = main.getGameRuleValue(rule);
        if (value != null && !value.equals(world.getGameRuleValue(rule))) {
            world.setGameRule(rule, value);
        }
    }

    boolean contains(Player player) {
        return world.equals(player.getWorld());
    }

    private boolean isDue() {
        return resetMillis > 0 && System.currentTimeMillis() >= places.resourceCreated() + resetMillis;
    }

    /** 다음에 새로 만들 때까지 남은 날. 만들지 않으면 -1 */
    long daysLeft() {
        long left = places.resourceCreated() + resetMillis - System.currentTimeMillis();
        return resetMillis == 0 ? -1 : Math.max(0, (long) Math.ceil((double) left / TimeUnit.DAYS.toMillis(1)));
    }

    private void check() {
        if (!isDue()) {
            return;
        }
        List<Player> inside = world.getPlayers();
        if (inside.isEmpty()) {
            renew();
        } else {
            inside.forEach(player -> Text.send(player, Text.INFO + "자원 월드를 새로 만들 때가 되었습니다. 모두 나가면 새로 만듭니다.  /자원"));
        }
    }

    /**
     * 월드를 지우고 새로 만든다.
     *
     * @return 안에 사람이 있거나 지우지 못했으면 false
     */
    public boolean renew() {
        if (!world.getPlayers().isEmpty()) {
            return false;
        }
        Path folder = world.getWorldPath();
        if (!Bukkit.unloadWorld(world, false)) {
            plugin.getLogger().warning("자원 월드를 닫지 못해 새로 만들지 않았습니다.");
            return false;
        }
        try {
            delete(folder);
            places.setResourceCreated(0);
        } catch (IOException | UncheckedIOException e) {
            plugin.getLogger().log(Level.SEVERE, "자원 월드를 지우지 못했습니다. 예전 월드를 다시 엽니다.", e);
        }
        boolean renewed = places.resourceCreated() == 0;
        open();
        if (renewed) {
            plugin.getLogger().info("자원 월드를 새로 만들었습니다.");
            Text.broadcast(Text.INFO + "자원 월드가 새로 만들어졌습니다!  <#FFD76A>/자원");
        }
        return renewed;
    }

    /** 이 플러그인이 만든 월드의 폴더만 지운다. */
    private static void delete(Path folder) throws IOException {
        if (!folder.endsWith(Path.of(KEY.getNamespace(), KEY.getKey()))) {
            throw new IOException("자원 월드의 폴더가 아닙니다: " + folder);
        }
        try (Stream<Path> files = Files.walk(folder)) {
            for (Path path : files.sorted(Comparator.reverseOrder()).toList()) {
                Files.delete(path);
            }
        }
    }

    /** 설 수 있는 아무 땅. 모두 다른 곳에서 시작해 한곳만 파헤쳐지지 않는다. 찾지 못하면 null */
    CompletableFuture<Location> randomSpot() {
        return randomSpot(TRIES);
    }

    private CompletableFuture<Location> randomSpot(int tries) {
        if (tries == 0) {
            return CompletableFuture.completedFuture(null);
        }
        int reach = size / 2 - 32;
        int x = ThreadLocalRandom.current().nextInt(-reach, reach);
        int z = ThreadLocalRandom.current().nextInt(-reach, reach);
        World target = world;
        return target.getChunkAtAsync(x >> 4, z >> 4).thenCompose(chunk -> {
            Location spot = stand(chunk, x & 15, z & 15);
            return spot == null ? randomSpot(tries - 1) : CompletableFuture.completedFuture(spot);
        });
    }

    private static Location stand(Chunk chunk, int x, int z) {
        World world = chunk.getWorld();
        Block ground = world.getHighestBlockAt((chunk.getX() << 4) + x, (chunk.getZ() << 4) + z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
        Material type = ground.getType();
        if (!type.isSolid() || BURNING.contains(type) || Tag.LEAVES.isTagged(type)
                || !ground.getRelative(0, 1, 0).isPassable() || !ground.getRelative(0, 2, 0).isPassable()
                || ground.getRelative(0, 1, 0).isLiquid()) {
            return null;
        }
        return ground.getLocation().add(0.5, 1, 0.5);
    }

    void entered(Player player) {
        player.getPersistentDataContainer().set(visitKey, PersistentDataType.STRING, world.getUID().toString());
    }

    /** 자원 월드에서 나간 사이 월드가 새로 만들어졌으면 안전한 곳으로 옮긴다. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (contains(player) && !world.getUID().toString().equals(player.getPersistentDataContainer().get(visitKey, PersistentDataType.STRING))) {
            player.teleport(Bukkit.getWorlds().getFirst().getSpawnLocation());
            Text.send(player, Text.INFO + "자원 월드가 새로 만들어져 시작 지점으로 옮겼습니다.");
        }
    }

    /** 자원 월드의 차원문은 사는 땅의 엉뚱한 곳으로 이어지므로 막는다. */
    @EventHandler(ignoreCancelled = true)
    public void onPortal(PlayerPortalEvent event) {
        if (world.equals(event.getFrom().getWorld())) {
            event.setCancelled(true);
            event.getPlayer().sendActionBar(Text.of("<#FFC9C4>자원 월드에서는 차원문을 쓸 수 없습니다. 돌아가려면 /자원"));
        }
    }
}

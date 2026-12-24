package kr.kkori.rpg.book;

import kr.kkori.rpg.mob.MobLevels;
import kr.kkori.rpg.party.Parties;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.map.MapCanvas;
import org.bukkit.map.MapCursor;
import org.bukkit.map.MapCursorCollection;
import org.bukkit.map.MapPalette;
import org.bukkit.map.MapRenderer;
import org.bukkit.map.MapView;
import org.bukkit.map.MinecraftFont;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 마법 책의 지도. 늘 자신이 가운데에 있고, 파티원과 시작 지점과 죽은 곳을 함께 보여 준다. */
@SuppressWarnings("deprecation") // 지도에 글자를 쓰는 방법이 이것뿐임
public final class WorldMap extends MapRenderer {

    private static final int SIZE = 128;
    /** 지도의 한 칸이 나타내는 블록 수 */
    private static final int SCALE = 2;
    /** 청크 하나의 너비 (지도 칸) */
    private static final int TILE = 16 / SCALE;
    private static final int KEPT_TILES = 4096;
    /** 한 번에 새로 그리는 청크 수 */
    private static final int BUDGET = 40;
    /** 이만큼(틱) 지난 청크는 다시 그린다 */
    private static final int STALE = 600;
    private static final int PERIOD = 10;
    /** 표시가 테두리에 걸리지 않는 끝. 지도 칸의 절반 단위라 블록 수와 같다. */
    private static final int EDGE = 114;
    private static final int LABEL_TOP = 111;
    private static final int BORDER = 5;

    private record Tile(byte[] colors, int drawnAt) {
    }

    private record Offset(int x, int z) {
    }

    /** 가운데에서 가까운 순서 */
    private static final List<Offset> AROUND = around(SIZE / TILE / 2, SIZE / TILE / 2);
    /** 창에 그리는 지도의 크기 */
    public static final int WIDTH = 160;
    public static final int HEIGHT = 86;
    private static final List<Offset> WINDOW = around(WIDTH / TILE / 2 + 1, HEIGHT / TILE / 2 + 1);

    public enum MarkType { SPAWN, DEATH, MATE, SELF }

    /** 창의 지도에 놓는 표시. x와 y는 왼쪽 위에서 잰 칸이고, 지도 밖이면 그 방향의 끝이다. */
    public record Mark(MarkType type, int x, int y, String name, int distance) {
    }

    private final Plugin plugin;
    private final MagicBook book;
    private final Parties parties;
    private final MobLevels levels;
    private final NamespacedKey idKey;
    private final Map<UUID, Map<Long, Tile>> worlds = new HashMap<>();
    private final Map<Integer, Byte> palette = new HashMap<>();
    private byte[] parchment;
    private MapView view;

    public WorldMap(Plugin plugin, MagicBook book, Parties parties, MobLevels levels) {
        super(true); // 사람마다 다르게 그린다
        this.plugin = plugin;
        this.book = book;
        this.parties = parties;
        this.levels = levels;
        this.idKey = new NamespacedKey(plugin, "book_map");
    }

    private static List<Offset> around(int radiusX, int radiusZ) {
        List<Offset> offsets = new ArrayList<>();
        for (int x = -radiusX; x <= radiusX; x++) {
            for (int z = -radiusZ; z <= radiusZ; z++) {
                offsets.add(new Offset(x, z));
            }
        }
        offsets.sort(Comparator.comparingInt(offset -> offset.x * offset.x + offset.z * offset.z));
        return List.copyOf(offsets);
    }

    public void start() {
        plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
            for (Player player : plugin.getServer().getOnlinePlayers()) {
                if (book.isMap(player.getInventory().getItemInMainHand()) || book.isMap(player.getInventory().getItemInOffHand())) {
                    update(player);
                }
            }
        }, PERIOD, PERIOD);
    }

    private void update(Player player) {
        explore(player.getLocation(), AROUND, BUDGET);
        player.sendMap(view());
    }

    /** 손에 든 책을 지도로 펼친다. @return 책을 들고 있지 않으면 false */
    public boolean open(Player player) {
        EquipmentSlot hand = book.hand(player);
        if (hand == null) {
            return false;
        }
        book.unfold(player, hand, view().getId());
        update(player);
        player.playSound(player.getLocation(), Sound.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, 1, 1);
        return true;
    }

    /** 창에 그릴 지도의 색. 자신이 가운데에 있고 왼쪽 위부터 한 줄씩이다. */
    public int[] picture(Player player) {
        Location at = player.getLocation();
        explore(at, WINDOW, WINDOW.size());
        int left = Math.floorDiv(at.getBlockX(), SCALE) - WIDTH / 2;
        int top = Math.floorDiv(at.getBlockZ(), SCALE) - HEIGHT / 2;
        Map<Long, Tile> tiles = worlds.getOrDefault(at.getWorld().getUID(), Map.of());
        int[] picture = new int[WIDTH * HEIGHT];
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = 0; x < WIDTH; x++) {
                Tile tile = tiles.get(key(Math.floorDiv(left + x, TILE), Math.floorDiv(top + y, TILE)));
                byte color = tile == null ? 0 : tile.colors[Math.floorMod(top + y, TILE) * TILE + Math.floorMod(left + x, TILE)];
                picture[y * WIDTH + x] = MapPalette.getColor(color == 0 ? paper(x, y) : color).getRGB() & 0xFFFFFF;
            }
        }
        return picture;
    }

    /** 자신이 맨 뒤에 온다. */
    public List<Mark> marks(Player player) {
        List<Mark> marks = new ArrayList<>();
        Location spawn = plugin.getServer().getWorlds().getFirst().getSpawnLocation();
        addMark(marks, player, MarkType.SPAWN, spawn, "시작 지점");
        Location death = player.getLastDeathLocation();
        if (death != null) {
            addMark(marks, player, MarkType.DEATH, death, "죽은 곳");
        }
        for (Player mate : parties.mates(player)) {
            addMark(marks, player, MarkType.MATE, mate.getLocation(), mate.getName());
        }
        addMark(marks, player, MarkType.SELF, player.getLocation(), player.getName());
        return marks;
    }

    private static void addMark(List<Mark> marks, Player player, MarkType type, Location at, String name) {
        Location center = player.getLocation();
        if (!player.getWorld().equals(at.getWorld())) {
            return;
        }
        int x = WIDTH / 2 + Math.floorDiv(at.getBlockX(), SCALE) - Math.floorDiv(center.getBlockX(), SCALE);
        int y = HEIGHT / 2 + Math.floorDiv(at.getBlockZ(), SCALE) - Math.floorDiv(center.getBlockZ(), SCALE);
        int distance = (int) Math.round(Math.hypot(at.getX() - center.getX(), at.getZ() - center.getZ()));
        marks.add(new Mark(type, Math.clamp(x, BORDER, WIDTH - 1 - BORDER), Math.clamp(y, BORDER, HEIGHT - 1 - BORDER), name, distance));
    }

    /** 레벨과 좌표 */
    public String place(Player player) {
        Location at = player.getLocation();
        int level = levels.levelAt(at);
        return (level > 0 ? "Lv." + level + "  " : "") + at.getBlockX() + ", " + at.getBlockZ();
    }

    /** 지도 번호를 월드에 적어 두고 서버를 다시 켜도 같은 것을 쓴다. */
    private MapView view() {
        if (view == null) {
            World world = plugin.getServer().getWorlds().getFirst();
            PersistentDataContainer data = world.getPersistentDataContainer();
            Integer id = data.get(idKey, PersistentDataType.INTEGER);
            view = id == null ? null : Bukkit.getMap(id);
            if (view == null) {
                view = Bukkit.createMap(world);
                data.set(idKey, PersistentDataType.INTEGER, view.getId());
            }
            List.copyOf(view.getRenderers()).forEach(view::removeRenderer);
            view.addRenderer(this);
            view.setTrackingPosition(false);
        }
        return view;
    }

    /** 둘레의 청크 가운데 아직 그리지 않았거나 오래된 것을 가까운 순서로 그린다. 불러오지 않은 청크는 건너뛴다. */
    private void explore(Location center, List<Offset> area, int budget) {
        World world = center.getWorld();
        if (world.hasCeiling()) {
            return; // 네더는 위에서 보면 천장뿐이다
        }
        Map<Long, Tile> tiles = worlds.computeIfAbsent(world.getUID(), id -> new LinkedHashMap<>(256, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<Long, Tile> eldest) {
                return size() > KEPT_TILES;
            }
        });
        int now = plugin.getServer().getCurrentTick();
        int left = budget;
        for (Offset offset : area) {
            int x = (center.getBlockX() >> 4) + offset.x;
            int z = (center.getBlockZ() >> 4) + offset.z;
            Tile tile = tiles.get(key(x, z));
            if ((tile == null || now - tile.drawnAt > STALE) && world.isChunkLoaded(x, z)) {
                tiles.put(key(x, z), new Tile(draw(world, x, z), now));
                if (--left == 0) {
                    return;
                }
            }
        }
    }

    private static long key(int chunkX, int chunkZ) {
        return (long) chunkX << 32 | chunkZ & 0xFFFFFFFFL;
    }

    private byte[] draw(World world, int chunkX, int chunkZ) {
        byte[] colors = new byte[TILE * TILE];
        boolean northLoaded = world.isChunkLoaded(chunkX, chunkZ - 1);
        for (int column = 0; column < TILE; column++) {
            int x = chunkX * 16 + column * SCALE;
            int north = northLoaded ? world.getHighestBlockYAt(x, chunkZ * 16 - SCALE, HeightMap.WORLD_SURFACE) : Integer.MIN_VALUE;
            for (int row = 0; row < TILE; row++) {
                Block top = world.getHighestBlockAt(x, chunkZ * 16 + row * SCALE, HeightMap.WORLD_SURFACE);
                int height = top.getY();
                colors[row * TILE + column] = color(top, north == Integer.MIN_VALUE ? 0 : height - north);
                north = height;
            }
        }
        return colors;
    }

    /** @param slope 북쪽보다 얼마나 높은지. 높으면 밝고 낮으면 어둡다. */
    private byte color(Block top, int slope) {
        Block block = top;
        int rgb = block.getBlockData().getMapColor().asRGB();
        for (int i = 0; rgb == 0 && i < 8; i++) { // 유리처럼 지도에 나오지 않는 블록은 그 아래를 본다
            block = block.getRelative(BlockFace.DOWN);
            rgb = block.getBlockData().getMapColor().asRGB();
        }
        if (rgb == 0) {
            return 0;
        }
        if (block.getType() == Material.WATER) {
            int depth = 0;
            while (depth < 10 && !block.getRelative(BlockFace.DOWN, depth + 1).isSolid()) {
                depth++;
            }
            return shade(rgb, depth < 2 ? 255 : depth < 6 ? 220 : 180);
        }
        return shade(rgb, slope > 0 ? 255 : slope < 0 ? 180 : 220);
    }

    /** 지도에 쓸 수 있는 색 가운데 가장 가까운 것 */
    private byte shade(int rgb, int brightness) {
        return palette.computeIfAbsent(rgb << 8 | brightness, key -> MapPalette.matchColor(new Color(
                (rgb >> 16 & 0xFF) * brightness / 255, (rgb >> 8 & 0xFF) * brightness / 255, (rgb & 0xFF) * brightness / 255)));
    }

    @Override
    public void render(MapView map, MapCanvas canvas, Player player) {
        Location at = player.getLocation();
        int centerX = Math.floorDiv(at.getBlockX(), SCALE);
        int centerZ = Math.floorDiv(at.getBlockZ(), SCALE);
        Map<Long, Tile> tiles = worlds.getOrDefault(at.getWorld().getUID(), Map.of());
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                canvas.setPixel(x, y, parchment()[y * SIZE + x]);
            }
        }
        for (Offset offset : AROUND) {
            int chunkX = Math.floorDiv(centerX, TILE) + offset.x;
            int chunkZ = Math.floorDiv(centerZ, TILE) + offset.z;
            Tile tile = tiles.get(key(chunkX, chunkZ));
            if (tile != null) {
                paste(canvas, tile, chunkX * TILE - centerX + SIZE / 2, chunkZ * TILE - centerZ + SIZE / 2);
            }
        }
        write(canvas, "N", 6);
        write(canvas, place(player), LABEL_TOP + 3);
        canvas.setCursors(cursors(player, centerX * SCALE, centerZ * SCALE));
    }

    private static void paste(MapCanvas canvas, Tile tile, int left, int top) {
        for (int i = 0; i < tile.colors.length; i++) {
            int x = left + i % TILE;
            int y = top + i / TILE;
            if (tile.colors[i] != 0 && x >= BORDER && y >= BORDER && x < SIZE - BORDER && y < LABEL_TOP) {
                canvas.setPixel(x, y, tile.colors[i]);
            }
        }
    }

    /** 아직 모르는 곳에 보이는 양피지와 테두리 */
    private byte[] parchment() {
        if (parchment == null) {
            byte dark = shade(0x4A2F1B, 255);
            byte gold = shade(0xD9A441, 255);
            parchment = new byte[SIZE * SIZE];
            for (int y = 0; y < SIZE; y++) {
                for (int x = 0; x < SIZE; x++) {
                    int edge = Math.min(Math.min(x, SIZE - 1 - x), Math.min(y, SIZE - 1 - y));
                    parchment[y * SIZE + x] = edge == 2 ? gold : edge < BORDER || y >= LABEL_TOP - 1 && y < LABEL_TOP ? dark
                            : paper(x, y);
                }
            }
        }
        return parchment;
    }

    /** 얼룩진 양피지 */
    private byte paper(int x, int y) {
        double grain = Math.sin(x * 0.13 + Math.sin(y * 0.11) * 2) + Math.sin(y * 0.17 + x * 0.05);
        return shade(0xF7E9A3, grain > 0.7 ? 255 : grain > -0.8 ? 220 : 200);
    }

    /** 가운데에 맞춰 글자를 쓴다. */
    private void write(MapCanvas canvas, String text, int y) {
        int x = (SIZE - MinecraftFont.Font.getWidth(text)) / 2;
        canvas.drawText(x, y, MinecraftFont.Font, "§" + shade(0x4A2F1B, 255) + ";" + text);
    }

    private MapCursorCollection cursors(Player player, int centerX, int centerZ) {
        MapCursorCollection cursors = new MapCursorCollection();
        World world = player.getWorld();
        World home = plugin.getServer().getWorlds().getFirst();
        if (world.equals(home)) {
            cursors.addCursor(cursor(home.getSpawnLocation(), centerX, centerZ, MapCursor.Type.BANNER_YELLOW, "시작 지점"));
        }
        Location death = player.getLastDeathLocation();
        if (death != null && world.equals(death.getWorld())) {
            cursors.addCursor(cursor(death, centerX, centerZ, MapCursor.Type.RED_X, "죽은 곳"));
        }
        for (Player mate : parties.mates(player)) {
            if (mate.getWorld().equals(world)) {
                cursors.addCursor(cursor(mate.getLocation(), centerX, centerZ, MapCursor.Type.BLUE_MARKER, mate.getName()));
            }
        }
        cursors.addCursor(cursor(player.getLocation(), centerX, centerZ, MapCursor.Type.PLAYER, null));
        return cursors;
    }

    /** 지도 밖에 있으면 그 방향의 끝에 표시한다. */
    private static MapCursor cursor(Location at, int centerX, int centerZ, MapCursor.Type type, String name) {
        // 커서의 좌표는 지도 칸의 절반 단위라 블록 수와 같다
        byte x = (byte) Math.clamp(at.getBlockX() - centerX, -EDGE, EDGE);
        byte y = (byte) Math.clamp(at.getBlockZ() - centerZ, -EDGE, EDGE - 32);
        byte direction = (byte) (type == MapCursor.Type.PLAYER ? Math.round(at.getYaw() * 16 / 360) & 15 : 8);
        return new MapCursor(x, y, direction, type, true, name == null ? null : Component.text(name));
    }
}

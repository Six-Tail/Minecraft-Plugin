package kr.kkori.rpg.activity;

import org.bukkit.Chunk;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockFormEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.world.StructureGrowEvent;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.Arrays;
import java.util.List;

/**
 * 자연적으로 생기지 않은 블록의 위치를 청크에 저장한다.
 * 블록을 놓고 다시 캐거나 돌 생성기를 돌려 경험치를 얻는 것을 막는다.
 */
public final class PlacedBlocks implements Listener {

    private final NamespacedKey key;
    private final ActivityExp activity;

    public PlacedBlocks(Plugin plugin, ActivityExp activity) {
        this.key = new NamespacedKey(plugin, "placed_blocks");
        this.activity = activity;
    }

    /** @return 기록돼 있던 블록이면 true */
    public boolean remove(Block block) {
        int[] positions = read(block.getChunk());
        int index = Arrays.binarySearch(positions, pack(block));
        if (index < 0) {
            return false;
        }
        int[] changed = new int[positions.length - 1];
        System.arraycopy(positions, 0, changed, 0, index);
        System.arraycopy(positions, index + 1, changed, index, changed.length - index);
        write(block.getChunk(), changed);
        return true;
    }

    private void add(Block block) {
        int[] positions = read(block.getChunk());
        int index = Arrays.binarySearch(positions, pack(block));
        if (index >= 0) {
            return;
        }
        int insertAt = -index - 1;
        int[] changed = new int[positions.length + 1];
        System.arraycopy(positions, 0, changed, 0, insertAt);
        changed[insertAt] = pack(block);
        System.arraycopy(positions, insertAt, changed, insertAt + 1, positions.length - insertAt);
        write(block.getChunk(), changed);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (activity.mustBeNatural(event.getBlockPlaced().getType())) {
            add(event.getBlockPlaced());
        }
    }

    /** 물과 용암으로 만든 돌 */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onForm(BlockFormEvent event) {
        if (activity.mustBeNatural(event.getNewState().getType())) {
            add(event.getBlock());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onGrow(StructureGrowEvent event) {
        for (BlockState state : event.getBlocks()) {
            remove(state.getBlock());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onExtend(BlockPistonExtendEvent event) {
        move(event.getBlocks(), event.getDirection());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onRetract(BlockPistonRetractEvent event) {
        move(event.getBlocks(), event.getDirection());
    }

    private void move(List<Block> blocks, BlockFace direction) {
        List<Block> marked = blocks.stream().filter(this::remove).toList();
        marked.forEach(block -> add(block.getRelative(direction)));
    }

    /** 항상 정렬된 상태로 저장한다. */
    private int[] read(Chunk chunk) {
        return chunk.getPersistentDataContainer().getOrDefault(key, PersistentDataType.INTEGER_ARRAY, new int[0]);
    }

    private void write(Chunk chunk, int[] positions) {
        PersistentDataContainer data = chunk.getPersistentDataContainer();
        if (positions.length == 0) {
            data.remove(key);
        } else {
            data.set(key, PersistentDataType.INTEGER_ARRAY, positions);
        }
    }

    /** 청크 안의 위치: y, z(4비트), x(4비트) */
    private static int pack(Block block) {
        return block.getY() << 8 | (block.getZ() & 15) << 4 | block.getX() & 15;
    }
}

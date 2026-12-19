package kr.kkori.kingdom.market;

import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** 플레이어의 보관함에서 같은 물건을 세고, 빼고, 넣는다. 갑옷 칸과 왼손은 건드리지 않는다. */
final class Bag {

    private Bag() {
    }

    static int count(Player player, ItemStack one) {
        int count = 0;
        for (ItemStack item : player.getInventory().getStorageContents()) {
            if (one.isSimilar(item)) {
                count += item.getAmount();
            }
        }
        return count;
    }

    /** 더 들어갈 수 있는 개수 */
    static int room(Player player, ItemStack one) {
        int room = 0;
        for (ItemStack item : player.getInventory().getStorageContents()) {
            if (item == null || item.isEmpty()) {
                room += one.getMaxStackSize();
            } else if (one.isSimilar(item)) {
                room += Math.max(0, one.getMaxStackSize() - item.getAmount());
            }
        }
        return room;
    }

    /** amount개를 뺀다. 먼저 {@link #count}로 충분한지 확인해야 한다. */
    static void remove(Player player, ItemStack one, int amount) {
        ItemStack[] contents = player.getInventory().getStorageContents();
        int left = amount;
        for (int slot = 0; slot < contents.length && left > 0; slot++) {
            ItemStack item = contents[slot];
            if (one.isSimilar(item)) {
                int taken = Math.min(left, item.getAmount());
                left -= taken;
                player.getInventory().setItem(slot, item.getAmount() > taken ? item.asQuantity(item.getAmount() - taken) : null);
            }
        }
    }

    /** amount개를 넣는다. 먼저 {@link #room}으로 자리를 확인해야 한다. */
    static void add(Player player, ItemStack one, int amount) {
        for (int left = amount; left > 0; left -= one.getMaxStackSize()) {
            player.getInventory().addItem(one.asQuantity(Math.min(left, one.getMaxStackSize())));
        }
    }
}

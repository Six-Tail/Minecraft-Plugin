package kr.kkori.kingdom.need;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

/** 보관함의 재료를 꺼내 낸다. 이름을 붙이거나 마법을 건 아이템은 건드리지 않는다. */
public final class Hand {

    public interface Receiver {

        /** @return 받은 개수. 나머지는 플레이어에게 남는다. */
        int receive(Material item, int amount);
    }

    private Hand() {
    }

    /**
     * @param limit 한 번에 낼 최대 개수
     * @return 낸 개수
     */
    public static int give(Player player, Need need, int limit, Receiver receiver) {
        int given = 0;
        PlayerInventory inventory = player.getInventory();
        ItemStack[] contents = inventory.getStorageContents();
        for (int slot = 0; slot < contents.length && given < limit; slot++) {
            ItemStack item = contents[slot];
            if (isPlain(item) && need.items().contains(item.getType())) {
                int accepted = receiver.receive(item.getType(), Math.min(item.getAmount(), limit - given));
                if (accepted > 0) {
                    given += accepted;
                    int left = item.getAmount() - accepted;
                    inventory.setItem(slot, left > 0 ? item.asQuantity(left) : null);
                }
            }
        }
        return given;
    }

    public static boolean isPlain(ItemStack item) {
        return item != null && !item.isEmpty() && item.isSimilar(new ItemStack(item.getType()));
    }
}

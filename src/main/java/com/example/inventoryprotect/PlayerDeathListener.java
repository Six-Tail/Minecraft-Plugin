package com.example.inventoryprotect;

import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;

public class PlayerDeathListener implements Listener {
    @Deprecated
    private static final String PROTECTION_ITEM_NAME = ChatColor.GREEN + "인벤토리 보호권";

    @Deprecated
    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent event) {
        // 이미 인벤토리가 유지되는 경우(keepInventory 게임 규칙 등)에는 보호권을 사용하지 않음
        if (event.getKeepInventory()) {
            return;
        }

        Player player = event.getEntity();
        if (!useProtectionItem(player.getInventory())) {
            return; // 보호권이 없을 때 기본 동작 (아이템 드롭)
        }

        // 인벤토리 보호
        event.setKeepInventory(true);
        event.getDrops().clear();

        int remaining = countProtectionItems(player.getInventory());
        player.sendMessage(ChatColor.AQUA + "인벤토리 보호권을 사용했습니다. 남은 보호권: " + remaining);
        if (remaining > 0) {
            player.sendMessage(ChatColor.GOLD + "인벤토리 보호권을 사용하여 사망 전 인벤토리로 복구되었습니다.");
        } else {
            player.sendMessage(ChatColor.RED + "남은 인벤토리 보호권이 없습니다. 주의해 주세요!");
        }
    }

    // 보호권을 한 장만 사용 (왼손 포함). 사용했으면 true
    @Deprecated
    private boolean useProtectionItem(PlayerInventory inventory) {
        ItemStack[] items = inventory.getContents();
        for (int slot = 0; slot < items.length; slot++) {
            ItemStack item = items[slot];
            if (!isProtectionItem(item)) {
                continue;
            }

            if (item.getAmount() > 1) {
                item.setAmount(item.getAmount() - 1);
                inventory.setItem(slot, item);
            } else {
                // inventory.remove(item)은 같은 아이템을 모두 지우고 왼손은 건너뛰므로 해당 칸만 비움
                inventory.setItem(slot, null);
            }
            return true;
        }
        return false;
    }

    @Deprecated
    private int countProtectionItems(PlayerInventory inventory) {
        int count = 0;
        for (ItemStack item : inventory.getContents()) {
            if (isProtectionItem(item)) {
                count += item.getAmount();
            }
        }
        return count;
    }

    @Deprecated
    private boolean isProtectionItem(ItemStack item) {
        if (item == null || item.getType() != Material.PAPER) {
            return false;
        }
        ItemMeta meta = item.getItemMeta();
        return meta != null && PROTECTION_ITEM_NAME.equals(meta.getDisplayName());
    }
}

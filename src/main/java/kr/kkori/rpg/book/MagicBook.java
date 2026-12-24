package kr.kkori.rpg.book;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.MapId;
import kr.kkori.rpg.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.List;

/** 마법 책 아이템. 지도 번호를 붙이면 게임이 책 대신 두 손으로 펼친 지도를 그린다. */
@SuppressWarnings("UnstableApiUsage") // 지도 번호를 붙이는 API가 아직 실험 단계
public final class MagicBook {

    private final NamespacedKey key;
    private final boolean images;

    public MagicBook(Plugin plugin, boolean images) {
        this.key = new NamespacedKey(plugin, "magic_book");
        this.images = images;
    }

    public ItemStack create() {
        // 만회 나침반은 우클릭해도 아무 일이 없고, 다른 아이템의 재료로도 쓰이지 않는다
        ItemStack item = new ItemStack(Material.RECOVERY_COMPASS);
        item.editMeta(meta -> {
            meta.getPersistentDataContainer().set(key, PersistentDataType.BOOLEAN, false);
            meta.itemName(Text.of("<#C9A6FF>마법 책"));
            meta.lore(List.of(
                    Text.item("<#8A8A99>멀리 있는 친구와 이어 주는 책"),
                    Component.empty(),
                    Text.item("<#6EC6FF>▶ 들고 우클릭하여 펼치기")));
            meta.setMaxStackSize(1);
            if (images) {
                meta.setItemModel(new NamespacedKey("kkori", "book/closed"));
            }
        });
        return item;
    }

    public boolean isBook(ItemStack item) {
        return item != null && item.getType() == Material.RECOVERY_COMPASS && item.getPersistentDataContainer().has(key);
    }

    /** 지도를 펼쳐 놓은 책인지 */
    boolean isMap(ItemStack item) {
        return isBook(item) && item.getPersistentDataContainer().getOrDefault(key, PersistentDataType.BOOLEAN, false);
    }

    /** @return 책을 든 손. 들고 있지 않으면 null */
    EquipmentSlot hand(Player player) {
        for (EquipmentSlot hand : new EquipmentSlot[]{EquipmentSlot.HAND, EquipmentSlot.OFF_HAND}) {
            if (isBook(player.getInventory().getItem(hand))) {
                return hand;
            }
        }
        return null;
    }

    void unfold(Player player, EquipmentSlot hand, int mapId) {
        ItemStack item = player.getInventory().getItem(hand);
        item.editPersistentDataContainer(data -> data.set(key, PersistentDataType.BOOLEAN, true));
        item.setData(DataComponentTypes.MAP_ID, MapId.mapId(mapId));
        player.getInventory().setItem(hand, item);
    }

    void fold(Player player, EquipmentSlot hand) {
        ItemStack item = player.getInventory().getItem(hand);
        item.editPersistentDataContainer(data -> data.set(key, PersistentDataType.BOOLEAN, false));
        item.unsetData(DataComponentTypes.MAP_ID);
        player.getInventory().setItem(hand, item);
    }
}

package kr.kkori.rpg.gear;

import com.destroystokyo.paper.event.player.PlayerArmorChangeEvent;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.Equippable;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Set;

/**
 * 입체 투구. 투구에서 입은 모습의 텍스처(asset)를 빼면 게임이 아이템 모델을 머리에 씌운다.
 * 모델은 리소스팩의 items/netherite_helmet.json에서 머리에 쓴 모습으로 정해 두었다.
 */
@SuppressWarnings("UnstableApiUsage") // 아이템 구성 요소 API가 아직 실험 단계
public final class SculptedHelmets implements Listener {

    private static final Set<Material> SCULPTED = Set.of(Material.NETHERITE_HELMET);

    private final boolean images;

    /** @param images 리소스팩을 쓰는지. 쓰지 않으면 바닐라 모습으로 되돌린다. */
    public SculptedHelmets(boolean images) {
        this.images = images;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        refresh(event.getPlayer());
    }

    @EventHandler
    public void onArmorChange(PlayerArmorChangeEvent event) {
        refresh(event.getPlayer());
    }

    private void refresh(Player player) {
        ItemStack helmet = player.getInventory().getHelmet();
        if (helmet != null && apply(helmet)) {
            player.getInventory().setHelmet(helmet);
        }
    }

    /** @return 아이템이 바뀌었는지 */
    boolean apply(ItemStack helmet) {
        if (!SCULPTED.contains(helmet.getType())) {
            return false;
        }
        Equippable worn = helmet.getData(DataComponentTypes.EQUIPPABLE);
        // 갑옷 장식은 텍스처에만 그려지므로, 장식한 투구는 바닐라 모습을 유지한다
        boolean sculpted = images && !helmet.hasData(DataComponentTypes.TRIM);
        if (worn == null || sculpted == (worn.assetId() == null)) {
            return false;
        }
        if (sculpted) {
            helmet.setData(DataComponentTypes.EQUIPPABLE, worn.toBuilder().assetId(null));
        } else {
            helmet.resetData(DataComponentTypes.EQUIPPABLE);
        }
        return true;
    }
}

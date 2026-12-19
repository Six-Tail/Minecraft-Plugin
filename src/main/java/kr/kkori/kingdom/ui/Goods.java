package kr.kkori.kingdom.ui;

import kr.kkori.kingdom.Text;
import kr.kkori.kingdom.market.Offer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** 가게의 물건을 메뉴에 보여 준다. 물건 본래의 설명은 그대로 두고 그 아래에 덧붙인다. */
final class Goods {

    private Goods() {
    }

    static ItemStack show(ItemStack one, int count, List<Component> extra) {
        ItemStack shown = one.asQuantity(Math.clamp(count, 1, one.getMaxStackSize()));
        shown.editMeta(meta -> {
            List<Component> lore = new ArrayList<>(meta.hasLore() ? meta.lore() : List.of());
            if (!lore.isEmpty()) {
                lore.add(Component.empty());
            }
            lore.addAll(extra);
            meta.lore(lore);
        });
        return shown;
    }

    /** 예: 철 주괴 4개 */
    static Component name(ItemStack one, int count) {
        return Component.text().append(one.effectiveName()).append(Text.of("<#FFD76A> %s개", count)).build()
                .decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    /** 무엇을 주고 무엇을 받는지 */
    static List<Component> terms(Offer offer) {
        return List.of(
                Component.textOfChildren(Text.item("<#8A8A99>받는 물건  "), name(offer.item(), offer.count())).decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE),
                Component.textOfChildren(Text.item("<#8A8A99>내는 물건  "), name(offer.price(), offer.cost())).decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE));
    }
}

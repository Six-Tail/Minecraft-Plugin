package kr.kkori.kingdom.ui;

import kr.kkori.kingdom.Text;
import kr.kkori.kingdom.need.Need;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** 메뉴 가운데 세 줄에 놓는 재료 목록 */
final class NeedList {

    static final int SIZE = 27;

    private static final int FIRST_SLOT = 18;
    private static final int MIDDLE_SLOT = 31;
    private static final int DONATE_AT_ONCE = 64;
    /** 설명에 이름을 보여 주는 아이템의 수 */
    private static final int SHOWN_ITEMS = 8;

    private NeedList() {
    }

    /** 몇 가지 안 되면 가운데 줄에 모아 놓는다. */
    static int slot(int index, int count) {
        if (count <= 5) {
            return MIDDLE_SLOT - (count - 1) + index * 2;
        }
        return count <= 9 ? MIDDLE_SLOT - count / 2 + index : FIRST_SLOT + index;
    }

    /** @return slot에 놓인 것의 순서. 없으면 -1 */
    static int index(int slot, int count) {
        for (int i = 0; i < count; i++) {
            if (slot(i, count) == slot) {
                return i;
            }
        }
        return -1;
    }

    /** 한 번 클릭해서 낼 최대 개수 */
    static int limit(boolean shift) {
        return shift ? Integer.MAX_VALUE : DONATE_AT_ONCE;
    }

    static ItemStack item(Need need, int donated, int amount) {
        boolean filled = donated >= amount;
        List<Component> lore = new ArrayList<>();
        lore.add(Text.item(Text.bar((double) donated / amount, 20)));
        lore.add(Text.item((filled ? "<#6BE585>" : "<white>") + "%s <#8A8A99>/ %s개", Text.number(donated), Text.number(amount)));
        lore.add(Component.empty());
        if (need.items().size() > 1) {
            lore.add(Text.item("<#8A8A99>이 중 아무거나 됩니다"));
            need.items().stream().limit(SHOWN_ITEMS).forEach(material -> lore.add(name(material, NamedTextColor.GRAY)));
            if (need.items().size() > SHOWN_ITEMS) {
                lore.add(Text.item("<#8A8A99>그 밖에 %s가지", need.items().size() - SHOWN_ITEMS));
            }
            lore.add(Component.empty());
        }
        if (filled) {
            lore.add(Text.item("<#6BE585>다 모였습니다!"));
        } else {
            lore.add(Text.item("<#FFD76A>클릭 <#8A8A99>%s개 기부", DONATE_AT_ONCE));
            lore.add(Text.item("<#FFD76A>Shift+클릭 <#8A8A99>가진 것 모두 기부"));
        }
        return Menu.item(need.items().getFirst(), Text.item("<#FFD76A>%s", need.label()), lore);
    }

    /** 보는 사람의 게임 언어로 나오는 아이템 이름 */
    static Component name(Material material, NamedTextColor color) {
        return Component.translatable(material, color).decoration(TextDecoration.ITALIC, false);
    }
}

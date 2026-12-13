package kr.kkori.rpg.ui;

import kr.kkori.rpg.Text;
import kr.kkori.rpg.indicator.DamageSkin;
import kr.kkori.rpg.indicator.DamageSkins;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/** 데미지 스킨 선택 창 */
public final class SkinMenu extends Menu {

    /** 칸 위치는 배경 이미지(menu_skins.png)와 맞춰야 한다. 순서는 {@link DamageSkin}과 같다. */
    private static final List<Integer> SLOTS = List.of(20, 22, 24, 38, 40, 42);

    private final DamageSkins skins;

    public SkinMenu(Player player, MenuContext context, DamageSkins skins) {
        super(player, context, "데미지 스킨", "skins", "\uE006\uF00C\uE017\uF00D\uE018");
        this.skins = skins;
    }

    @Override
    protected void render() {
        DamageSkin selected = skins.get(player);
        for (DamageSkin skin : DamageSkin.values()) {
            set(SLOTS.get(skin.ordinal()), skinItem(skin, skin == selected));
        }
    }

    @Override
    protected void click(int slot, boolean shift) {
        int index = SLOTS.indexOf(slot);
        if (index < 0) {
            return;
        }
        DamageSkin skin = DamageSkin.values()[index];
        skins.set(player, skin);
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.5f, 1.4f);
        render();
    }

    private static ItemStack skinItem(DamageSkin skin, boolean selected) {
        ItemStack item = item(Material.PAPER, Text.item("<#E6D8FF>%s", skin.label()), List.of(
                Text.item("<#8A8A99>%s", skin.description()),
                Component.empty(),
                selected ? Text.item("<#6BE585>✔ 사용 중") : Text.item("<#6EC6FF>▶ 클릭하여 사용")));
        item.editMeta(meta -> {
            meta.setItemModel(new NamespacedKey("kkori", "skin/" + skin.key()));
            meta.setEnchantmentGlintOverride(selected);
        });
        return item;
    }
}

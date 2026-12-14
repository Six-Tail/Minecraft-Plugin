package kr.kkori.rpg.ui;

import kr.kkori.rpg.Text;
import kr.kkori.rpg.gear.Rarity;
import kr.kkori.rpg.gear.WeaponKind;
import kr.kkori.rpg.skill.Input;
import kr.kkori.rpg.skill.Skill;
import kr.kkori.rpg.skill.SkillBook;
import kr.kkori.rpg.skill.SkillSettings;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** /스킬 창. 무기마다 어떤 스킬이 있고 어떻게 쓰는지 보여 준다. */
public final class SkillMenu extends Menu {

    // 한 줄에 무기 하나. 칸 위치는 배경 이미지(menu_skills.png)와 맞춰야 한다
    private static final int WEAPON_COLUMN = 1;
    private static final int SKILL_COLUMN = 3;
    private static final int PAGE_SLOT = 8;

    private final SkillBook book;
    /** 사방신 무기를 보여 주는 쪽인지 */
    private final boolean mythic;

    public SkillMenu(Player player, MenuContext context, SkillBook book, boolean mythic) {
        super(player, context, title(context, mythic), mythic ? "mythic" : "skills");
        this.book = book;
        this.mythic = mythic;
    }

    private static Component title(MenuContext context, boolean mythic) {
        if (!context.images()) {
            return Component.text("스킬");
        }
        Glyphs.Line line = context.glyphs().line();
        line.image(WINDOW_X, "menu", mythic ? "\uE009" : "\uE008", WINDOW_WIDTH);
        line.image(WINDOW_X + (mythic ? 58 : 64), "menu", mythic ? "\uE01C" : "\uE01B", mythic ? 60 : 48);
        return title(line);
    }

    @Override
    protected void render() {
        set(PAGE_SLOT, button(mythic ? "일반 무기 스킬" : "사방신 무기 스킬"));
        List<WeaponKind> weapons = Arrays.stream(WeaponKind.values()).filter(weapon -> weapon.isMythic() == mythic).toList();
        for (int i = 0; i < weapons.size(); i++) {
            WeaponKind weapon = weapons.get(i);
            int row = (i + (mythic ? 1 : 0)) * 9; // 네 줄뿐인 사방신 쪽은 한 줄 아래에서 시작한다
            set(row + WEAPON_COLUMN, weaponItem(weapon));
            List<Skill> skills = Skill.of(weapon);
            for (int column = 0; column < skills.size(); column++) {
                set(row + SKILL_COLUMN + column, skillItem(skills.get(column)));
            }
        }
    }

    @Override
    protected void click(int slot, boolean shift) {
        if (slot == PAGE_SLOT) {
            clickSound();
            new SkillMenu(player, context, book, !mythic).open();
        }
    }

    private ItemStack weaponItem(WeaponKind weapon) {
        Material material = switch (weapon) {
            case SPEAR -> Material.IRON_SPEAR;
            case BOW -> Material.BOW;
            case WHITE_TIGER -> Material.NETHERITE_AXE;
            default -> Material.IRON_SWORD;
        };
        ItemStack item = item(material, Text.item("<" + (weapon.isMythic() ? Rarity.MYTHIC.color() : "#FFD76A") + ">%s", weapon.label()), List.of(
                Text.item("<#8A8A99>%s", switch (weapon) {
                    case SWORD -> "공격과 속도가 고른 무기";
                    case GREATSWORD -> "느리지만 강하고 멀리 닿는 무기";
                    case DAGGER -> "아주 빠르고 치명타가 잘 나는 무기";
                    case SPEAR -> "멀리서 찌르는 무기";
                    case BOW -> "멀리서 쏘는 무기";
                    case STAFF -> "마법탄을 쏘는 무기";
                    case WHITE_TIGER -> "서쪽을 지키는 바람의 신수. 워든에게서 얻는다";
                    case VERMILION_BIRD -> "남쪽을 지키는 불의 신수. 위더에게서 얻는다";
                    case AZURE_DRAGON -> "동쪽을 지키는 번개의 신수. 엔더 드래곤에게서 얻는다";
                    case BLACK_TORTOISE -> "북쪽을 지키는 물의 신수. 엘더 가디언에게서 얻는다";
                })));
        item.editMeta(meta -> {
            meta.addItemFlags(ItemFlag.values());
            if (context.images() && weapon.isCustom()) {
                meta.setItemModel(new NamespacedKey("kkori", "weapon/" + (weapon.isMythic() ? "" : "iron_") + weapon.key()));
            }
        });
        return item;
    }

    private ItemStack skillItem(Skill skill) {
        SkillSettings settings = book.settings();
        SkillSettings.Values values = settings.of(skill);
        boolean unlocked = book.isUnlocked(player, skill);
        List<Component> lore = new ArrayList<>();
        lore.add(Text.item("<#8A8A99>%s", skill.description()));
        lore.add(Component.empty());
        lore.add(Text.item("<#8A8A99>사용  <white>%s", skill.input().label()));
        if (skill.input() == Input.PASSIVE) {
            lore.add(Text.item("<#8A8A99>켜면  <white>%s", book.effectText(skill)));
            if (unlocked) {
                lore.add(Text.item(book.isOn(player, skill) ? "<#6BE585>켜져 있습니다" : "<#6E6E80>꺼져 있습니다"));
            }
        } else {
            if (values.power() > 0) {
                lore.add(Text.item("<#8A8A99>피해  <white>공격력의 %s%%", Text.number(values.power())));
            }
            lore.add(Text.item("<#8A8A99>재사용 대기시간  <white>%s초", Text.number(values.cooldownTicks() / 20.0)));
        }
        if (!unlocked) {
            lore.add(Component.empty());
            lore.add(Text.item("<#FF6B5E>전투 %s레벨에 열립니다", settings.requiredLevel(skill)));
        }
        ItemStack item = item(unlocked ? Material.ENCHANTED_BOOK : Material.BOOK,
                Text.item("<" + (!unlocked ? "#6E6E80" : skill.input().isUltimate() ? "#FFB347" : "#8FA8FF") + ">%s <#6E6E80>%s",
                        skill.label(), skill.input().category()), lore);
        if (context.images()) {
            item.editMeta(meta -> meta.setItemModel(new NamespacedKey("kkori", "skill/" + skill.key())));
        }
        return item;
    }
}

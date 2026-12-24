package kr.kkori.rpg.ui;

import kr.kkori.rpg.RpgSettings;
import kr.kkori.rpg.Text;
import kr.kkori.rpg.profile.Field;
import kr.kkori.rpg.profile.Profile;
import kr.kkori.rpg.profile.Talent;
import kr.kkori.rpg.reset.ScrollKind;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** 한 분야의 특성 창. 클릭할 때마다 1포인트를 투자한다. */
public final class TalentMenu extends Menu {

    private static final int FIELD_SLOT = 4;
    private static final int BACK_SLOT = 45;
    /** 배경 이미지의 나무 모양 칸 위치 */
    private static final List<Integer> TALENT_SLOTS = List.of(20, 22, 24, 39, 41);
    private static final Map<Field, String> IMAGES = Map.of(
            Field.COMBAT, "\uE002\uF00B\uE013", Field.MINING, "\uE003\uF00B\uE014",
            Field.GATHERING, "\uE004\uF00B\uE015", Field.CRAFTING, "\uE005\uF00B\uE016");

    private final Field field;
    private final List<Talent> talents;

    public TalentMenu(Player player, MenuContext context, Field field) {
        super(player, context, field.label() + " 특성", field.key(), IMAGES.get(field));
        this.field = field;
        this.talents = Talent.of(field);
    }

    @Override
    protected void render() {
        Profile profile = context.profiles().get(player.getUniqueId());
        int available = context.profiles().availableTalentPoints(profile, field);
        ItemStack summary = StatMenu.fieldItem(context, profile, field,
                context.settings().levelsPerTalentPoint() + "레벨마다 특성 포인트 1점");
        List<Component> lore = new ArrayList<>(summary.lore());
        lore.add(Text.item("<#6E6E80>%s로 초기화할 수 있습니다", ScrollKind.TALENTS.label()));
        summary.lore(lore);
        set(FIELD_SLOT, summary);
        for (int i = 0; i < talents.size(); i++) {
            set(TALENT_SLOTS.get(i), talentItem(talents.get(i), profile, available));
        }
        set(BACK_SLOT, button("스탯 창으로"));
    }

    @Override
    protected void click(int slot, boolean shift) {
        if (slot == BACK_SLOT) {
            clickSound();
            new StatMenu(player, context).open();
            return;
        }
        int index = TALENT_SLOTS.indexOf(slot);
        if (index >= 0) {
            invested(context.growth().invest(player, talents.get(index), 1));
        }
    }

    private ItemStack talentItem(Talent talent, Profile profile, int available) {
        RpgSettings settings = context.settings();
        int points = profile.talent(talent);
        int max = settings.maxTalent();
        List<Component> lore = new ArrayList<>();
        lore.add(Text.item("<" + field.color() + ">" + "●".repeat(points) + "<#4A4A55>" + "●".repeat(Math.max(0, max - points))));
        lore.add(Component.empty());
        if (points > 0) {
            lore.add(Text.item("<white>" + talent.description(), Text.number(settings.effect(talent, points))));
        }
        if (points < max) {
            lore.add(Text.item("<#8A8A99>다음  <#B8B8C8>" + talent.description(),
                    Text.number(settings.effect(talent, points + 1))));
        }
        lore.add(Component.empty());
        if (points >= max) {
            lore.add(Text.item("<#FFD76A>최대로 투자했습니다"));
        } else if (available > 0) {
            lore.add(Text.item("<#6EC6FF>▶ 클릭하여 투자 <#8A8A99>(남은 포인트 %s)", available));
        } else {
            lore.add(Text.item("<#6E6E80>남은 특성 포인트가 없습니다"));
        }
        ItemStack item = item(talent.icon(), Text.item("<" + field.color() + ">%s <white>%s <#6E6E80>/ %s",
                talent.label(), points, max), lore);
        item.editMeta(meta -> {
            meta.addItemFlags(ItemFlag.values());
            meta.setEnchantmentGlintOverride(points > 0);
        });
        return item;
    }
}

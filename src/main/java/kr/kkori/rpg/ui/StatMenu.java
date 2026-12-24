package kr.kkori.rpg.ui;

import kr.kkori.rpg.RpgSettings;
import kr.kkori.rpg.Text;
import kr.kkori.rpg.combat.StatEffects;
import kr.kkori.rpg.profile.Field;
import kr.kkori.rpg.profile.Profile;
import kr.kkori.rpg.profile.Progress;
import kr.kkori.rpg.profile.Stat;
import kr.kkori.rpg.reset.ScrollKind;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** /스탯 창. 스탯은 클릭하면 1포인트, Shift+클릭하면 10포인트를 투자하고, 분야를 클릭하면 특성 창으로 간다. */
public final class StatMenu extends Menu {

    private static final int SUMMARY_SLOT = 4;
    // 칸 위치는 배경 이미지(menu_stats.png)와 맞춰야 한다: 왼쪽이 스탯, 오른쪽이 분야
    private static final Map<Integer, Stat> STAT_SLOTS = Map.of(
            19, Stat.STRENGTH, 21, Stat.VITALITY, 37, Stat.AGILITY, 39, Stat.LUCK);
    private static final Map<Integer, Field> FIELD_SLOTS = Map.of(
            23, Field.COMBAT, 25, Field.MINING, 41, Field.GATHERING, 43, Field.CRAFTING);

    public StatMenu(Player player, MenuContext context) {
        super(player, context, "스탯", "stats", "\uE001\uF009\uE011\uF00A\uE012");
    }

    @Override
    protected void render() {
        Profile profile = context.profiles().get(player.getUniqueId());
        int available = context.profiles().availableStatPoints(profile);
        set(SUMMARY_SLOT, summary(profile, available));
        STAT_SLOTS.forEach((slot, stat) -> set(slot, statItem(stat, profile, available)));
        FIELD_SLOTS.forEach((slot, field) -> set(slot, fieldItem(context, profile, field, "▶ 클릭하여 특성 보기")));
    }

    @Override
    protected void click(int slot, boolean shift) {
        Stat stat = STAT_SLOTS.get(slot);
        Field field = FIELD_SLOTS.get(slot);
        if (stat != null) {
            invested(context.growth().invest(player, stat, shift ? 10 : 1));
        } else if (field != null) {
            clickSound();
            new TalentMenu(player, context, field).open();
        }
    }

    private ItemStack summary(Profile profile, int available) {
        boolean max = context.profiles().isMaxLevel(profile);
        Progress overall = profile.overall();
        long needed = context.settings().expToNext(overall.level());
        ItemStack item = item(Material.PLAYER_HEAD, Text.item("<gradient:#FFD76A:#FF8A3D>%s", player.getName()), List.of(
                Component.empty(),
                Text.item("<#8A8A99>종합 레벨  <#FFD76A>%s", overall.level()),
                Text.item("<#8A8A99>경험치  <white>%s", max ? "MAX" : "%,d / %,d".formatted(overall.exp(), needed)),
                Text.item(Text.bar(max ? 1 : (double) overall.exp() / needed, 16)),
                Text.item("<#8A8A99>최대 체력  <#6BE585>%s", Text.number(StatEffects.maxHealth(player))),
                Component.empty(),
                Text.item("<#8A8A99>남은 스탯 포인트  <#6BE585>%s", available),
                Text.item("<#6E6E80>%s로 초기화할 수 있습니다", ScrollKind.STATS.label())));
        item.editMeta(SkullMeta.class, meta -> meta.setOwningPlayer(player));
        return item;
    }

    private ItemStack statItem(Stat stat, Profile profile, int available) {
        RpgSettings settings = context.settings();
        int points = profile.stat(stat);
        boolean full = points >= settings.maxStat();
        List<Component> lore = new ArrayList<>();
        lore.add(Component.empty());
        lore.add(Text.item("<#8A8A99>%s  <white>+%s%s", stat.effect(),
                Text.number(settings.effect(stat, points)), stat.unit()));
        if (!full) {
            lore.add(Text.item("<#8A8A99>다음 포인트  <#B8B8C8>+%s%s",
                    Text.number(settings.effect(stat, points + 1)), stat.unit()));
        }
        lore.add(Component.empty());
        if (full) {
            lore.add(Text.item("<#FFD76A>최대로 투자했습니다"));
        } else if (available > 0) {
            lore.add(Text.item("<#6EC6FF>▶ 클릭 <white>+1   <#6EC6FF>Shift+클릭 <white>+10"));
        } else {
            lore.add(Text.item("<#6E6E80>남은 포인트가 없습니다"));
        }
        return item(stat.icon(), Text.item("<" + stat.color() + ">%s <white>%s <#6E6E80>/ %s",
                stat.label(), points, settings.maxStat()), lore);
    }

    static ItemStack fieldItem(MenuContext context, Profile profile, Field field, String hint) {
        Progress progress = profile.field(field);
        boolean max = context.profiles().isMaxLevel(profile, field);
        long needed = context.settings().fieldExpToNext(progress.level());
        ItemStack item = item(field.icon(), Text.item("<" + field.color() + ">%s <white>Lv.%s",
                field.label(), progress.level()), List.of(
                Component.empty(),
                Text.item("<#8A8A99>경험치  <white>%s", max ? "MAX" : "%,d / %,d".formatted(progress.exp(), needed)),
                Text.item(Text.bar(max ? 1 : (double) progress.exp() / needed, 16)),
                Text.item("<#8A8A99>" + field.bonusText(), Text.number(context.settings().bonus(profile, field))),
                Component.empty(),
                Text.item("<#8A8A99>남은 특성 포인트  <#6BE585>%s", context.profiles().availableTalentPoints(profile, field)),
                Text.item("<#6EC6FF>%s", hint)));
        item.editMeta(meta -> meta.addItemFlags(ItemFlag.values()));
        return item;
    }
}

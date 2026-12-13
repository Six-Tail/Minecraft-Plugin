package kr.kkori.rpg.gear;

import kr.kkori.rpg.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** 장비 정보를 아이템에 저장하고 이름과 설명을 만든다. */
public final class GearItems {

    private final GearSettings settings;
    private final boolean images;
    private final NamespacedKey gearKey;
    private final NamespacedKey rarityKey;
    private final NamespacedKey levelKey;
    private final Map<GearStat, NamespacedKey> statKeys = new EnumMap<>(GearStat.class);

    /** @param images 리소스팩의 등급별 설명 창 그림을 쓸지 */
    public GearItems(Plugin plugin, GearSettings settings, boolean images) {
        this.settings = settings;
        this.images = images;
        gearKey = new NamespacedKey(plugin, "gear");
        rarityKey = new NamespacedKey(plugin, "rarity");
        levelKey = new NamespacedKey(plugin, "level");
        for (GearStat stat : GearStat.values()) {
            statKeys.put(stat, new NamespacedKey(plugin, stat.key()));
        }
    }

    /** 등급이나 강화 정보가 저장된 아이템인지 */
    public boolean isMarked(ItemStack item) {
        return GearType.of(item) != null && item.getPersistentDataContainer().has(gearKey);
    }

    /** @return 장비가 아니면 null */
    public Gear read(ItemStack item) {
        if (GearType.of(item) == null) {
            return null;
        }
        PersistentDataContainer data = item.getPersistentDataContainer()
                .get(gearKey, PersistentDataType.TAG_CONTAINER);
        if (data == null) {
            return Gear.PLAIN;
        }
        Map<GearStat, Double> options = new EnumMap<>(GearStat.class);
        statKeys.forEach((stat, key) -> {
            Double value = data.get(key, PersistentDataType.DOUBLE);
            if (value != null) {
                options.put(stat, value);
            }
        });
        Rarity rarity = Rarity.find(data.getOrDefault(rarityKey, PersistentDataType.STRING, "")).orElse(Rarity.COMMON);
        return new Gear(rarity, data.getOrDefault(levelKey, PersistentDataType.INTEGER, 0), options);
    }

    /** 정보를 저장하고 이름과 설명을 새로 쓴다. */
    public void write(ItemStack item, Gear gear) {
        GearType type = GearType.of(item);
        TextColor color = TextColor.fromHexString(gear.rarity().color());
        // 모루에서 붙인 이름을 덮어쓰지 않도록 이름표(customName)가 아닌 기본 이름을 바꾼다
        Component name = Component.text(gear.level() > 0 ? "+" + gear.level() + " " : "", color)
                .append(Component.translatable(item.getType().translationKey(), color));
        item.editMeta(meta -> {
            PersistentDataContainer root = meta.getPersistentDataContainer();
            PersistentDataContainer data = root.getAdapterContext().newPersistentDataContainer();
            data.set(rarityKey, PersistentDataType.STRING, gear.rarity().key());
            data.set(levelKey, PersistentDataType.INTEGER, gear.level());
            gear.options().forEach((stat, value) -> data.set(statKeys.get(stat), PersistentDataType.DOUBLE, value));
            root.set(gearKey, PersistentDataType.TAG_CONTAINER, data);
            meta.itemName(name);
            meta.lore(lore(gear, type));
            if (images) {
                meta.setTooltipStyle(new NamespacedKey("kkori", "gear_" + gear.rarity().key()));
            }
        });
    }

    private List<Component> lore(Gear gear, GearType type) {
        List<Component> lore = new ArrayList<>();
        lore.add(Text.item("<" + gear.rarity().color() + ">%s 등급", gear.rarity().label()));
        if (gear.level() > 0 || !gear.options().isEmpty()) {
            lore.add(Component.empty());
        }
        if (gear.level() > 0) {
            lore.add(Text.item("<#FFD76A>강화 +%s  <white>%s", gear.level(),
                    amount(GearSettings.enhanced(type), settings.enhancement(type, gear.level()))));
        }
        gear.options().forEach((stat, value) ->
                lore.add(Text.item("<" + gear.rarity().color() + ">◆ <white>%s", amount(stat, value))));
        int required = settings.rarity(gear.rarity()).requiredLevel();
        if (required > 1) {
            lore.add(Component.empty());
            lore.add(Text.item("<#8A8A99>종합 레벨 <white>%s<#8A8A99>부터 능력치 적용", required));
        }
        return lore;
    }

    private static String amount(GearStat stat, double value) {
        String sign = stat == GearStat.TOUGHNESS ? "" : "+";
        return stat.label() + " " + sign + Text.number(value) + stat.unit();
    }
}

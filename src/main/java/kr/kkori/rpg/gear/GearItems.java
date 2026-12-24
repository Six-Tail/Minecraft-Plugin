package kr.kkori.rpg.gear;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.SwingAnimation;
import kr.kkori.rpg.Text;
import kr.kkori.rpg.gear.GearSettings.WeaponSettings;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.attribute.AttributeModifier.Operation;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.components.CustomModelDataComponent;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** 장비 정보를 아이템에 저장하고 이름과 설명을 만든다. */
@SuppressWarnings("UnstableApiUsage") // 공격 동작을 바꾸는 API가 아직 실험 단계
public final class GearItems {

    private final GearSettings settings;
    private final boolean images;
    private final NamespacedKey gearKey;
    private final NamespacedKey rarityKey;
    private final NamespacedKey levelKey;
    private final NamespacedKey kindKey;
    private final NamespacedKey attackKey;
    private final NamespacedKey speedKey;
    private final NamespacedKey reachKey;
    private Function<WeaponKind, List<Component>> skillLore = kind -> List.of();
    private final Map<GearStat, NamespacedKey> statKeys = new EnumMap<>(GearStat.class);

    /** @param images 리소스팩의 등급별 설명 창 그림을 쓸지 */
    public GearItems(Plugin plugin, GearSettings settings, boolean images) {
        this.settings = settings;
        this.images = images;
        gearKey = new NamespacedKey(plugin, "gear");
        rarityKey = new NamespacedKey(plugin, "rarity");
        levelKey = new NamespacedKey(plugin, "level");
        kindKey = new NamespacedKey(plugin, "weapon");
        attackKey = new NamespacedKey(plugin, "weapon_attack");
        speedKey = new NamespacedKey(plugin, "weapon_speed");
        reachKey = new NamespacedKey(plugin, "weapon_reach");
        for (GearStat stat : GearStat.values()) {
            statKeys.put(stat, new NamespacedKey(plugin, stat.key()));
        }
    }

    /** 무기 설명에 넣을 스킬 안내 */
    public void setSkillLore(Function<WeaponKind, List<Component>> skillLore) {
        this.skillLore = skillLore;
    }

    /** @return 스킬이 없는 무기거나 무기가 아니면 null */
    public WeaponKind kind(ItemStack item) {
        if (GearType.of(item) != GearType.WEAPON) {
            return null;
        }
        PersistentDataContainer data = item.getPersistentDataContainer().get(gearKey, PersistentDataType.TAG_CONTAINER);
        String name = data == null ? null : data.get(kindKey, PersistentDataType.STRING);
        return name == null ? WeaponKind.ofVanilla(item.getType())
                : WeaponKind.find(name).orElseGet(() -> WeaponKind.ofVanilla(item.getType()));
    }

    /** 사방신 무기를 만든다. */
    ItemStack createMythic(WeaponKind kind, Map<GearStat, Double> options) {
        ItemStack item = new ItemStack(kind.base());
        write(item, new Gear(Rarity.MYTHIC, 0, options), kind);
        return item;
    }

    /** 대검, 단검, 지팡이를 만든다. */
    public ItemStack create(WeaponKind kind, Material sword) {
        ItemStack item = new ItemStack(sword);
        write(item, Gear.PLAIN, kind);
        return item;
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
        write(item, gear, kind(item));
    }

    void write(ItemStack item, Gear gear, WeaponKind kind) {
        GearType type = GearType.of(item);
        Material material = item.getType();
        boolean custom = kind != null && kind.fits(material);
        TextColor color = TextColor.fromHexString(gear.rarity().color());
        // 모루에서 붙인 이름을 덮어쓰지 않도록 이름표(customName)가 아닌 기본 이름을 바꾼다
        Component name = Component.text(gear.level() > 0 ? "+" + gear.level() + " " : "", color)
                .append(custom ? Component.text(kind.label(material), color)
                        : Component.translatable(material.translationKey(), color));
        item.editMeta(meta -> {
            PersistentDataContainer root = meta.getPersistentDataContainer();
            PersistentDataContainer data = root.getAdapterContext().newPersistentDataContainer();
            data.set(rarityKey, PersistentDataType.STRING, gear.rarity().key());
            data.set(levelKey, PersistentDataType.INTEGER, gear.level());
            gear.options().forEach((stat, value) -> data.set(statKeys.get(stat), PersistentDataType.DOUBLE, value));
            if (custom) {
                data.set(kindKey, PersistentDataType.STRING, kind.key());
                setWeapon(meta, kind, material);
            }
            root.set(gearKey, PersistentDataType.TAG_CONTAINER, data);
            meta.itemName(name);
            meta.lore(lore(gear, type, kind, material));
            if (images) {
                meta.setTooltipStyle(new NamespacedKey("kkori", "gear_" + gear.rarity().key()));
                // 손에 들었을 때의 빛은 리소스팩의 아이템 모델이 강화 단계를 보고 고른다
                CustomModelDataComponent model = meta.getCustomModelDataComponent();
                model.setFloats(List.of((float) gear.level()));
                meta.setCustomModelDataComponent(model);
            }
        });
        if (kind == WeaponKind.BLACK_TORTOISE) { // 검을 바탕으로 하지만 창처럼 찌른다
            item.setData(DataComponentTypes.ATTACK_ANIMATION, SwingAnimation.swingAnimation()
                    .type(SwingAnimation.Animation.STAB).duration(8).build());
        }
    }

    /** 새 무기의 모양과 공격력, 속도, 거리 */
    private void setWeapon(ItemMeta meta, WeaponKind kind, Material sword) {
        WeaponSettings weapon = settings.weapon(kind);
        // 플레이어의 기본값은 공격력 1, 공격 속도 4
        setAttribute(meta, Attribute.ATTACK_DAMAGE, attackKey, settings.attack(kind, sword) - 1);
        setAttribute(meta, Attribute.ATTACK_SPEED, speedKey, weapon.speed() - 4);
        setAttribute(meta, Attribute.ENTITY_INTERACTION_RANGE, reachKey, weapon.reach());
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        if (kind.isMythic()) {
            meta.setUnbreakable(true);
            meta.addItemFlags(ItemFlag.HIDE_UNBREAKABLE);
        }
        if (images) {
            meta.setItemModel(new NamespacedKey("kkori", "weapon/" + kind.model(sword)));
        }
    }

    private static void setAttribute(ItemMeta meta, Attribute attribute, NamespacedKey key, double amount) {
        meta.removeAttributeModifier(attribute);
        meta.addAttributeModifier(attribute, new AttributeModifier(key, amount, Operation.ADD_NUMBER, EquipmentSlotGroup.MAINHAND));
    }

    private List<Component> lore(Gear gear, GearType type, WeaponKind kind, Material material) {
        List<Component> lore = new ArrayList<>();
        lore.add(Text.item("<" + gear.rarity().color() + ">%s 등급", gear.rarity().label()));
        if (kind != null && kind.isCustom()) {
            WeaponSettings weapon = settings.weapon(kind);
            lore.add(Component.empty());
            lore.add(Text.item("<#8A8A99>" + (kind == WeaponKind.STAFF ? "마법 공격력" : "공격력") + "  <white>%s",
                    Text.number(settings.attack(kind, material))));
            lore.add(Text.item("<#8A8A99>공격 속도  <white>%s", Text.number(weapon.speed())));
            if (weapon.critical() > 0) {
                lore.add(Text.item("<#8A8A99>기본 치명타 확률  <white>%s%%", Text.number(weapon.critical())));
            }
        }
        double grade = type == GearType.WEAPON ? settings.gradeAttack(gear.rarity(), material) : 0;
        if (grade > 0 || gear.level() > 0 || !gear.options().isEmpty()) {
            lore.add(Component.empty());
        }
        if (grade > 0) {
            lore.add(Text.item("<" + gear.rarity().color() + ">%s 무기  <white>모든 피해 +%s%%", gear.rarity().label(), Text.number(grade)));
        }
        if (gear.level() > 0) {
            lore.add(Text.item("<#FFD76A>강화 +%s  <white>%s", gear.level(),
                    amount(GearSettings.enhanced(type), settings.enhancement(type, gear.level()))));
        }
        gear.options().forEach((stat, value) ->
                lore.add(Text.item("<" + gear.rarity().color() + ">◆ <white>%s", amount(stat, value))));
        List<Component> skills = kind == null ? List.of() : skillLore.apply(kind);
        if (!skills.isEmpty()) {
            lore.add(Component.empty());
            lore.addAll(skills);
        }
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

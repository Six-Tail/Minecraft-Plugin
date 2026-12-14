package kr.kkori.rpg.gear;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.EntityType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Logger;

/** config.yml의 gear 부분 */
public final class GearSettings {

    /** 드롭되는 장비 하나. 바닐라 장비면 kind는 null */
    public record Base(Material material, WeaponKind kind) {
    }

    /**
     * 새 무기의 성능
     *
     * @param damage   같은 재료의 검 대비 공격력 배율
     * @param speed    1초에 공격할 수 있는 횟수
     * @param reach    공격 거리에 더하는 값 (블록)
     * @param critical 기본 치명타 확률 (%)
     */
    public record WeaponSettings(double damage, double speed, double reach, double critical) {
    }

    /**
     * @param requiredLevel  능력치가 적용되는 종합 레벨
     * @param costMultiplier 강화 비용 배율
     * @param options        드롭될 때 붙는 추가 능력치 개수
     * @param power          추가 능력치의 세기 (전설 최대치 대비 %)
     * @param materials      드롭되는 아이템. 비어 있으면 이 등급은 드롭되지 않는다.
     */
    public record RaritySettings(int requiredLevel, double costMultiplier, int options, double power,
                                 List<Base> materials) {
    }

    /** 다음 단계로 강화할 때의 성공 확률(%)과 기본 비용 */
    public record Step(double chance, long cost) {
    }

    /** @param chance 장비가 나올 확률(%) */
    public record DropTable(double chance, Map<Rarity, Double> weights, boolean boss) {
    }

    private static final String BOSS_TABLE = "boss";

    private final Map<WeaponKind, WeaponSettings> weapons = new EnumMap<>(WeaponKind.class);
    private final Map<Rarity, RaritySettings> rarities = new EnumMap<>(Rarity.class);
    private final Map<GearStat, Double> maxOptions = new EnumMap<>(GearStat.class);
    private final List<Step> steps = new ArrayList<>();
    private final double attackPerLevel;
    private final double healthPerLevel;
    private final int safeLevel;
    private final DropTable defaultTable;
    private final Map<EntityType, DropTable> mobTables = new HashMap<>();

    public GearSettings(ConfigurationSection config, Logger logger) {
        for (Rarity rarity : Rarity.values()) {
            String path = "gear.rarities." + rarity.key() + ".";
            List<Base> materials = new ArrayList<>();
            for (String name : config.getStringList(path + "materials")) {
                List<Base> found = items(name);
                if (found.isEmpty()) {
                    logger.warning("config.yml의 " + path + "materials에 알 수 없는 재료나 장비가 있습니다: " + name);
                }
                materials.addAll(found);
            }
            rarities.put(rarity, new RaritySettings(Math.max(1, config.getInt(path + "level")),
                    Math.max(0, config.getDouble(path + "cost")), Math.max(0, config.getInt(path + "options")),
                    Math.max(0, config.getDouble(path + "power")), List.copyOf(materials)));
        }
        for (WeaponKind kind : WeaponKind.values()) {
            String path = "weapons." + kind.key() + ".";
            if (kind.isCustom()) {
                weapons.put(kind, new WeaponSettings(Math.max(0.1, config.getDouble(path + "damage")),
                        Math.max(0.1, config.getDouble(path + "speed")), config.getDouble(path + "reach"),
                        Math.max(0, config.getDouble(path + "critical"))));
            }
        }
        for (GearStat stat : GearStat.values()) {
            maxOptions.put(stat, Math.max(0, config.getDouble("gear.options." + stat.key())));
        }
        for (Map<?, ?> step : config.getMapList("gear.enhance.steps")) {
            steps.add(new Step(number(step.get("chance")).doubleValue(), Math.max(0, number(step.get("cost")).longValue())));
        }
        attackPerLevel = Math.max(0, config.getDouble("gear.enhance.weapon-attack"));
        healthPerLevel = Math.max(0, config.getDouble("gear.enhance.armor-health"));
        safeLevel = Math.max(0, config.getInt("gear.enhance.safe-level"));

        defaultTable = table(config.getConfigurationSection("gear.drops.normal"), false);
        ConfigurationSection drops = config.getConfigurationSection("gear.drops");
        if (drops != null) {
            for (String name : drops.getKeys(false)) {
                DropTable table = table(drops.getConfigurationSection(name), name.equals(BOSS_TABLE));
                for (String mob : drops.getStringList(name + ".mobs")) {
                    NamespacedKey key = NamespacedKey.fromString(mob.toLowerCase(Locale.ROOT));
                    EntityType type = key == null ? null : Registry.ENTITY_TYPE.get(key);
                    if (type == null) {
                        logger.warning("config.yml의 gear.drops." + name + ".mobs에 알 수 없는 몬스터가 있습니다: " + mob);
                    } else {
                        mobTables.put(type, table);
                    }
                }
            }
        }
    }

    /** "iron"이면 철로 된 무기와 갑옷 전부, "bow"처럼 아이템 이름이면 그 장비 하나 */
    private static List<Base> items(String name) {
        Material single = Material.matchMaterial(name);
        if (single != null && GearType.of(single) != null) {
            return List.of(new Base(single, null));
        }
        List<Base> items = new ArrayList<>();
        for (GearType type : GearType.values()) {
            for (String suffix : type.suffixes()) {
                Material material = Material.matchMaterial(name + suffix);
                if (material != null) {
                    items.add(new Base(material, null));
                    if (WeaponKind.bases().contains(material)) {
                        Arrays.stream(WeaponKind.values()).filter(WeaponKind::isCustom)
                                .forEach(kind -> items.add(new Base(material, kind)));
                    }
                }
            }
        }
        return items;
    }

    private static DropTable table(ConfigurationSection section, boolean boss) {
        Map<Rarity, Double> weights = new EnumMap<>(Rarity.class);
        if (section == null) {
            return new DropTable(0, weights, boss);
        }
        for (Rarity rarity : Rarity.values()) {
            double weight = section.getDouble("weights." + rarity.key());
            if (weight > 0) {
                weights.put(rarity, weight);
            }
        }
        return new DropTable(section.getDouble("chance"), weights, boss);
    }

    private static Number number(Object value) {
        return value instanceof Number number ? number : 0;
    }

    /** 대검, 단검, 지팡이의 성능 */
    public WeaponSettings weapon(WeaponKind kind) {
        return weapons.get(kind);
    }

    /** 대검, 단검, 지팡이의 공격력 */
    double attack(WeaponKind kind, Material sword) {
        return WeaponKind.attack(sword) * weapon(kind).damage();
    }

    public RaritySettings rarity(Rarity rarity) {
        return rarities.get(rarity);
    }

    double maxOption(GearStat stat) {
        return maxOptions.get(stat);
    }

    public int maxLevel() {
        return steps.size();
    }

    /** level에서 다음 단계로 갈 때의 조건 */
    Step step(int level) {
        return steps.get(level);
    }

    /** 실패해도 이 단계 아래로는 떨어지지 않는다. */
    int safeLevel() {
        return safeLevel;
    }

    public DropTable table(EntityType type) {
        return mobTables.getOrDefault(type, defaultTable);
    }

    /** 강화로 오르는 능력치. 무기는 공격력, 방어구는 최대 체력 */
    static GearStat enhanced(GearType type) {
        return type == GearType.WEAPON ? GearStat.ATTACK : GearStat.HEALTH;
    }

    double enhancement(GearType type, int level) {
        return level * (type == GearType.WEAPON ? attackPerLevel : healthPerLevel);
    }

    /** 추가 능력치와 강화를 합친 값 */
    double total(Gear gear, GearType type, GearStat stat) {
        double option = gear.options().getOrDefault(stat, 0.0);
        return stat == enhanced(type) ? option + enhancement(type, gear.level()) : option;
    }
}

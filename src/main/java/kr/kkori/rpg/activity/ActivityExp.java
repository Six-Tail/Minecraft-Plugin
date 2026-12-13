package kr.kkori.rpg.activity;

import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.data.Ageable;
import org.bukkit.block.data.BlockData;
import org.bukkit.configuration.ConfigurationSection;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Logger;

/** config.yml의 activities에 적힌 행동별 경험치 */
public final class ActivityExp {

    private final Map<Material, Long> mining;
    private final Map<Material, Long> crops;
    private final Map<Material, Long> plants;
    private final Map<Material, Long> craftedItems;
    private final Map<Material, Long> smelted;
    /** 재료 이름(예: diamond) → 그 재료로 만든 장비의 경험치 */
    private final Map<String, Long> gearMaterials = new HashMap<>();
    private final long log;
    private final long fish;

    public ActivityExp(ConfigurationSection config, Logger logger) {
        this.mining = materials(config, "activities.mining", logger);
        this.crops = materials(config, "activities.crops", logger);
        this.plants = materials(config, "activities.plants", logger);
        this.craftedItems = materials(config, "activities.crafting.items", logger);
        this.smelted = materials(config, "activities.smelting", logger);
        this.log = Math.max(0, config.getLong("activities.log"));
        this.fish = Math.max(0, config.getLong("activities.fish"));
        ConfigurationSection gear = config.getConfigurationSection("activities.crafting.gear");
        if (gear != null) {
            gear.getKeys(false).forEach(name -> gearMaterials.put(name, Math.max(0, gear.getLong(name))));
        }
    }

    private static Map<Material, Long> materials(ConfigurationSection config, String path, Logger logger) {
        Map<Material, Long> values = new EnumMap<>(Material.class);
        ConfigurationSection section = config.getConfigurationSection(path);
        if (section == null) {
            return values;
        }
        for (String name : section.getKeys(false)) {
            Material material = Material.matchMaterial(name);
            if (material == null) {
                logger.warning("config.yml의 " + path + "에 알 수 없는 이름이 있습니다: " + name);
            } else {
                values.put(material, Math.max(0, section.getLong(name)));
            }
        }
        return values;
    }

    /** 심층암 광석은 따로 적지 않으면 일반 광석과 같은 값을 쓴다. */
    public long mining(Material block) {
        Long exp = mining.get(block);
        if (exp == null && block.name().startsWith("DEEPSLATE_")) {
            Material plain = Material.getMaterial(block.name().substring("DEEPSLATE_".length()));
            exp = plain == null ? null : mining.get(plain);
        }
        return exp == null ? 0 : exp;
    }

    /** 다 자란 작물만 경험치를 준다. */
    public long crop(BlockData data) {
        boolean ripe = data instanceof Ageable ageable && ageable.getAge() == ageable.getMaximumAge();
        return ripe ? crops.getOrDefault(data.getMaterial(), 0L) : 0;
    }

    /** 성장 단계가 없어 놓인 것과 자란 것을 구분해야 하는 식물 (호박, 수박 등) */
    public long plant(Material block) {
        return plants.getOrDefault(block, 0L);
    }

    public long log(Material block) {
        return Tag.LOGS.isTagged(block) ? log : 0;
    }

    public long fish() {
        return fish;
    }

    public long crafted(Material item) {
        Long exp = craftedItems.get(item);
        if (exp != null) {
            return exp;
        }
        if (item.getMaxDurability() == 0) {
            return 0;
        }
        String name = item.name().toLowerCase(Locale.ROOT);
        int separator = name.indexOf('_');
        return separator < 0 ? 0 : gearMaterials.getOrDefault(name.substring(0, separator), 0L);
    }

    public long smelted(Material item) {
        return smelted.getOrDefault(item, 0L);
    }

    /** 플레이어가 놓았는지 기록해야 하는 블록 */
    public boolean mustBeNatural(Material block) {
        return mining(block) > 0 || plant(block) > 0 || log(block) > 0;
    }
}

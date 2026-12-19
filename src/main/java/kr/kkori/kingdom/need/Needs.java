package kr.kkori.kingdom.need;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Tag;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** 설정의 needs를 읽는다. 잘못된 값이 있으면 어디가 틀렸는지 알리고 멈춘다. */
public final class Needs {

    /** 메뉴에 보여 줄 수 있는 재료의 수 */
    private static final int MAX = 27;

    private Needs() {
    }

    /**
     * @param parent needs가 들어 있는 부분
     * @param scale  모든 양에 곱하는 값
     * @throws IllegalArgumentException 설정이 잘못되었을 때
     */
    public static List<Need> read(ConfigurationSection parent, double scale) {
        ConfigurationSection section = section(parent, "needs");
        List<Need> needs = new ArrayList<>();
        for (String name : section.getKeys(false)) {
            needs.add(need(name, section(section, name), scale));
        }
        if (needs.isEmpty() || needs.size() > MAX) {
            throw new IllegalArgumentException(section.getCurrentPath() + "에는 재료가 1~" + MAX + "가지 있어야 합니다.");
        }
        return List.copyOf(needs);
    }

    private static Need need(String key, ConfigurationSection config, double scale) {
        int amount = config.getInt("amount");
        if (amount <= 0) {
            throw new IllegalArgumentException(config.getCurrentPath() + ".amount는 1 이상이어야 합니다.");
        }
        Set<Material> items = new LinkedHashSet<>();
        for (String name : config.getStringList("items")) {
            if (name.startsWith("#")) {
                items.addAll(tag(config, name.substring(1)));
            } else {
                items.add(material(config, name));
            }
        }
        if (items.isEmpty()) {
            throw new IllegalArgumentException(config.getCurrentPath() + ".items가 비어 있습니다.");
        }
        int scaled = (int) Math.clamp(Math.round(amount * scale), 1, Integer.MAX_VALUE);
        return new Need(key, config.getString("label", key), scaled, List.copyOf(items));
    }

    private static List<Material> tag(ConfigurationSection config, String name) {
        NamespacedKey key = NamespacedKey.fromString(name.toLowerCase());
        Tag<Material> tag = key == null ? null : Bukkit.getTag(Tag.REGISTRY_ITEMS, key, Material.class);
        if (tag == null) {
            throw new IllegalArgumentException(config.getCurrentPath() + ": 없는 아이템 묶음입니다: #" + name);
        }
        // 묶음은 순서가 정해져 있지 않으므로 이름순으로 맞춘다
        return tag.getValues().stream().sorted(Comparator.comparing(Enum::name)).toList();
    }

    public static Material material(ConfigurationSection config, String name) {
        Material material = Material.matchMaterial(name);
        if (material == null || !material.isItem() || material.isAir()) {
            throw new IllegalArgumentException(config.getCurrentPath() + ": 없는 아이템입니다: " + name);
        }
        return material;
    }

    public static ConfigurationSection section(ConfigurationSection parent, String name) {
        ConfigurationSection section = parent.getConfigurationSection(name);
        if (section == null) {
            String path = parent.getCurrentPath();
            throw new IllegalArgumentException((path == null || path.isEmpty() ? "" : path + ".") + name + " 설정이 없습니다.");
        }
        return section;
    }
}

package kr.kkori.rpg.gear;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/** 능력치를 붙이고 강화할 수 있는 장비의 종류 */
public enum GearType {
    WEAPON(List.of("_SWORD", "_AXE", "_SPEAR")),
    ARMOR(List.of("_HELMET", "_CHESTPLATE", "_LEGGINGS", "_BOOTS"));

    private final List<String> suffixes;

    GearType(List<String> suffixes) {
        this.suffixes = suffixes;
    }

    /** 재료 이름 뒤에 붙여 아이템 이름을 만드는 부분 */
    List<String> suffixes() {
        return suffixes;
    }

    /** @return 장비가 아니면 null */
    public static GearType of(ItemStack item) {
        return item == null || item.isEmpty() ? null : of(item.getType());
    }

    /** @return 장비가 아니면 null */
    public static GearType of(Material material) {
        switch (material) {
            case BOW, CROSSBOW, TRIDENT, MACE -> {
                return WEAPON;
            }
            default -> {
                for (GearType type : values()) {
                    if (type.suffixes.stream().anyMatch(material.name()::endsWith)) {
                        return type;
                    }
                }
                return null;
            }
        }
    }
}

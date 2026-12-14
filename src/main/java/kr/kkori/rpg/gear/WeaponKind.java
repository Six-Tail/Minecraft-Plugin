package kr.kkori.rpg.gear;

import org.bukkit.Material;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * 스킬이 있는 무기의 종류. 대검, 단검, 지팡이는 같은 재료의 검에 다른 모양과 능력치를 입힌 것이다.
 * 이름이 이미지(kkori:weapon/재료_종류)와 설정 파일에 쓰인다.
 */
public enum WeaponKind {
    SWORD("검", false),
    GREATSWORD("대검", true),
    DAGGER("단검", true),
    SPEAR("창", false),
    BOW("활", false),
    STAFF("지팡이", true);

    /** 재료. 검의 공격력은 {@link #attack}이다. */
    private enum Tier {
        WOODEN("나무", 4), GOLDEN("금", 4), STONE("돌", 5), COPPER("구리", 5),
        IRON("철", 6), DIAMOND("다이아몬드", 7), NETHERITE("네더라이트", 8);

        private final String label;
        private final int attack;

        Tier(String label, int attack) {
            this.label = label;
            this.attack = attack;
        }

        private static Tier of(Material sword) {
            return valueOf(sword.name().replace("_SWORD", ""));
        }
    }

    private static final String SWORD_SUFFIX = "_SWORD";

    private final String label;
    private final boolean custom;

    WeaponKind(String label, boolean custom) {
        this.label = label;
        this.custom = custom;
    }

    public static Optional<WeaponKind> find(String text) {
        return Arrays.stream(values())
                .filter(kind -> kind.label.equals(text) || kind.name().equalsIgnoreCase(text)).findFirst();
    }

    /** 바닐라 무기의 종류. 스킬이 없는 무기면 null */
    static WeaponKind ofVanilla(Material material) {
        String name = material.name();
        return name.endsWith(SWORD_SUFFIX) ? SWORD : name.endsWith("_SPEAR") ? SPEAR : material == Material.BOW ? BOW : null;
    }

    static boolean isSword(Material material) {
        return material.name().endsWith(SWORD_SUFFIX);
    }

    /** 대검, 단검, 지팡이를 만들 수 있는 재료의 검 */
    static List<Material> bases() {
        return Arrays.stream(Tier.values()).filter(tier -> tier != Tier.WOODEN)
                .map(tier -> Material.valueOf(tier + SWORD_SUFFIX)).toList();
    }

    /** 설정 파일, 아이템 데이터, 리소스팩에서 쓰는 이름 */
    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String label() {
        return label;
    }

    /** 바닐라에 없는 무기인지 */
    public boolean isCustom() {
        return custom;
    }

    public boolean isRanged() {
        return this == BOW;
    }

    /** 예: 철 검 → "철 대검" */
    String label(Material sword) {
        return Tier.of(sword).label + " " + label;
    }

    /** 예: 철 검 → "iron_greatsword" */
    String model(Material sword) {
        return Tier.of(sword).name().toLowerCase(Locale.ROOT) + "_" + key();
    }

    static int attack(Material sword) {
        return Tier.of(sword).attack;
    }
}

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
    STAFF("지팡이", true),

    // 사방신 무기. 보스에게서만 얻으며 재료가 정해져 있다.
    WHITE_TIGER("백호의 도끼", "백호", Material.NETHERITE_AXE),
    VERMILION_BIRD("주작의 단검", "주작", Material.NETHERITE_SWORD),
    AZURE_DRAGON("청룡의 검", "청룡", Material.NETHERITE_SWORD),
    BLACK_TORTOISE("현무의 창", "현무", Material.NETHERITE_SWORD);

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
    private final String shortName;
    private final boolean custom;
    /** 사방신 무기의 바탕이 되는 아이템. 다른 무기는 null */
    private final Material base;

    WeaponKind(String label, boolean custom) {
        this.label = label;
        this.shortName = label;
        this.custom = custom;
        this.base = null;
    }

    WeaponKind(String label, String shortName, Material base) {
        this.label = label;
        this.shortName = shortName;
        this.custom = true;
        this.base = base;
    }

    public static Optional<WeaponKind> find(String text) {
        return Arrays.stream(values())
                .filter(kind -> kind.label.equals(text) || kind.shortName.equals(text) || kind.name().equalsIgnoreCase(text)).findFirst();
    }

    /** 바닐라 무기의 종류. 스킬이 없는 무기면 null */
    static WeaponKind ofVanilla(Material material) {
        String name = material.name();
        return name.endsWith(SWORD_SUFFIX) ? SWORD : name.endsWith("_SPEAR") ? SPEAR : material == Material.BOW ? BOW : null;
    }

    /** 재료에 따라 여러 가지로 만드는 새 무기 (대검, 단검, 지팡이) */
    static List<WeaponKind> craftable() {
        return Arrays.stream(values()).filter(kind -> kind.custom && !kind.isMythic()).toList();
    }

    /** 사방신 무기 */
    public static List<WeaponKind> mythic() {
        return Arrays.stream(values()).filter(WeaponKind::isMythic).toList();
    }

    /** 이 아이템에 입힐 수 있는 새 무기인지 */
    boolean fits(Material material) {
        return custom && (base == null ? material.name().endsWith(SWORD_SUFFIX) : material == base);
    }

    /** {@link #craftable}을 만들 수 있는 재료의 검 */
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

    /** 명령어에 쓰는 띄어쓰기 없는 이름 */
    public String shortName() {
        return shortName;
    }

    public boolean isMythic() {
        return base != null;
    }

    Material base() {
        return base;
    }

    /** 공격이 빨라 대상의 무적 시간을 줄여야 하는 무기인지 */
    public boolean isRapid() {
        return this == DAGGER || this == VERMILION_BIRD;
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
        return isMythic() ? label : Tier.of(sword).label + " " + label;
    }

    /** 예: 철 검 → "iron_greatsword" */
    String model(Material sword) {
        return isMythic() ? key() : Tier.of(sword).name().toLowerCase(Locale.ROOT) + "_" + key();
    }

    int attack(Material sword) {
        return isMythic() ? Tier.NETHERITE.attack : Tier.of(sword).attack;
    }
}

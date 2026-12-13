package kr.kkori.rpg.profile;

import org.bukkit.Material;

public enum Stat {
    STRENGTH("힘", "공격력", "%", "#FF6B5E", Material.BLAZE_POWDER),
    VITALITY("체력", "최대 체력", "", "#6BE585", Material.GOLDEN_APPLE),
    AGILITY("민첩", "이동 속도", "%", "#6EC6FF", Material.FEATHER),
    LUCK("행운", "치명타 확률", "%", "#FFD76A", Material.RABBIT_FOOT);

    private final String label;
    private final String effect;
    private final String unit;
    private final String color;
    private final Material icon;

    Stat(String label, String effect, String unit, String color, Material icon) {
        this.label = label;
        this.effect = effect;
        this.unit = unit;
        this.color = color;
        this.icon = icon;
    }

    /** 설정 파일과 데이터베이스에서 쓰는 이름 */
    public String key() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }

    public String label() {
        return label;
    }

    public String effect() {
        return effect;
    }

    public String unit() {
        return unit;
    }

    public String color() {
        return color;
    }

    public Material icon() {
        return icon;
    }
}

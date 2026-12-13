package kr.kkori.rpg.profile;

import org.bukkit.Material;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

/** 활동에 따라 따로 성장하는 분야 */
public enum Field {
    COMBAT("전투", "#FF6B5E", Material.IRON_SWORD, "몬스터에게 주는 피해 +%s%%"),
    MINING("채광", "#7FBEEF", Material.IRON_PICKAXE, "광물을 2배로 얻을 확률 %s%%"),
    GATHERING("채집", "#7EDB94", Material.WHEAT, "수확물을 2배로 얻을 확률 %s%%"),
    CRAFTING("제작", "#E0A93B", Material.CRAFTING_TABLE, "재료를 돌려받을 확률 %s%%");

    private final String label;
    private final String color;
    private final Material icon;
    private final String bonusText;

    Field(String label, String color, Material icon, String bonusText) {
        this.label = label;
        this.color = color;
        this.icon = icon;
        this.bonusText = bonusText;
    }

    /** 한글 이름이나 영문 키로 찾는다. */
    public static Optional<Field> find(String name) {
        return Arrays.stream(values())
                .filter(field -> field.label.equals(name) || field.key().equalsIgnoreCase(name)).findFirst();
    }

    /** 설정 파일과 데이터베이스에서 쓰는 이름 */
    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String label() {
        return label;
    }

    public String color() {
        return color;
    }

    public Material icon() {
        return icon;
    }

    /** 레벨 보너스 설명. %s 자리에 수치가 들어간다. */
    public String bonusText() {
        return bonusText;
    }
}

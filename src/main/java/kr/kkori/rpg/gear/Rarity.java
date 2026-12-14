package kr.kkori.rpg.gear;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

public enum Rarity {
    COMMON("일반", "#C9CEDA"),
    UNCOMMON("고급", "#6BE585"),
    RARE("희귀", "#6EC6FF"),
    EPIC("영웅", "#C58BFF"),
    LEGENDARY("전설", "#FFB03A"),
    /** 사방신 무기 전용 */
    MYTHIC("신화", "#FF5C7A");

    private final String label;
    private final String color;

    Rarity(String label, String color) {
        this.label = label;
        this.color = color;
    }

    public static Optional<Rarity> find(String text) {
        return Arrays.stream(values())
                .filter(rarity -> rarity.label.equals(text) || rarity.name().equalsIgnoreCase(text)).findFirst();
    }

    /** 설정 파일, 아이템 데이터, 리소스팩에서 쓰는 이름 */
    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String label() {
        return label;
    }

    public String color() {
        return color;
    }
}

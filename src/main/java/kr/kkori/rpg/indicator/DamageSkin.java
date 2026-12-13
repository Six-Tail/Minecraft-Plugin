package kr.kkori.rpg.indicator;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

/** 데미지 숫자의 모양. 순서와 글자 배치는 리소스팩의 font/damage.json과 같아야 한다. */
public enum DamageSkin {
    BASIC("기본", "깔끔한 흰색 숫자"),
    FIRE("불꽃", "타오르는 주황색 숫자"),
    ICE("얼음", "차가운 푸른색 숫자"),
    MAGIC("마법", "신비로운 보라색 숫자"),
    GOLD("황금", "반짝이는 금색 숫자"),
    PIXEL("도트", "옛날 게임 느낌의 숫자");

    private static final Key FONT = Key.key("kkori", "damage");
    private static final String GLYPHS = "0123456789.!";
    private static final int FIRST_GLYPH = 0xE100;
    private static final int SKIN_STEP = 32;
    private static final int CRITICAL_OFFSET = 16;
    /** 숫자 사이를 1픽셀 좁히는 공백 */
    private static final char TIGHTEN = '\uF802';

    private final String label;
    private final String description;

    DamageSkin(String label, String description) {
        this.label = label;
        this.description = description;
    }

    public static Optional<DamageSkin> find(String name) {
        return Arrays.stream(values())
                .filter(skin -> skin.label.equals(name) || skin.key().equalsIgnoreCase(name)).findFirst();
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String label() {
        return label;
    }

    public String description() {
        return description;
    }

    public Component render(double damage, boolean critical) {
        return Component.text(glyphs(damage, critical)).font(FONT);
    }

    /** 소수점 첫째 자리까지 표시한다. 치명타에는 느낌표를 붙인다. */
    String glyphs(double damage, boolean critical) {
        double rounded = Math.max(0.1, Math.round(damage * 10) / 10.0);
        String number = rounded == Math.rint(rounded) ? Long.toString((long) rounded) : Double.toString(rounded);
        int first = FIRST_GLYPH + ordinal() * SKIN_STEP + (critical ? CRITICAL_OFFSET : 0);
        StringBuilder text = new StringBuilder();
        for (char c : (critical ? number + "!" : number).toCharArray()) {
            text.append((char) (first + GLYPHS.indexOf(c))).append(TIGHTEN);
        }
        return text.toString();
    }
}

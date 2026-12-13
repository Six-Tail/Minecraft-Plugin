package kr.kkori.rpg.indicator;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.ShadowColor;

/** 체력바 그림. 조각을 이어 붙이면 월드에서 이음새가 보이므로, 채워진 정도마다 완성된 그림 한 장을 쓴다. */
final class HealthBarText {

    private static final Key FONT = Key.key("kkori", "health");
    /** 빈 막대. 그 뒤로 1단계씩 더 채워진 그림이 이어진다. */
    private static final char FIRST_LEVEL = '\uE200';
    static final int LEVELS = 48;

    private HealthBarText() {
    }

    static Component render(double health, double maxHealth) {
        double ratio = maxHealth <= 0 ? 0 : Math.clamp(health / maxHealth, 0, 1);
        return Component.text(glyph(ratio), NamedTextColor.WHITE).font(FONT).shadowColor(ShadowColor.none());
    }

    /** 살아 있으면 최소 한 단계는 채운다. */
    static char glyph(double ratio) {
        int level = ratio <= 0 ? 0 : Math.max(1, (int) Math.round(ratio * LEVELS));
        return (char) (FIRST_LEVEL + level);
    }
}

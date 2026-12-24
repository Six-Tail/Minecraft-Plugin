package kr.kkori.rpg.ui;

import kr.kkori.rpg.Text;
import kr.kkori.rpg.ui.Glyphs.Paint;
import kr.kkori.rpg.ui.Glyphs.Piece;
import kr.kkori.rpg.ui.Vitals.Fill;

import java.io.IOException;
import java.util.List;

/**
 * 핫바 위의 체력과 배고픔 막대. 바닐라의 하트와 배고픔이 있던 자리이며, 가로 좌표는 화면 가운데가 0이다.
 * {@link HudLayout}처럼 끝나면 커서를 처음 위치로 되돌린다.
 */
final class VitalsLayout {

    private static final String FONT = "hud_vitals";
    private static final String HEALTH_FRAME = "\uE100";
    private static final String FOOD_FRAME = "\uE101";
    /** 색마다 너비가 1, 2, 4, ... 64인 막대 조각이 차례로 있다. */
    private static final char BARS = '\uE110';
    private static final int BAR_PIECES = 7;

    private static final int FRAME_WIDTH = 81;
    private static final int HEALTH_X = -91;
    private static final int FOOD_X = 10;
    /** 그림 안에서 막대가 시작하는 곳. 앞에는 아이콘이 있다. */
    private static final int BAR_X = 11;
    private static final int BAR_WIDTH = 69;
    private static final int TEXT_SPACE = BAR_WIDTH - 2;

    private final Glyphs glyphs = new Glyphs("hud-vitals");

    VitalsLayout() throws IOException {
    }

    List<Piece> build(Vitals vitals) {
        Glyphs.Line line = glyphs.line();
        String health = health(vitals, false);
        String extra = extra(vitals);
        if (glyphs.width(health + extra) > TEXT_SPACE) {
            health = health(vitals, true);
        }
        bar(line, HEALTH_X, HEALTH_FRAME, vitals.healthFill(), vitals.health() / vitals.maxHealth(), health, extra);
        if (vitals.showFood()) {
            bar(line, FOOD_X, FOOD_FRAME, vitals.foodFill(), (double) vitals.food() / Vitals.MAX_FOOD,
                    vitals.food() + " / " + Vitals.MAX_FOOD, "");
        }
        line.moveTo(0);
        return line.pieces();
    }

    /** @param whole 자리가 모자라 소수점을 빼야 하는지 */
    static String health(Vitals vitals, boolean whole) {
        double health = vitals.health() > 0 ? Math.max(vitals.health(), 0.1) : 0; // 살아 있으면 0으로 보이지 않게 한다
        return whole ? "%d / %d".formatted((long) Math.ceil(health), (long) Math.ceil(vitals.maxHealth()))
                : Text.number(health) + " / " + Text.number(vitals.maxHealth());
    }

    private static String extra(Vitals vitals) {
        return vitals.absorption() > 0 ? " +" + (long) Math.ceil(vitals.absorption()) : "";
    }

    private void bar(Glyphs.Line line, int at, String frame, Fill fill, double ratio, String text, String extra) {
        line.image(at, FONT, frame, FRAME_WIDTH);
        int filled = ratio > 0 ? Math.clamp(Math.round(ratio * BAR_WIDTH), 1, BAR_WIDTH) : 0;
        int x = at + BAR_X;
        for (int bit = BAR_PIECES - 1; bit >= 0; bit--) {
            int width = 1 << bit;
            if ((filled & width) != 0) {
                line.image(x, FONT, String.valueOf((char) (BARS + fill.ordinal() * BAR_PIECES + bit)), width);
                x += width;
            }
        }
        int textX = at + BAR_X + (BAR_WIDTH - glyphs.width(text + extra)) / 2;
        line.text(textX, FONT, text, Paint.WHITE);
        if (!extra.isEmpty()) {
            line.text(textX + glyphs.width(text), FONT, extra, Paint.GOLD);
        }
    }
}

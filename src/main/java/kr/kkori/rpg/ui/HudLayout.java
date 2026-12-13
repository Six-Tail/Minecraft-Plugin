package kr.kkori.rpg.ui;

import kr.kkori.rpg.ui.Glyphs.Paint;
import kr.kkori.rpg.ui.Glyphs.Piece;

import java.util.List;

/**
 * HUD를 이루는 글자 조각의 배치. 좌표는 리소스팩의 textures/hud/panel.png 기준이며, 커서는 1/4픽셀 단위로 움직인다.
 * 마지막에 커서를 처음 위치로 되돌려 전체 너비를 0으로 만들어야 셰이더가 정확한 위치로 옮길 수 있다.
 */
public final class HudLayout {

    private static final String IMAGE_FONT = "hud";
    private static final String NAME_FONT = "hud_name";
    private static final String MONEY_FONT = "hud_money";
    private static final String PANEL = "\uE010";
    private static final String BADGE = "\uE030";
    private static final String COIN = "\uE031";
    /** 너비가 1, 2, 4, ... 64인 경험치 막대 조각의 첫 글자 */
    private static final char BAR_PIECES = '\uE020';

    private static final int PANEL_WIDTH = 160;
    private static final int FACE_X = 5;
    private static final int FACE_WIDTH = 8;
    private static final int BADGE_X = 31;
    private static final int BADGE_WIDTH = 11;
    private static final int NAME_X = 47;
    private static final int COIN_X = 47;
    private static final int COIN_WIDTH = 9;
    private static final int MONEY_X = 58;
    private static final int BAR_X = 48;
    private static final int BAR_WIDTH = 104;
    private static final int RIGHT_EDGE = 152;

    private final Glyphs glyphs;

    public HudLayout(Glyphs glyphs) {
        this.glyphs = glyphs;
    }

    /**
     * @param expRatio 현재 레벨의 경험치 진행도 (0~1)
     * @param money    소지금 표시
     * @param shortMoney money가 칸을 넘칠 때 대신 쓰는 표시
     * @param badge    투자할 포인트가 있는지
     */
    public List<Piece> build(String name, int level, double expRatio, String money, String shortMoney, boolean badge) {
        Glyphs.Line line = glyphs.line();
        line.image(0, IMAGE_FONT, PANEL, PANEL_WIDTH);
        line.face(FACE_X, IMAGE_FONT, FACE_WIDTH);
        if (badge) {
            line.image(BADGE_X, IMAGE_FONT, BADGE, BADGE_WIDTH);
        }

        String levelText = "Lv." + level;
        int levelX = RIGHT_EDGE - glyphs.width(levelText);
        line.text(levelX, NAME_FONT, levelText, Paint.GOLD);
        line.text(NAME_X, NAME_FONT, glyphs.fit(glyphs.printable(name), levelX - NAME_X - 4), Paint.WHITE);

        int filled = (int) Math.round(Math.clamp(expRatio, 0, 1) * BAR_WIDTH);
        int x = BAR_X;
        for (int bit = 6; bit >= 0; bit--) {
            int width = 1 << bit;
            if ((filled & width) != 0) {
                line.image(x, IMAGE_FONT, String.valueOf((char) (BAR_PIECES + bit)), width);
                x += width;
            }
        }

        line.image(COIN_X, IMAGE_FONT, COIN, COIN_WIDTH);
        String moneyText = glyphs.printable(money);
        if (glyphs.width(moneyText) > RIGHT_EDGE - MONEY_X) {
            moneyText = glyphs.printable(shortMoney);
        }
        line.text(MONEY_X, MONEY_FONT, moneyText, Paint.GOLD);
        line.moveTo(0);
        return line.pieces();
    }
}

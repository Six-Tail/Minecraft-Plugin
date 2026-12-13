package kr.kkori.rpg.ui;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/**
 * HUD를 이루는 글자 조각의 배치. 좌표는 리소스팩의 textures/hud/panel.png 기준이며, 커서는 1/4픽셀 단위로 움직인다.
 * 마지막에 커서를 처음 위치로 되돌려 전체 너비를 0으로 만들어야 셰이더가 정확한 위치로 옮길 수 있다.
 */
public final class HudLayout {

    public enum Paint { WHITE, GOLD, FACE }

    /** @param text 얼굴 조각이면 빈 문자열 */
    public record Piece(String font, String text, Paint paint) {
    }

    private static final String SPACE_FONT = "hud_space";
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

    /** 1픽셀을 나눈 단위 수 */
    private static final int UNITS = 4;

    /**
     * 글자 너비 (1/4픽셀 단위)
     *
     * @param advance 게임이 실제로 나아가는 너비. 항상 정수 픽셀로 올림된다.
     * @param natural 글꼴의 원래 너비. 둘의 차이는 공백으로 되돌린다.
     */
    private record Width(int advance, int natural) {
    }

    private final Map<Character, Width> widths = new HashMap<>();

    public HudLayout() throws IOException {
        Properties properties = new Properties();
        try (InputStream input = HudLayout.class.getResourceAsStream("/hud-widths.properties")) {
            properties.load(new InputStreamReader(input, StandardCharsets.UTF_8));
        }
        properties.forEach((code, value) -> {
            String[] width = ((String) value).split(",");
            widths.put((char) Integer.parseInt((String) code, 16),
                    new Width(Integer.parseInt(width[0]), Integer.parseInt(width[1])));
        });
    }

    /**
     * @param expRatio 현재 레벨의 경험치 진행도 (0~1)
     * @param money    소지금 표시
     * @param shortMoney money가 칸을 넘칠 때 대신 쓰는 표시
     * @param badge    투자할 포인트가 있는지
     */
    public List<Piece> build(String name, int level, double expRatio, String money, String shortMoney, boolean badge) {
        Cursor cursor = new Cursor();
        cursor.image(0, PANEL, PANEL_WIDTH);
        cursor.moveTo(FACE_X);
        cursor.add(new Piece(IMAGE_FONT, "", Paint.FACE), FACE_WIDTH * UNITS);
        if (badge) {
            cursor.image(BADGE_X, BADGE, BADGE_WIDTH);
        }

        String levelText = "Lv." + level;
        int levelX = RIGHT_EDGE - width(levelText);
        cursor.text(levelX, NAME_FONT, levelText, Paint.GOLD);
        cursor.text(NAME_X, NAME_FONT, fit(printable(name), levelX - NAME_X - 4), Paint.WHITE);

        int filled = (int) Math.round(Math.clamp(expRatio, 0, 1) * BAR_WIDTH);
        int x = BAR_X;
        for (int bit = 6; bit >= 0; bit--) {
            int width = 1 << bit;
            if ((filled & width) != 0) {
                cursor.image(x, String.valueOf((char) (BAR_PIECES + bit)), width);
                x += width;
            }
        }

        cursor.image(COIN_X, COIN, COIN_WIDTH);
        String moneyText = printable(money);
        if (width(moneyText) > RIGHT_EDGE - MONEY_X) {
            moneyText = printable(shortMoney);
        }
        cursor.text(MONEY_X, MONEY_FONT, moneyText, Paint.GOLD);
        cursor.moveTo(0);
        return cursor.pieces;
    }

    /** HUD 글꼴에 없는 글자는 ?로 바꾼다. */
    private String printable(String text) {
        StringBuilder result = new StringBuilder();
        text.codePoints().forEach(code ->
                result.append(code <= 0xFFFF && widths.containsKey((char) code) ? (char) code : '?'));
        return result.toString();
    }

    private String fit(String text, int maxWidth) {
        if (width(text) <= maxWidth) {
            return text;
        }
        String shortened = text;
        while (!shortened.isEmpty() && width(shortened + "..") > maxWidth) {
            shortened = shortened.substring(0, shortened.length() - 1);
        }
        return shortened + "..";
    }

    /** 글꼴의 원래 간격으로 그렸을 때의 너비. 픽셀 단위로 올림한다. */
    private int width(String text) {
        return Math.ceilDiv(text.chars().map(code -> widths.get((char) code).natural()).sum(), UNITS);
    }

    /** 커서를 distance(1/4픽셀 단위)만큼 옮기는 공백 문자. 너비가 2의 거듭제곱인 공백을 이어 붙인다. */
    private static String spaces(int distance) {
        char first = distance < 0 ? '\uF800' : '\uF810';
        int left = Math.abs(distance);
        StringBuilder spaces = new StringBuilder();
        for (int bit = 9; bit >= 0; bit--) {
            for (; left >= 1 << bit; left -= 1 << bit) {
                spaces.append((char) (first + bit));
            }
        }
        return spaces.toString();
    }

    private final class Cursor {

        private final List<Piece> pieces = new ArrayList<>();
        /** 1/4픽셀 단위 */
        private int x;

        private void add(Piece piece, int advance) {
            pieces.add(piece);
            x += advance;
        }

        /** 이미지 글자는 그림 너비보다 1픽셀 더 나아간다. */
        private void image(int at, String glyph, int width) {
            moveTo(at);
            add(new Piece(IMAGE_FONT, glyph, Paint.WHITE), (width + 1) * UNITS);
        }

        private void text(int at, String font, String text, Paint paint) {
            moveTo(at);
            StringBuilder corrected = new StringBuilder();
            int total = 0;
            for (char c : text.toCharArray()) {
                Width width = widths.get(c);
                corrected.append(c).append(spaces(width.natural() - width.advance()));
                total += width.natural();
            }
            add(new Piece(font, corrected.toString(), paint), total);
        }

        private void moveTo(int pixel) {
            int target = pixel * UNITS;
            if (target != x) {
                pieces.add(new Piece(SPACE_FONT, spaces(target - x), Paint.WHITE));
                x = target;
            }
        }
    }
}

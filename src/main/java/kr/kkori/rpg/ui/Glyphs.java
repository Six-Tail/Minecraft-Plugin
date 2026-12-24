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

/** 리소스팩의 그림 글꼴로 글자와 이미지를 원하는 가로 위치에 놓는다. 1/4픽셀 단위로 계산한다. */
public final class Glyphs {

    public enum Paint { WHITE, GOLD, FACE }

    /** @param text 얼굴 조각이면 빈 문자열 */
    public record Piece(String font, String text, Paint paint) {
    }

    private static final String SPACE_FONT = "hud_space";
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

    /** 메뉴와 왼쪽 위 HUD의 글자 */
    public Glyphs() throws IOException {
        this("hud");
    }

    /** @param name 너비가 적힌 파일의 이름. 글자 크기마다 하나씩 있다. */
    Glyphs(String name) throws IOException {
        Properties properties = new Properties();
        try (InputStream input = Glyphs.class.getResourceAsStream("/" + name + "-widths.properties")) {
            properties.load(new InputStreamReader(input, StandardCharsets.UTF_8));
        }
        properties.forEach((code, value) -> {
            String[] width = ((String) value).split(",");
            widths.put((char) Integer.parseInt((String) code, 16),
                    new Width(Integer.parseInt(width[0]), Integer.parseInt(width[1])));
        });
    }

    Line line() {
        return new Line();
    }

    /** 글꼴에 없는 글자는 ?로 바꾼다. */
    public String printable(String text) {
        StringBuilder result = new StringBuilder();
        text.codePoints().forEach(code ->
                result.append(code <= 0xFFFF && widths.containsKey((char) code) ? (char) code : '?'));
        return result.toString();
    }

    String fit(String text, int maxWidth) {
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
    int width(String text) {
        return Math.ceilDiv(text.chars().map(code -> widths.get((char) code).natural()).sum(), UNITS);
    }

    /** 커서를 distance(1/4픽셀 단위)만큼 옮기는 공백 문자. 너비가 2의 거듭제곱인 공백을 이어 붙인다. */
    private static String spaces(int distance) {
        char first = distance < 0 ? '' : '';
        int left = Math.abs(distance);
        StringBuilder spaces = new StringBuilder();
        for (int bit = 9; bit >= 0; bit--) {
            for (; left >= 1 << bit; left -= 1 << bit) {
                spaces.append((char) (first + bit));
            }
        }
        return spaces.toString();
    }

    /** 한 줄에 놓인 조각들. 커서는 0에서 시작하며, 조각을 놓을 때마다 그 위치로 옮겨 간다. */
    final class Line {

        private final List<Piece> pieces = new ArrayList<>();
        /** 1/4픽셀 단위 */
        private int x;

        List<Piece> pieces() {
            return pieces;
        }

        /** 이미지 글자는 그림 너비보다 1픽셀 더 나아간다. */
        void image(int at, String font, String glyph, int width) {
            moveTo(at);
            add(new Piece(font, glyph, Paint.WHITE), (width + 1) * UNITS);
        }

        void face(int at, String font, int width) {
            moveTo(at);
            add(new Piece(font, "", Paint.FACE), width * UNITS);
        }

        void text(int at, String font, String text, Paint paint) {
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

        void moveTo(int pixel) {
            int target = pixel * UNITS;
            if (target != x) {
                pieces.add(new Piece(SPACE_FONT, spaces(target - x), Paint.WHITE));
                x = target;
            }
        }

        private void add(Piece piece, int advance) {
            pieces.add(piece);
            x += advance;
        }
    }
}

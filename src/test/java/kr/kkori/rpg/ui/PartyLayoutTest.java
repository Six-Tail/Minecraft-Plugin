package kr.kkori.rpg.ui;

import kr.kkori.rpg.ui.PartyLayout.Member;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;
import java.util.Properties;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PartyLayoutTest {

    private static String shown(List<Glyphs.Piece> pieces) {
        return pieces.stream().map(Glyphs.Piece::text).map(text -> text.replaceAll("[\\uE000-\\uF8FF]", ""))
                .filter(text -> !text.isEmpty()).collect(Collectors.joining("|"));
    }

    @Test
    void membersAreListedUpToFour() throws Exception {
        PartyLayout layout = new PartyLayout(new Glyphs());
        assertEquals("", shown(layout.build(List.of())));
        assertEquals("Lv.12|Bob|31 / 44", shown(layout.build(List.of(new Member("Bob", 12, 31, 44, true)))));
        List<Member> many = Collections.nCopies(6, new Member("Bob", 1, 1, 1, true));
        assertEquals(PartyLayout.ROWS, shown(layout.build(many)).split("Bob", -1).length - 1);
    }

    /** 전체 너비가 0이 아니면 뒤에 오는 그림의 위치가 어긋난다. */
    @Test
    void lineReturnsToItsStartingPoint() throws Exception {
        PartyLayout layout = new PartyLayout(new Glyphs());
        for (String name : new String[] {"a", "_ggori_", "WWWWWWWWWWWWWWWW"}) {
            for (long health : new long[] {0, 1, 57, 124}) {
                for (boolean near : new boolean[] {true, false}) {
                    List<Glyphs.Piece> pieces = layout.build(Collections.nCopies(4, new Member(name, 100, health, 124, near)));
                    assertEquals(0, width(pieces));
                }
            }
        }
    }

    private static Properties widths(String name) throws IOException {
        Properties widths = new Properties();
        widths.load(new InputStreamReader(Glyphs.class.getResourceAsStream("/" + name + "-widths.properties"), StandardCharsets.UTF_8));
        return widths;
    }

    private static int width(List<Glyphs.Piece> pieces) throws IOException {
        Properties names = widths("hud");
        Properties numbers = widths("hud-vitals");
        int total = 0; // 1/4픽셀 단위
        for (Glyphs.Piece piece : pieces) {
            for (char c : piece.text().toCharArray()) {
                if (c >= 0xF800 && c <= 0xF809) {
                    total -= 1 << c - 0xF800;
                } else if (c >= 0xF810 && c <= 0xF819) {
                    total += 1 << c - 0xF810;
                } else if (c == 0xE200) {
                    total += 105 * 4;
                } else if (c >= 0xE210 && c < 0xE210 + 14) {
                    total += ((1 << (c - 0xE210) % 7) + 1) * 4;
                } else {
                    assertTrue(c < 0xE000);
                    total += Integer.parseInt((piece.font().startsWith("hud_party_health") ? numbers : names)
                            .getProperty("%04x".formatted((int) c)).split(",")[0]);
                }
            }
        }
        return total;
    }
}

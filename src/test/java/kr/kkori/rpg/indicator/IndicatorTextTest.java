package kr.kkori.rpg.indicator;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IndicatorTextTest {

    /** 리소스팩 안의 파일을 읽어 거기에 적힌 모든 글자를 모은다. */
    private static Set<Character> glyphsOf(String... fonts) throws IOException {
        Set<Character> glyphs = new HashSet<>();
        for (String font : fonts) {
            String json = packFile("assets/kkori/font/" + font + ".json");
            for (int i = json.indexOf("\\u"); i >= 0; i = json.indexOf("\\u", i + 1)) {
                glyphs.add((char) Integer.parseInt(json.substring(i + 2, i + 6), 16));
            }
        }
        return glyphs;
    }

    private static String packFile(String name) throws IOException {
        return new String(packBytes(name), StandardCharsets.UTF_8);
    }

    private static byte[] packBytes(String name) throws IOException {
        try (ZipInputStream zip = new ZipInputStream(IndicatorTextTest.class.getResourceAsStream("/resourcepack.zip"))) {
            for (ZipEntry entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                if (entry.getName().equals(name)) {
                    return zip.readAllBytes();
                }
            }
        }
        throw new IOException("리소스팩에 없음: " + name);
    }

    @Test
    void everySkinHasItsGlyphsAndIcon() throws IOException {
        Set<Character> glyphs = glyphsOf("damage", "hud_space");
        for (DamageSkin skin : DamageSkin.values()) {
            for (boolean critical : new boolean[] {false, true}) {
                for (double damage : new double[] {1234567890, 0.5}) {
                    for (char c : skin.glyphs(damage, critical).toCharArray()) {
                        assertTrue(glyphs.contains(c), skin + " " + Integer.toHexString(c));
                    }
                }
            }
            assertTrue(packFile("assets/kkori/items/skin/" + skin.key() + ".json").contains(skin.key()));
        }
    }

    @ParameterizedTest
    @CsvSource({"7, false, 7", "7.04, false, 7", "7.06, false, 7.1", "0.01, false, 0.1", "12, true, 12!", "3.25, true, 3.3!"})
    void damageIsRoundedToOneDecimal(double damage, boolean critical, String expected) {
        int first = 0xE100 + DamageSkin.ICE.ordinal() * 32 + (critical ? 16 : 0);
        StringBuilder shown = new StringBuilder();
        for (char c : DamageSkin.ICE.glyphs(damage, critical).replace("\uF802", "").toCharArray()) {
            shown.append("0123456789.!".charAt(c - first));
        }
        assertEquals(expected, shown.toString());
    }

    /** 글자 하나의 그림이 256픽셀을 넘으면 게임이 네모로 표시한다. */
    @Test
    void everyFontImageFitsTheGlyphLimit() throws IOException {
        Pattern provider = Pattern.compile("\"file\": \"kkori:([^\"]+\\.png)\".*?\"chars\": \\[(.*?)]", Pattern.DOTALL);
        for (String font : new String[] {"menu", "hud", "hud_name", "hud_money", "damage", "health"}) {
            Matcher matcher = provider.matcher(packFile("assets/kkori/font/" + font + ".json"));
            assertTrue(matcher.find(), font);
            do {
                String[] rows = matcher.group(2).strip().split("\\s*,\\s*\"");
                int columns = rows[0].replace("\"", "").replaceAll("\\\\u[0-9a-fA-F]{4}|\\\\.", "x").length();
                BufferedImage image = ImageIO.read(new ByteArrayInputStream(
                        packBytes("assets/kkori/textures/" + matcher.group(1))));
                assertTrue(image.getWidth() / columns <= 256 && image.getHeight() / rows.length <= 256,
                        matcher.group(1) + " " + image.getWidth() / columns + "x" + image.getHeight() / rows.length);
            } while (matcher.find());
        }
    }

    @Test
    void everyHealthLevelHasAnImage() throws IOException {
        Set<Character> glyphs = glyphsOf("health");
        for (int health = 0; health <= 1000; health++) {
            assertTrue(glyphs.contains(HealthBarText.glyph(health / 1000.0)));
        }
        assertEquals('\uE200', HealthBarText.glyph(0));
        assertEquals('\uE201', HealthBarText.glyph(0.0001));
        assertEquals('\uE200' + HealthBarText.LEVELS, HealthBarText.glyph(1));
    }
}

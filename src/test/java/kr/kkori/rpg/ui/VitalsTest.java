package kr.kkori.rpg.ui;

import kr.kkori.rpg.ui.Vitals.Fill;
import org.bukkit.GameMode;
import org.bukkit.attribute.Attribute;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.io.ByteArrayInputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VitalsTest {

    @AfterEach
    void tearDown() {
        if (MockBukkit.isMocked()) {
            MockBukkit.unmock();
        }
    }

    private static Vitals vitals(double health, double max, double absorption, int food) {
        return new Vitals(health, max, absorption, Fill.HEALTH, food, Fill.FOOD, true);
    }

    /** 화면에 보이는 글자만 */
    private static String shown(Vitals vitals) throws Exception {
        return new VitalsLayout(new Glyphs()).build(vitals).stream().map(Glyphs.Piece::text).collect(Collectors.joining("|"))
                .replaceAll("[\\uE000-\\uF8FF]", "").replaceAll("\\|+", "|");
    }

    @Test
    void healthAndFoodAreShownAsNumbers() throws Exception {
        assertEquals("|85 / 124|18 / 20|", shown(vitals(85, 124, 0, 18)));
        assertEquals("|19.5 / 24.4|20 / 20|", shown(vitals(19.5, 24.4, 0, 20)));
        assertEquals("|20 / 20| +8|7 / 20|", shown(vitals(20, 20, 7.5, 7)));
        assertEquals("|0.1 / 20|0 / 20|", shown(vitals(0.01, 20, 0, 0)));
        assertEquals("|0 / 20|0 / 20|", shown(vitals(0, 20, 0, 0)));
    }

    @Test
    void decimalsAreDroppedWhenThereIsNoRoom() throws Exception {
        assertEquals("|1022 / 1025| +16|20 / 20|", shown(vitals(1021.3, 1024.4, 16, 20)));
    }

    /** 전체 너비가 0이 아니면 뒤에 오는 그림과 화면 위치가 어긋난다. */
    @Test
    void lineReturnsToItsStartingPoint() throws Exception {
        VitalsLayout layout = new VitalsLayout(new Glyphs());
        for (Fill fill : Fill.values()) {
            for (double health : new double[] {0, 0.3, 7.7, 63.2, 150}) {
                for (boolean food : new boolean[] {true, false}) {
                    assertEquals(0, width(layout.build(new Vitals(health, 150, health, fill, (int) health % 21, fill, food))));
                }
            }
        }
    }

    private static int width(List<Glyphs.Piece> pieces) throws Exception {
        Properties widths = new Properties();
        widths.load(new InputStreamReader(Glyphs.class.getResourceAsStream("/hud-widths.properties"), StandardCharsets.UTF_8));
        int total = 0; // 1/4픽셀 단위
        for (Glyphs.Piece piece : pieces) {
            for (char c : piece.text().toCharArray()) {
                if (c >= 0xF800 && c <= 0xF809) {
                    total -= 1 << c - 0xF800;
                } else if (c >= 0xF810 && c <= 0xF819) {
                    total += 1 << c - 0xF810;
                } else if (c == 0xE100 || c == 0xE101) {
                    total += 82 * 4;
                } else if (c >= 0xE110 && c < 0xE110 + 7 * Fill.values().length) {
                    total += ((1 << (c - 0xE110) % 7) + 1) * 4;
                } else {
                    total += Integer.parseInt(widths.getProperty("%04x".formatted((int) c)).split(",")[0]);
                }
            }
        }
        return total;
    }

    @Test
    void vitalsFollowThePlayer() {
        PlayerMock player = MockBukkit.mock().addPlayer();
        player.setGameMode(GameMode.SURVIVAL);
        player.getAttribute(Attribute.MAX_HEALTH).setBaseValue(44);
        player.setHealth(31.5);
        player.setFoodLevel(13);
        assertEquals(new Vitals(31.5, 44, 0, Fill.HEALTH, 13, Fill.FOOD, true), Vitals.of(player));

        player.addPotionEffect(new PotionEffect(PotionEffectType.POISON, 100, 0));
        player.addPotionEffect(new PotionEffect(PotionEffectType.HUNGER, 100, 0));
        assertEquals(Fill.POISON, Vitals.of(player).healthFill());
        assertEquals(Fill.HUNGER, Vitals.of(player).foodFill());

        player.setGameMode(GameMode.CREATIVE);
        assertNull(Vitals.of(player));
    }

    /** HUD를 끄면 숫자가 나오지 않으므로 하트를 가리는 그림도 보내지 않아야 한다. */
    @Test
    void hiddenHeartsCanBeLeftOut() throws Exception {
        String hidden = "assets/minecraft/textures/gui/sprites/hud/";
        byte[] pack = Glyphs.class.getResourceAsStream("/resourcepack.zip").readAllBytes();
        byte[] visible = ResourcePackHost.without(pack, hidden);
        Set<String> expected = names(pack);
        assertTrue(expected.contains(hidden + "heart/full.png"));
        assertTrue(expected.contains(hidden + "food_full.png"));
        assertFalse(expected.contains(hidden + "heart/vehicle_full.png"));
        expected.removeIf(name -> name.startsWith(hidden));
        assertEquals(expected, names(visible));
        assertArrayEquals(visible, ResourcePackHost.without(pack, hidden));
    }

    private static Set<String> names(byte[] zip) throws Exception {
        Set<String> names = new TreeSet<>();
        try (ZipInputStream input = new ZipInputStream(new ByteArrayInputStream(zip))) {
            for (ZipEntry entry; (entry = input.getNextEntry()) != null; ) {
                names.add(entry.getName());
            }
        }
        return names;
    }
}

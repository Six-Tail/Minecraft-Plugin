package kr.kkori.rpg.ui;

import kr.kkori.rpg.book.WorldMap;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.TextColor;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class MapMenuTest {

    @Test
    void barsRebuildThePictureAndEveryRowReturnsToTheStart() {
        int[] picture = new int[WorldMap.WIDTH * WorldMap.HEIGHT];
        Random random = new Random(3);
        for (int i = 0; i < picture.length; i++) { // 이어진 길이가 제각각이 되게 한다
            picture[i] = i % WorldMap.WIDTH != 0 && random.nextInt(9) > 0 ? picture[i - 1] : random.nextInt(0x1000000);
        }
        int[] drawn = new int[picture.length];
        Arrays.fill(drawn, -1);
        int x = 0;
        for (Component run : MapMenu.draw(picture).children()) {
            TextColor color = run.color();
            for (char c : ((TextComponent) run).content().toCharArray()) {
                if (c >= '\uF800') {
                    x -= 1 << c - '\uF800';
                    continue;
                }
                int width = 1 << (c - '\uE000') % 8;
                Arrays.fill(drawn, (c - '\uE000') / 8 * WorldMap.WIDTH + x, (c - '\uE000') / 8 * WorldMap.WIDTH + x + width, color.value());
                x += width + 1;
            }
        }
        assertEquals(0, x);
        assertArrayEquals(picture, drawn);
    }

    /** 덮개는 제목보다 위에 그려지므로 지도 창에 있으면 지도나 글자가 잘린다. */
    @Test
    void nothingCoversTheMapOrItsText() throws java.io.IOException {
        var masks = new java.util.Properties();
        try (var input = MenuMasks.class.getResourceAsStream("/menu-masks.properties")) {
            masks.load(input);
        }
        assertEquals(0, masks.stringPropertyNames().stream().filter(name -> name.startsWith("map.")).count());
    }
}

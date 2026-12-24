package kr.kkori.rpg.gear;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 갑옷은 바닐라 텍스처를 덮어쓰므로 이름과 크기 비율이 맞아야 한다. */
class ArmorArtTest {
    private static final File TEXTURES = new File("resourcepack/assets/minecraft/textures");
    private static final Map<String, String> WORN = Map.of("leather", "leather", "chainmail", "chainmail", "copper", "copper",
            "iron", "iron", "golden", "gold", "diamond", "diamond", "netherite", "netherite");

    @Test
    void everyArmorHasIconsAndWornTextures() throws IOException {
        for (Map.Entry<String, String> armor : WORN.entrySet()) {
            for (String suffix : armor.getKey().equals("leather") ? List.of("", "_overlay") : List.of("")) {
                for (String piece : List.of("helmet", "chestplate", "leggings", "boots")) {
                    BufferedImage icon = read("item/" + armor.getKey() + "_" + piece + suffix + ".png");
                    assertEquals(icon.getWidth(), icon.getHeight());
                }
                for (String layer : List.of("humanoid", "humanoid_leggings")) {
                    BufferedImage worn = read("entity/equipment/" + layer + "/" + armor.getValue() + suffix + ".png");
                    assertEquals(worn.getWidth(), worn.getHeight() * 2);
                    int unit = worn.getWidth() / 64;
                    // 모자 겹(32~64, 0~16)과 갑옷이 덮지 않는 팔뚝은 비어 있어야 피부가 보인다
                    assertEquals(0, worn.getRGB(44 * unit, 10 * unit) >>> 24);
                    assertEquals(0, worn.getRGB(45 * unit, 30 * unit) >>> 24);
                }
            }
        }
    }

    private static BufferedImage read(String path) throws IOException {
        File file = new File(TEXTURES, path);
        assertTrue(file.isFile(), path);
        return ImageIO.read(file);
    }
}

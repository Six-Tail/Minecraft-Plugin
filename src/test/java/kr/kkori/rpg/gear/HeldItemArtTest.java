package kr.kkori.rpg.gear;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** 게임은 가장자리 픽셀의 투명도로 옆면을 만든다. 손에 드는 그림에 반투명한 픽셀이 있으면 옆면이 줄무늬처럼 비친다. */
class HeldItemArtTest {
    private static final Path ASSETS = Path.of("resourcepack/assets");
    private static final Pattern MODEL = Pattern.compile("\"model\": \"kkori:(item/[^\"]+)\"");

    @Test
    void heldPicturesHaveNoTranslucentPixels() throws IOException {
        List<Path> pictures;
        try (Stream<Path> files = Files.walk(ASSETS.resolve("kkori/textures/item"))) {
            pictures = files.filter(file -> {
                String name = file.getFileName().toString();
                boolean weapon = file.getParent().endsWith("weapon") && !name.matches(".*_(icon|aura|flame)\\.png");
                return name.endsWith(".png") && (weapon || name.endsWith("_solid.png"));
            }).toList();
        }
        assertTrue(pictures.size() >= 80, "그림 " + pictures.size() + "장");
        for (Path picture : pictures) {
            BufferedImage image = ImageIO.read(picture.toFile());
            for (int argb : image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth())) {
                int alpha = argb >>> 24;
                assertTrue(alpha == 0 || alpha == 255, picture + "에 반투명한 픽셀이 있습니다");
            }
        }
    }

    @Test
    void everyItemModelExists() throws IOException {
        try (Stream<Path> files = Stream.concat(Files.walk(ASSETS.resolve("kkori/items")), Files.walk(ASSETS.resolve("minecraft/items")))) {
            for (Path file : files.filter(Files::isRegularFile).toList()) {
                String json = Files.readString(file);
                Matcher models = MODEL.matcher(json);
                while (models.find()) {
                    assertTrue(Files.isRegularFile(ASSETS.resolve("kkori/models/" + models.group(1) + ".json")), file + ": " + models.group(1));
                }
            }
        }
        for (String held : List.of("reset_scroll", "talent_scroll", "book/closed")) {
            assertTrue(Files.readString(ASSETS.resolve("kkori/items/" + held + ".json")).contains(held + "_solid"));
        }
    }
}

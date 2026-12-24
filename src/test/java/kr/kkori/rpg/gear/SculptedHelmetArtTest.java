package kr.kkori.rpg.gear;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** 게임은 좌표가 -16~32를 벗어난 모델을 통째로 거부한다. */
class SculptedHelmetArtTest {

    @Test
    void everyFaceStaysInsideTheModelLimits() throws IOException {
        JsonObject model = JsonParser.parseString(Files.readString(
                Path.of("resourcepack/assets/kkori/models/item/armor/netherite_helmet.json"))).getAsJsonObject();
        assertTrue(model.getAsJsonArray("elements").size() < 1500, "여러 명이 써도 느려지지 않아야 한다");
        for (JsonElement element : model.getAsJsonArray("elements")) {
            for (String corner : new String[]{"from", "to"}) {
                within(element.getAsJsonObject().getAsJsonArray(corner), -16, 32);
            }
            element.getAsJsonObject().getAsJsonObject("faces").entrySet()
                    .forEach(face -> within(face.getValue().getAsJsonObject().getAsJsonArray("uv"), 0, 16));
        }
    }

    private static void within(Iterable<JsonElement> values, double min, double max) {
        values.forEach(value -> assertTrue(value.getAsDouble() >= min && value.getAsDouble() <= max, value.toString()));
    }
}

package kr.kkori.kingdom.village;

import kr.kkori.kingdom.need.Need;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.io.StringReader;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VillagesTest {

    private static final String CONFIG = """
            villages:
              max-counted-residents: 4
              stages:
                camp: {icon: CAMPFIRE, claims: 9}
                hamlet: {icon: OAK_DOOR, claims: 16, needs: {wood: {amount: 10, items: [OAK_LOG]}, stone: {amount: 4, items: [STONE]}}}
                city: {icon: BELL, claims: 30, needs: {wood: {amount: 20, items: [OAK_LOG]}}}
            """;

    private final UUID moon = UUID.randomUUID();
    private Stages stages;
    private Villages villages;

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
        stages = read(CONFIG);
        villages = new Villages(stages);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    private static Stages read(String text) {
        return Stages.read(YamlConfiguration.loadConfiguration(new StringReader(text)), 1);
    }

    private Need need(String key) {
        return villages.next(moon).needs().stream().filter(need -> need.key().equals(key)).findFirst().orElseThrow();
    }

    @Test
    void amountFollowsTheNumberOfResidents() {
        assertEquals(10, villages.needed(need("wood"), 1));
        assertEquals(30, villages.needed(need("wood"), 3));
        assertEquals(40, villages.needed(need("wood"), 20)); // 네 명까지만 센다
    }

    @Test
    void villageGrowsWhenEverythingIsDonated() {
        Need wood = need("wood");
        assertEquals(30, villages.donate(moon, wood, 64, 3));
        assertEquals(0, villages.donate(moon, wood, 64, 3));
        assertNull(villages.grow(moon, 3));
        assertEquals(0.5, villages.progress(moon, 3));
        assertEquals(12, villages.donate(moon, need("stone"), 64, 3));

        assertEquals("hamlet", villages.grow(moon, 3).key());
        assertEquals(16, villages.stage(moon).claims());
        assertEquals(0, villages.donated(moon, need("wood"), 3)); // 다음 단계는 처음부터 모은다
        assertEquals(0, villages.donate(moon, wood, 5, 3)); // 지난 단계의 재료는 받지 않는다
    }

    @Test
    void villageCanGrowWhenResidentsLeave() {
        villages.donate(moon, need("wood"), 10, 2);
        villages.donate(moon, need("stone"), 4, 2);
        assertNull(villages.grow(moon, 2));
        assertEquals("hamlet", villages.grow(moon, 1).key());
    }

    @Test
    void grownVillageTakesNothingMore() {
        villages.donate(moon, need("wood"), 10, 1);
        villages.donate(moon, need("stone"), 4, 1);
        villages.grow(moon, 1);
        Need wood = need("wood");
        villages.donate(moon, wood, 20, 1);
        villages.grow(moon, 1);

        assertNull(villages.next(moon));
        assertEquals(1, villages.progress(moon, 1));
        assertEquals(0, villages.donate(moon, wood, 1, 1));
        assertNull(villages.grow(moon, 1));
    }

    @Test
    void growthIsReadBack() {
        villages.donate(moon, need("wood"), 10, 1);
        villages.donate(moon, need("stone"), 4, 1);
        villages.grow(moon, 1);
        villages.donate(moon, need("wood"), 7, 1);

        Villages loaded = new Villages(stages);
        loaded.load(YamlConfiguration.loadConfiguration(new StringReader(villages.saveText())));
        assertEquals("hamlet", loaded.stage(moon).key());
        assertEquals(7, loaded.donated(moon, need("wood"), 1));

        loaded.forget(moon);
        assertEquals("camp", loaded.stage(moon).key());
    }

    @Test
    void wrongStagesAreRejected() {
        assertTrue(message(CONFIG.replace("claims: 30", "claims: 16")).contains("villages.stages.city.claims"));
        assertTrue(message("villages: {stages: {a: {icon: STONE, claims: 3}, b: {icon: STONE, claims: 4}}}").contains("needs"));
        assertThrows(IllegalArgumentException.class, () -> villages.load(
                YamlConfiguration.loadConfiguration(new StringReader(moon + ": {stage: nowhere}"))));
    }

    private static String message(String text) {
        return assertThrows(IllegalArgumentException.class, () -> read(text)).getMessage();
    }
}

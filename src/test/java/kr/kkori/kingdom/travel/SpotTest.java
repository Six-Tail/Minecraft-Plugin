package kr.kkori.kingdom.travel;

import org.bukkit.Location;
import org.bukkit.World;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class SpotTest {

    private World world;

    @BeforeEach
    void setUp() {
        world = MockBukkit.mock().addSimpleWorld("world");
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void savedSpotIsReadBack() {
        Location at = new Location(world, 12.5, -60, -3.25, 90, -12.5f);
        assertEquals(at, Spot.load(Spot.save(at)));
    }

    @Test
    void unreadableSpotIsIgnored() {
        assertNull(Spot.load(null));
        assertNull(Spot.load(""));
        assertNull(Spot.load("minecraft:nowhere;0;0;0;0;0"));
        assertNull(Spot.load(world.getKey() + ";x;0;0;0;0"));
        assertNull(Spot.load(world.getKey() + ";0;0"));
    }
}

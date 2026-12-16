package kr.kkori.rpg.skill;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ExitTest {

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
    void savedExitIsReadBack() {
        Exit exit = new Exit(GameMode.ADVENTURE, true, false, new Location(world, 12.5, -60, -3.25, 90, -12.5f));

        assertEquals(exit, Exit.load(exit.save()));
    }

    @Test
    void unreadableExitIsIgnored() {
        assertNull(Exit.load(""));
        assertNull(Exit.load("SURVIVAL;false;false;not-a-world;0;0;0;0;0"));
        assertNull(Exit.load("SURVIVAL;false;false;00000000-0000-0000-0000-000000000000;0;0;0;0;0"));
    }
}

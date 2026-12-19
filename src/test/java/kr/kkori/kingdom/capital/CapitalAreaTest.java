package kr.kkori.kingdom.capital;

import kr.kkori.kingdom.SaveFile;
import kr.kkori.kingdom.need.Need;
import kr.kkori.kingdom.travel.Places;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.io.StringReader;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CapitalAreaTest {

    /** 잠긴 땅과 열린 땅을 기억만 하는 가짜 */
    private static final class FakeLand implements CapitalLand {

        private final UUID id = UUID.randomUUID();
        private Set<Plot> claimed = Set.of();
        private Set<Plot> open = Set.of();
        private boolean refuses;

        @Override
        public UUID claim(UUID old, String name, Location center, Set<Plot> plots, Player admin) throws Refused {
            if (refuses) {
                throw new Refused("겹칩니다");
            }
            claimed = plots;
            return id;
        }

        @Override
        public boolean owns(UUID town, World world, Set<Plot> plots) {
            return id.equals(town) && claimed.containsAll(plots);
        }

        @Override
        public void open(UUID town, Set<Plot> plots) {
            open = plots;
        }
    }

    private static final Need STONE = new Need("stone", "돌", 1, List.of(Material.STONE));

    private final FakeLand land = new FakeLand();
    private final Places places = new Places();
    private Capital capital;
    private CapitalArea area;
    private PlayerMock admin;

    @BeforeEach
    void setUp(@TempDir Path folder) {
        ServerMock server = MockBukkit.mock();
        World world = server.addSimpleWorld("world");
        Plugin plugin = MockBukkit.createMockPlugin();
        capital = new Capital(List.of(goal("plaza"), goal("castle")));
        YamlConfiguration config = YamlConfiguration.loadConfiguration(new StringReader("capital-land: {name: 수도, radius: 2, zone-radius: 1}"));
        area = new CapitalArea(plugin, config, capital, places, new SaveFile(plugin, folder.resolve("places.yml"), places::saveText), land);
        area.sync();
        admin = server.addPlayer("Admin");
        admin.teleport(new Location(world, 100, 10, 100)); // 땅 6,6
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    private static Goal goal(String key) {
        return new Goal(key, key, "", "", Material.STONE, List.of(STONE), List.of());
    }

    private void gather() {
        capital.donate(STONE, Material.STONE, 1, admin.getUniqueId(), "Admin");
        area.sync();
    }

    @Test
    void zoneOpensOnlyWhileBuilding() {
        area.establish(admin, area.radius());
        assertEquals(25, land.claimed.size());
        area.setZone(admin, area.zoneRadius());
        assertTrue(land.open.isEmpty());

        gather();
        assertEquals(Plot.square(new Plot(6, 6), 1), land.open);
        assertEquals("x 104, z 104", area.zoneText());

        capital.complete();
        area.sync();
        assertTrue(land.open.isEmpty());
        assertNull(area.zoneText()); // 다음 건물은 구역을 새로 정해야 한다
    }

    @Test
    void zoneMustBeInsideTheCapital() {
        area.setZone(admin, 1);
        assertTrue(places.zones().isEmpty());
        area.establish(admin, 2);
        admin.teleport(admin.getLocation().add(32, 0, 0));
        area.setZone(admin, 1);
        assertTrue(places.zones().isEmpty());
        area.setZone(admin, 0);
        assertEquals(Set.of(new Plot(8, 6)), places.zones().get("plaza"));
    }

    @Test
    void movingTheCapitalDropsZonesLeftOutside() {
        area.establish(admin, 2);
        area.setZone(admin, 1);
        gather();
        admin.teleport(admin.getLocation().add(320, 0, 0));
        area.establish(admin, 2);
        assertTrue(places.zones().isEmpty());
        assertTrue(land.open.isEmpty());
    }

    @Test
    void refusedLandChangesNothing() {
        land.refuses = true;
        area.establish(admin, 2);
        assertNull(places.capital());
        assertNull(places.capitalTown());
    }

    @Test
    void placesAreReadBack() {
        area.establish(admin, 2);
        area.setZone(admin, 1);
        Places loaded = new Places();
        loaded.load(YamlConfiguration.loadConfiguration(new StringReader(places.saveText())));
        assertEquals(places.capital(), loaded.capital());
        assertEquals(land.id, loaded.capitalTown());
        assertEquals(places.zones(), loaded.zones());
    }
}

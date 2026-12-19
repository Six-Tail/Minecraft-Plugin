package kr.kkori.kingdom;

import kr.kkori.kingdom.capital.Capital;
import kr.kkori.kingdom.capital.Capital.Phase;
import kr.kkori.kingdom.capital.CapitalService;
import kr.kkori.kingdom.capital.Goal;
import kr.kkori.kingdom.capital.Goals;
import kr.kkori.kingdom.need.Need;
import kr.kkori.kingdom.village.Stages;
import kr.kkori.kingdom.village.Villages;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KingdomPluginTest {

    private ServerMock server;
    private CapitalService service;
    private Capital capital;
    private PlayerMock alice;
    private PlayerMock bob;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        service = MockBukkit.loadWithConfig(KingdomPlugin.class, config("""
                amount-scale: 1.0
                resource-world: {enabled: false}
                market: {prices: [EMERALD]}
                travel: {warmup: 3, capital-after: plaza}
                goals:
                  plaza:
                    name: 광장
                    icon: BELL
                    needs:
                      stone: {label: 돌, amount: 100, items: [STONE, COBBLESTONE]}
                      light: {label: 조명, amount: 10, items: [LANTERN]}
                  castle:
                    name: 왕성
                    icon: STONE
                    needs:
                      stone: {label: 돌, amount: 5, items: [STONE]}
                villages: {max-counted-residents: 8, stages: {camp: {icon: STONE, claims: 9}}}
                """)).service();
        capital = service.capital();
        alice = server.addPlayer("Alice");
        bob = server.addPlayer("Bob");
        // MockBukkit은 창을 열지 않은 플레이어의 위쪽 보관함을 null로 돌려준다
        alice.openInventory(alice.getEnderChest());
        bob.openInventory(bob.getEnderChest());
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    private static YamlConfiguration config(String text) {
        return YamlConfiguration.loadConfiguration(new StringReader(text));
    }

    private Need need(String key) {
        return capital.current().needs().stream().filter(need -> need.key().equals(key)).findFirst().orElseThrow();
    }

    private static int count(PlayerMock player, Material material) {
        return Arrays.stream(player.getInventory().getStorageContents()).filter(Objects::nonNull)
                .filter(item -> item.getType() == material).mapToInt(ItemStack::getAmount).sum();
    }

    private void gatherPlaza() {
        alice.getInventory().addItem(new ItemStack(Material.STONE, 64), new ItemStack(Material.STONE, 36));
        bob.getInventory().addItem(new ItemStack(Material.LANTERN, 10));
        service.donate(alice, need("stone"), Integer.MAX_VALUE);
        service.donate(bob, need("light"), Integer.MAX_VALUE);
    }

    @Test
    void donationTakesOnlyWhatIsNeeded() {
        alice.getInventory().addItem(new ItemStack(Material.STONE, 64), new ItemStack(Material.COBBLESTONE, 64));

        assertEquals(64, service.donate(alice, need("stone"), 64));
        assertEquals(64, count(alice, Material.STONE) + count(alice, Material.COBBLESTONE));
        assertEquals(36, service.donate(alice, need("stone"), Integer.MAX_VALUE));
        assertEquals(28, count(alice, Material.STONE) + count(alice, Material.COBBLESTONE));
        assertEquals(0, service.donate(alice, need("stone"), Integer.MAX_VALUE));
        assertEquals(100, capital.stock().values().stream().mapToInt(Integer::intValue).sum());
    }

    @Test
    void specialItemsAreNotDonated() {
        ItemStack named = new ItemStack(Material.STONE, 5);
        named.editMeta(meta -> meta.displayName(Component.text("기념석")));
        alice.getInventory().addItem(named);

        assertEquals(0, service.donate(alice, need("stone"), Integer.MAX_VALUE));
        assertEquals(5, count(alice, Material.STONE));
    }

    @Test
    void warehouseOpensOnlyWhileBuilding() {
        alice.getInventory().addItem(new ItemStack(Material.STONE, 64));
        service.donate(alice, need("stone"), Integer.MAX_VALUE);
        assertEquals(0, service.take(alice, Material.STONE, 1));

        alice.getInventory().addItem(new ItemStack(Material.STONE, 36));
        bob.getInventory().addItem(new ItemStack(Material.LANTERN, 10));
        service.donate(alice, need("stone"), Integer.MAX_VALUE);
        service.donate(bob, need("light"), Integer.MAX_VALUE);

        assertEquals(Phase.BUILDING, capital.phase());
        assertEquals(100, service.take(bob, Material.STONE, 9));
        assertEquals(100, count(bob, Material.STONE));
        assertNull(capital.stock().get(Material.STONE));
    }

    @Test
    void fullInventoryKeepsTheRestInTheWarehouse() {
        gatherPlaza();
        for (int slot = 0; slot < bob.getInventory().getSize(); slot++) { // MockBukkit은 갑옷 칸에도 넣는다
            bob.getInventory().setItem(slot, new ItemStack(Material.DIRT, 64));
        }
        bob.getInventory().setItem(3, new ItemStack(Material.STONE, 60));

        assertEquals(4, service.take(bob, Material.STONE, 9));
        assertEquals(96, capital.stock().get(Material.STONE));
    }

    @Test
    void leftoversCanBePutBack() {
        gatherPlaza();
        service.take(bob, Material.STONE, 1);
        int slot = bob.getInventory().first(Material.STONE);

        assertTrue(service.putBack(bob, slot));
        assertNull(bob.getInventory().getItem(slot));
        assertEquals(100, capital.stock().get(Material.STONE));
        assertEquals(List.of("Alice", "Bob"), capital.donors(capital.current()));

        bob.getInventory().setItem(0, new ItemStack(Material.DIRT, 3));
        assertFalse(service.putBack(bob, 0));
        assertEquals(3, count(bob, Material.DIRT));
    }

    @Test
    void completingOpensTheNextBuilding() {
        assertFalse(service.complete());
        gatherPlaza();
        Goal plaza = capital.current();

        assertTrue(service.complete());
        assertTrue(capital.isCompleted(plaza));
        assertEquals("castle", capital.current().key());
        assertEquals(Phase.GATHERING, capital.phase());
        assertEquals(0, service.take(alice, Material.STONE, 1));
        assertTrue(service.fill(alice));
        assertTrue(service.complete());
        assertEquals(Phase.FINISHED, capital.phase());
        assertNull(capital.current());
    }

    @Test
    void adminCommandsNeedConfirmation() {
        alice.setOp(true);
        alice.performCommand("왕국관리 채우기");
        assertEquals(Phase.GATHERING, capital.phase());
        alice.performCommand("왕국관리 채우기 확인");
        assertEquals(Phase.BUILDING, capital.phase());
        alice.performCommand("왕국관리 완공 확인");
        assertEquals("castle", capital.current().key());
        bob.performCommand("왕국관리 채우기 확인");
        assertEquals(Phase.GATHERING, capital.phase());
    }

    @Test
    void progressIsReadBack(@TempDir Path folder) throws IOException {
        gatherPlaza();
        service.take(bob, Material.STONE, 1);
        Path path = folder.resolve("capital.yml");
        SaveFile.write(path, capital.saveText());

        Capital loaded = new Capital(capital.goals());
        SaveFile.read(path, loaded::load);

        assertEquals(Phase.BUILDING, loaded.phase());
        assertEquals(capital.stock(), loaded.stock());
        assertEquals(capital.donors(capital.current()), loaded.donors(loaded.current()));
    }

    @Test
    void brokenFileIsNotIgnored(@TempDir Path folder) throws IOException {
        Path path = folder.resolve("capital.yml");
        for (String broken : List.of("stock: [", "stock: {STONE: -1}", "stock: {NOT_A_BLOCK: 3}", "donors: {plaza: {nobody: A}}")) {
            Files.writeString(path, broken);
            assertThrows(IOException.class, () -> SaveFile.read(path, new Capital(capital.goals())::load), broken);
        }
    }

    @Test
    void defaultConfigIsValid() {
        YamlConfiguration defaults = YamlConfiguration.loadConfiguration(new InputStreamReader(
                KingdomPlugin.class.getResourceAsStream("/config.yml"), StandardCharsets.UTF_8));
        List<Goal> goals = Goals.read(defaults, 1);

        assertEquals(List.of(9, 16, 30, 50, 80), new Villages(Stages.read(defaults, 1)).stages().stream().map(stage -> stage.claims()).toList());
        assertEquals(List.of("plaza", "market", "harbor", "library", "castle"), goals.stream().map(Goal::key).toList());
        assertEquals(goals.getFirst().needs().getFirst().amount() / 2, Goals.read(defaults, 0.5).getFirst().needs().getFirst().amount());
    }

    @Test
    void wrongConfigSaysWhere() {
        assertTrue(message("goals: {a: {icon: STONE, needs: {x: {amount: 1, items: [NOPE]}}}}").contains("goals.a.needs.x"));
        assertTrue(message("goals: {a: {icon: STONE, needs: {x: {amount: 0, items: [STONE]}}}}").contains("goals.a.needs.x.amount"));
        assertTrue(message("goals: {a: {icon: STONE, needs: {x: {amount: 1, items: ['#nope']}}}}").contains("#nope"));
        assertTrue(message("join-message: true").contains("goals"));
    }

    private static String message(String text) {
        return assertThrows(IllegalArgumentException.class, () -> Goals.read(config(text), 1)).getMessage();
    }
}

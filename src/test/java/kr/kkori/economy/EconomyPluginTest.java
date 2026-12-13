package kr.kkori.economy;

import kr.kkori.economy.api.EconomyApi;
import kr.kkori.economy.api.EconomyResult;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.block.BlockFace;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EconomyPluginTest {

    private ServerMock server;
    private EconomyApi economy;
    private PlayerMock alice;
    private PlayerMock bob;

    @BeforeEach
    void setUp() {
        start(0);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    private void start(long maxBalance) {
        var config = YamlConfiguration.loadConfiguration(new InputStreamReader(
                EconomyPlugin.class.getResourceAsStream("/config.yml"), StandardCharsets.UTF_8));
        config.set("max-balance", maxBalance);
        config.set("scoreboard.enabled", false); // MockBukkit이 NumberFormat을 지원하지 않음
        server = MockBukkit.mock();
        MockBukkit.loadWithConfig(EconomyPlugin.class, config);
        economy = server.getServicesManager().load(EconomyApi.class);
        assertNotNull(economy);
        alice = server.addPlayer("Alice");
        bob = server.addPlayer("Bob");
    }

    private long balance(PlayerMock player) {
        return economy.getBalance(player.getUniqueId());
    }

    private int checks(PlayerMock player) {
        return Arrays.stream(player.getInventory().getContents()).filter(Objects::nonNull)
                .filter(item -> item.getType() == Material.PAPER).mapToInt(ItemStack::getAmount).sum();
    }

    private void rightClick(PlayerMock player) {
        server.getPluginManager().callEvent(new PlayerInteractEvent(player, Action.RIGHT_CLICK_AIR,
                player.getInventory().getItemInMainHand(), null, BlockFace.SELF, EquipmentSlot.HAND));
    }

    @Test
    void newPlayerGetsStartingBalance() {
        assertEquals(1000, balance(alice));
        assertEquals("1,234,567원", economy.format(1234567));
    }

    @Test
    void payMovesMoney() {
        alice.performCommand("pay Bob 300");
        assertEquals(700, balance(alice));
        assertEquals(1300, balance(bob));
    }

    @Test
    void payRejectsSelfAndOverdraft() {
        alice.performCommand("pay Alice 300");
        alice.performCommand("pay Bob 1001");
        assertEquals(1000, balance(alice));
        assertEquals(1000, balance(bob));
        assertEquals(EconomyResult.SAME_ACCOUNT,
                economy.transfer(alice.getUniqueId(), alice.getUniqueId(), 10, "test"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"NaN", "Infinity", "-100", "0", "1.5", "1e3", "99999999999999999999", "abc", "<red>1"})
    void invalidAmountsNeverChangeBalances(String amount) {
        alice.performCommand("withdraw " + amount);
        alice.performCommand("pay Bob " + amount);
        assertEquals(1000, balance(alice));
        assertEquals(1000, balance(bob));
        assertEquals(0, checks(alice));
    }

    @Test
    void checkCanBeIssuedAndRedeemedOnce() {
        alice.performCommand("withdraw 400");
        assertEquals(600, balance(alice));
        assertEquals(1, checks(alice));

        bob.getInventory().setItemInMainHand(alice.getInventory().getItem(0));
        alice.getInventory().clear();
        rightClick(bob);
        rightClick(bob);
        assertEquals(1400, balance(bob));
        assertEquals(0, checks(bob));
    }

    @ParameterizedTest
    @CsvSource({"1,구리 동전", "99,구리 동전", "100,은 동전", "1000,푸른 지폐", "99999,초록 지폐", "100000,수표", "10000000,채권"})
    void cashLooksDifferentByAmount(long amount, String name) {
        economy.deposit(alice.getUniqueId(), 20_000_000, "test");
        alice.performCommand("withdraw " + amount);
        ItemStack cash = alice.getInventory().getItem(0);
        assertEquals(name + " " + economy.format(amount),
                PlainTextComponentSerializer.plainText().serialize(cash.getItemMeta().displayName()));
        long before = balance(alice);
        rightClick(alice);
        assertEquals(before + amount, balance(alice));
    }

    @Test
    void objectParticleFollowsFinalConsonant() {
        assertEquals("구리 동전을", design("구리 동전").asObject());
        assertEquals("푸른 지폐를", design("푸른 지폐").asObject());
        assertEquals("채권을", design("채권").asObject());
    }

    private static CashDesigns.Design design(String name) {
        return new CashDesigns.Design(1, name, "#FFFFFF", null);
    }

    @Test
    void depositCommandRedeemsEveryStack() {
        alice.performCommand("withdraw 100");
        alice.performCommand("withdraw 100");
        alice.performCommand("withdraw 250");
        alice.getInventory().setHeldItemSlot(8);
        alice.performCommand("deposit");
        assertEquals(1000, balance(alice));
        assertEquals(0, checks(alice));
    }

    @Test
    void plainPaperIsNotACheck() {
        alice.getInventory().setItemInMainHand(new ItemStack(Material.PAPER));
        rightClick(alice);
        alice.performCommand("deposit");
        assertEquals(1000, balance(alice));
        assertEquals(1, checks(alice));
    }

    @Test
    void fullInventoryDoesNotLoseMoney() {
        for (int slot = 0; slot < alice.getInventory().getSize(); slot++) {
            alice.getInventory().setItem(slot, new ItemStack(Material.DIRT, 64));
        }
        alice.performCommand("withdraw 400");
        assertEquals(1000, balance(alice));
    }

    @Test
    void maxBalanceKeepsMoneyAndChecks() {
        MockBukkit.unmock();
        start(1200);
        alice.performCommand("pay Bob 300");
        assertEquals(1000, balance(alice));
        assertEquals(1000, balance(bob));

        alice.performCommand("withdraw 300");
        bob.getInventory().setItemInMainHand(alice.getInventory().getItem(0));
        rightClick(bob);
        bob.performCommand("deposit");
        assertEquals(1000, balance(bob));
        assertEquals(1, checks(bob));
    }

    @Test
    void adminCommandsRequirePermission() {
        alice.performCommand("eco give Alice 500");
        assertEquals(1000, balance(alice));

        alice.setOp(true);
        alice.performCommand("eco give Bob 500");
        alice.performCommand("eco take Bob 200");
        assertEquals(1300, balance(bob));
        alice.performCommand("eco set Bob 0");
        assertEquals(0, balance(bob));
        alice.performCommand("eco reset Bob");
        assertEquals(1000, balance(bob));
    }

    @Test
    void apiIsSafeFromManyThreads() throws InterruptedException {
        UUID id = alice.getUniqueId();
        CountDownLatch done = new CountDownLatch(8);
        for (int i = 0; i < 8; i++) {
            Thread.ofPlatform().start(() -> {
                for (int n = 0; n < 500; n++) {
                    economy.deposit(id, 2, "test");
                    economy.withdraw(id, 1, "test");
                }
                done.countDown();
            });
        }
        done.await();
        assertEquals(1000 + 8 * 500, economy.getBalance(id));
    }

    @Test
    void apiRejectsNonPositiveAmounts() {
        assertEquals(EconomyResult.INVALID_AMOUNT, economy.deposit(alice.getUniqueId(), -5, "test"));
        assertEquals(EconomyResult.INVALID_AMOUNT, economy.withdraw(alice.getUniqueId(), 0, "test"));
        assertEquals(EconomyResult.MAX_BALANCE_EXCEEDED,
                economy.deposit(alice.getUniqueId(), Long.MAX_VALUE, "test"));
        assertFalse(economy.has(alice.getUniqueId(), 1001));
        assertTrue(economy.has(alice.getUniqueId(), 1000));
    }
}

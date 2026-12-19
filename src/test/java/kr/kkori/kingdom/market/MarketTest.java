package kr.kkori.kingdom.market;

import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.io.StringReader;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MarketTest {

    private final UUID village = UUID.randomUUID();
    private final UUID mayor = UUID.randomUUID();
    private Market market;
    private PlayerMock player;

    @BeforeEach
    void setUp() {
        player = MockBukkit.mock().addPlayer();
        market = new Market();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    private Offer breadForIron() {
        Offer offer = new Offer(new ItemStack(Material.BREAD, 30), 8, new ItemStack(Material.IRON_INGOT), 3);
        market.shop(village, mayor).offers().add(offer);
        return offer;
    }

    @Test
    void tradesAreLimitedByStockAndRoom() {
        Offer offer = breadForIron();
        assertEquals(0, offer.left());
        assertEquals(20, offer.addStock(20));
        assertEquals(2, offer.left());
        offer.traded(2);
        assertEquals(4, offer.stock());
        assertEquals(6, offer.earned());
        assertEquals(Offer.MAX_STOCK - 4, offer.addStock(Integer.MAX_VALUE));
        assertEquals(0, offer.addStock(1));
    }

    @Test
    void strangeOffersAreRejected() {
        ItemStack bread = new ItemStack(Material.BREAD);
        assertThrows(IllegalArgumentException.class, () -> new Offer(bread, 0, bread, 1));
        assertThrows(IllegalArgumentException.class, () -> new Offer(bread, 1, bread, 65));
        assertThrows(IllegalArgumentException.class, () -> new Offer(ItemStack.empty(), 1, bread, 1));
    }

    @Test
    void bagCountsAndMovesItems() {
        ItemStack bread = new ItemStack(Material.BREAD);
        player.getInventory().setItem(0, new ItemStack(Material.BREAD, 50));
        player.getInventory().setItem(5, new ItemStack(Material.BREAD, 10));
        assertEquals(60, Bag.count(player, bread));
        assertEquals(14 + 54 + 34 * 64, Bag.room(player, bread));
        Bag.remove(player, bread, 55);
        assertNull(player.getInventory().getItem(0));
        assertEquals(5, player.getInventory().getItem(5).getAmount());
        Bag.add(player, bread, 130);
        assertEquals(135, Bag.count(player, bread));
    }

    @Test
    void itemsOfALostVillageAreKeptForTheMayor() {
        Offer offer = breadForIron();
        offer.addStock(100);
        offer.traded(5); // 빵 60개가 남고 철 15개를 벌었다
        Market.Stall stall = new Market.Stall("spot", village);
        market.stalls().add(stall);

        market.close(village);

        assertNull(stall.village());
        assertEquals(0, market.offers(village).size());
        assertEquals(2, market.keptFor(mayor));
        assertEquals(75, market.takeKept(mayor).stream().mapToInt(ItemStack::getAmount).sum());
        assertEquals(0, market.keptFor(mayor));
    }

    @Test
    void emptyMarketIsReadBack() {
        market.stalls().add(new Market.Stall("minecraft:world;1;2;3;0;0", village));
        market.stalls().add(new Market.Stall("minecraft:world;4;5;6;0;0", null));
        Market loaded = new Market();
        loaded.load(YamlConfiguration.loadConfiguration(new StringReader(market.saveText())));
        assertEquals(2, loaded.stalls().size());
        assertEquals(village, loaded.stalls().getFirst().village());
        assertNull(loaded.stalls().getLast().village());
    }
}

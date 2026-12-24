package kr.kkori.rpg.book;

import kr.kkori.rpg.book.Whispers.Message;
import kr.kkori.rpg.party.Parties;
import kr.kkori.rpg.party.PartySettings;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MagicBookTest {

    private long now;
    private ServerMock server;
    private Plugin plugin;
    private WorldMock world;
    private Parties parties;
    private Quiet quiet;
    private Whispers whispers;
    private Teleports teleports;
    private PlayerMock alice;
    private PlayerMock bob;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        plugin = MockBukkit.createMockPlugin();
        world = server.addSimpleWorld("world");
        parties = new Parties(new PartySettings(3, 48, 30, 60, false), () -> now);
        quiet = new Quiet(plugin, parties);
        whispers = new Whispers(quiet);
        teleports = new Teleports(plugin, new TeleportSettings(60, 3, 60, 10), quiet, () -> now);
        server.getPluginManager().registerEvents(teleports, plugin);
        alice = join("Alice", 0);
        bob = join("Bob", 50);
    }

    private PlayerMock join(String name, int x) {
        PlayerMock player = server.addPlayer(name);
        player.teleport(new Location(world, x + 0.5, 5, 0.5));
        return player;
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    /** 그동안 받은 말을 모두 이어 붙인다. */
    private static String heard(PlayerMock player) {
        StringBuilder heard = new StringBuilder();
        for (var message = player.nextComponentMessage(); message != null; message = player.nextComponentMessage()) {
            heard.append(PlainTextComponentSerializer.plainText().serialize(message)).append('\n');
        }
        return heard.toString();
    }

    private void accept() {
        teleports.request(alice, bob);
        teleports.answer(bob, "alice", true);
    }

    @Test
    void bookIsRecognisedAndFoundInEitherHand() {
        MagicBook book = new MagicBook(plugin, true);
        assertFalse(book.isBook(new ItemStack(Material.RECOVERY_COMPASS)));
        assertFalse(book.isMap(book.create()));
        assertNull(book.hand(alice));
        alice.getInventory().setItemInOffHand(book.create());
        assertEquals(EquipmentSlot.OFF_HAND, book.hand(alice));
        alice.getInventory().setItemInMainHand(book.create());
        assertEquals(EquipmentSlot.HAND, book.hand(alice));
    }

    @Test
    void whispersAreKeptForBothSidesAndCountedUntilRead() {
        assertTrue(whispers.send(alice, bob, "  안녕 <red>%s 100% §c빨강\n둘째 줄 "));
        String text = "안녕 <red>%s 100% c빨강 둘째 줄";
        assertTrue(heard(bob).contains("Alice: " + text));
        assertEquals(1, whispers.unread(bob.getUniqueId()));
        assertEquals(0, whispers.unread(alice.getUniqueId()));
        assertEquals(alice.getUniqueId(), whispers.lastSender(bob.getUniqueId()));
        assertEquals(List.of(new Message(false, text)), whispers.read(bob.getUniqueId(), alice.getUniqueId()));
        assertEquals(List.of(new Message(true, text)), whispers.read(alice.getUniqueId(), bob.getUniqueId()));
        assertEquals(0, whispers.unread(bob.getUniqueId()));
        assertFalse(whispers.send(alice, bob, " \n "));
        assertFalse(whispers.send(alice, alice, "혼잣말"));
        for (int i = 0; i < 30; i++) {
            whispers.send(alice, bob, "가".repeat(500));
        }
        List<Message> kept = whispers.read(bob.getUniqueId(), alice.getUniqueId());
        assertEquals(Whispers.KEPT, kept.size());
        assertEquals(Whispers.MAX_LENGTH, kept.getFirst().text().length());
    }

    @Test
    void quietPlayerHearsOnlyPartyMembers() {
        quiet.toggle(bob);
        assertFalse(whispers.send(alice, bob, "안녕"));
        teleports.request(alice, bob);
        assertTrue(teleports.requesters(bob).isEmpty());
        parties.invite(bob.getUniqueId(), alice.getUniqueId());
        parties.accept(alice, bob);
        assertTrue(whispers.send(alice, bob, "안녕"));
        quiet.toggle(bob);
        assertFalse(quiet.isOn(bob));
    }

    @Test
    void acceptedRequestMovesTheRequesterAfterStandingStill() {
        accept();
        server.getScheduler().performTicks(50);
        assertEquals(0, alice.getLocation().getBlockX());
        server.getScheduler().performTicks(20);
        assertEquals(50, alice.getLocation().getBlockX());
        heard(alice);
        teleports.request(alice, bob);
        assertTrue(heard(alice).contains("60초 뒤에"));
        now += 60_000;
        teleports.request(alice, bob);
        assertEquals(List.of(alice), teleports.requesters(bob));
    }

    @Test
    void movingDamageOrLeavingCancelsTheMove() {
        accept();
        server.getScheduler().performTicks(10);
        alice.teleport(alice.getLocation().add(2, 0, 0));
        server.getScheduler().performTicks(80);
        assertEquals(2, alice.getLocation().getBlockX());

        accept();
        DamageSource fall = DamageSource.builder(DamageType.PLAYER_ATTACK).withCausingEntity(bob).withDirectEntity(bob).build();
        new EntityDamageByEntityEvent(bob, alice, DamageCause.ENTITY_ATTACK, fall, 1).callEvent();
        server.getScheduler().performTicks(80);
        assertEquals(2, alice.getLocation().getBlockX());
        heard(alice);
        teleports.request(alice, bob);
        assertTrue(heard(alice).contains("싸우는 중"));

        now += 10_000;
        accept();
        bob.disconnect();
        server.getScheduler().performTicks(80);
        assertEquals(2, alice.getLocation().getBlockX());
    }

    @Test
    void requestsExpireAndCanBeDeclined() {
        teleports.request(alice, bob);
        teleports.answer(bob, null, false);
        assertTrue(heard(alice).contains("거절"));
        teleports.request(alice, bob);
        now += 60_000;
        teleports.answer(bob, null, true);
        assertTrue(heard(bob).contains("시간이 지났습니다"));
    }

    @Test
    void hostInTheAirIsNotAPlaceToArrive() {
        accept();
        bob.teleport(new Location(world, 50.5, 60, 0.5));
        heard(alice);
        server.getScheduler().performTicks(80);
        assertTrue(heard(alice).contains("공중"));
        assertEquals(0, alice.getLocation().getBlockX());
    }
}

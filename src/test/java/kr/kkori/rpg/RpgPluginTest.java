package kr.kkori.rpg;

import kr.kkori.economy.api.EconomyApi;
import kr.kkori.economy.api.EconomyResult;
import kr.kkori.rpg.combat.CombatListener;
import kr.kkori.rpg.combat.StatEffects;
import kr.kkori.rpg.profile.Profile;
import kr.kkori.rpg.profile.ProfileService;
import kr.kkori.rpg.profile.ProfileStore;
import kr.kkori.rpg.profile.Stat;
import kr.kkori.rpg.ui.ResourcePackHost;
import org.bukkit.Location;
import org.bukkit.attribute.Attribute;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Cow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Zombie;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.plugin.ServicePriority;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RpgPluginTest {

    private static final class FakeEconomy implements EconomyApi {

        private final Map<UUID, Long> balances = new HashMap<>();

        @Override
        public long getBalance(UUID playerId) {
            return balances.getOrDefault(playerId, 0L);
        }

        @Override
        public EconomyResult deposit(UUID playerId, long amount, String reason) {
            balances.merge(playerId, amount, Long::sum);
            return EconomyResult.SUCCESS;
        }

        @Override
        public EconomyResult withdraw(UUID playerId, long amount, String reason) {
            throw new UnsupportedOperationException();
        }

        @Override
        public EconomyResult transfer(UUID fromId, UUID toId, long amount, String reason) {
            throw new UnsupportedOperationException();
        }

        @Override
        public String format(long amount) {
            return amount + "원";
        }
    }

    @TempDir
    Path folder;

    private final FakeEconomy economy = new FakeEconomy();
    private YamlConfiguration config;
    private ServerMock server;
    private PlayerMock player;
    private ProfileStore store;

    @BeforeEach
    void setUp() {
        config = YamlConfiguration.loadConfiguration(new InputStreamReader(
                RpgPlugin.class.getResourceAsStream("/config.yml"), StandardCharsets.UTF_8));
        config.set("sidebar.enabled", false); // MockBukkit이 NumberFormat을 지원하지 않음
        config.set("resource-pack.enabled", false);
        server = MockBukkit.mock();
        server.getServicesManager().register(EconomyApi.class, economy,
                MockBukkit.createMockPlugin("Economy"), ServicePriority.Normal);
        MockBukkit.loadWithConfig(RpgPlugin.class, config);
        server.addSimpleWorld("world");
        player = server.addPlayer("Alice");
        player.setOp(true);
        player.registerAttribute(Attribute.ATTACK_DAMAGE); // MockBukkit 플레이어에는 기본으로 없음
    }

    @AfterEach
    void tearDown() {
        if (store != null) {
            store.close();
        }
        MockBukkit.unmock();
    }

    private ProfileService service(Path file) throws Exception {
        store = new ProfileStore(file, Logger.getLogger("test"));
        return new ProfileService(RpgSettings.from(config), store);
    }

    private double attribute(Attribute attribute) {
        return player.getAttribute(attribute).getValue();
    }

    private void invest(int slot, ClickType click, int times) {
        player.performCommand("스탯");
        for (int i = 0; i < times; i++) {
            player.simulateInventoryClick(player.getOpenInventory(), click, slot);
        }
    }

    private void kill(LivingEntity victim) {
        victim.setKiller(player);
        server.getPluginManager().callEvent(new EntityDeathEvent(victim,
                DamageSource.builder(DamageType.PLAYER_ATTACK).withCausingEntity(player).withDirectEntity(player).build(),
                new ArrayList<>()));
    }

    @Test
    void expCarriesOverSeveralLevels() throws Exception {
        ProfileService profiles = service(folder.resolve("rpg.db"));
        UUID id = UUID.randomUUID();
        RpgSettings settings = RpgSettings.from(config);
        long amount = settings.expToNext(1) + settings.expToNext(2) + 5;
        var gain = profiles.addExp(id, amount);
        assertEquals(2, gain.levelsGained());
        assertEquals(5, gain.after().exp());
        assertEquals(6, profiles.availablePoints(gain.after()));
    }

    @Test
    void stopsAtMaxLevel() throws Exception {
        ProfileService profiles = service(folder.resolve("rpg.db"));
        UUID id = UUID.randomUUID();
        profiles.addExp(id, Integer.MAX_VALUE);
        assertEquals(100, profiles.get(id).level());
        assertEquals(0, profiles.addExp(id, 1000).after().exp());
    }

    @Test
    void investingIsLimitedByPointsAndCap() throws Exception {
        ProfileService profiles = service(folder.resolve("rpg.db"));
        UUID id = UUID.randomUUID();
        assertEquals(0, profiles.investPoints(id, Stat.LUCK, 1));
        profiles.setLevel(id, 100);
        assertEquals(100, profiles.investPoints(id, Stat.LUCK, 150));
        assertEquals(0, profiles.investPoints(id, Stat.LUCK, 1));
        assertEquals(197, profiles.availablePoints(profiles.get(id)));
        assertEquals(0, profiles.setLevel(id, 5).spentPoints());
    }

    @Test
    void profilesSurviveReopening() throws Exception {
        Path file = folder.resolve("rpg.db");
        Profile profile = Profile.fresh(UUID.randomUUID()).withProgress(12, 34).withStat(Stat.AGILITY, 7);
        try (ProfileStore store = new ProfileStore(file, Logger.getLogger("test"))) {
            store.save(profile);
        }
        try (ProfileStore store = new ProfileStore(file, Logger.getLogger("test"))) {
            Profile loaded = store.loadAll().get(profile.id());
            assertEquals(12, loaded.level());
            assertEquals(34, loaded.exp());
            assertEquals(7, loaded.stat(Stat.AGILITY));
            assertEquals(0, loaded.stat(Stat.LUCK));
        }
    }

    @Test
    void menuInvestsPointsAndAppliesAttributes() {
        player.performCommand("rpg level Alice 11"); // 30포인트
        invest(21, ClickType.LEFT, 1);
        assertEquals(20.4, attribute(Attribute.MAX_HEALTH), 1e-6);
        invest(21, ClickType.SHIFT_LEFT, 1);
        assertEquals(24.4, attribute(Attribute.MAX_HEALTH), 1e-6);

        double baseDamage = attribute(Attribute.ATTACK_DAMAGE);
        invest(19, ClickType.SHIFT_LEFT, 5); // 남은 19포인트까지만
        assertEquals(baseDamage * 1.19, attribute(Attribute.ATTACK_DAMAGE), 1e-6);

        player.performCommand("rpg reset Alice");
        assertEquals(20, attribute(Attribute.MAX_HEALTH), 1e-6);
        assertEquals(baseDamage, attribute(Attribute.ATTACK_DAMAGE), 1e-6);
    }

    @Test
    void menuItemsCannotBeTaken() {
        player.performCommand("스탯");
        assertTrue(player.simulateInventoryClick(player.getOpenInventory(), ClickType.LEFT, 4).isCancelled());
        assertTrue(player.simulateInventoryClick(player.getOpenInventory(), ClickType.SHIFT_LEFT, 40).isCancelled());
    }

    @Test
    void adminCommandNeedsPermission() {
        player.setOp(false);
        player.performCommand("rpg level Alice 50");
        invest(21, ClickType.LEFT, 1);
        assertEquals(20, attribute(Attribute.MAX_HEALTH), 1e-6);
    }

    @Test
    void killingMonstersPaysMoneyButAnimalsDoNot() {
        Location location = player.getLocation();
        kill(location.getWorld().spawn(location, Zombie.class));
        assertEquals(10, economy.getBalance(player.getUniqueId()));
        kill(location.getWorld().spawn(location, Cow.class));
        assertEquals(10, economy.getBalance(player.getUniqueId()));
        kill(location.getWorld().spawn(location, Zombie.class, SpawnReason.SPAWNER)); // 20%만 지급
        assertEquals(12, economy.getBalance(player.getUniqueId()));
    }

    @Test
    void criticalAndArrowDamage() throws Exception {
        ProfileService profiles = service(folder.resolve("rpg.db"));
        profiles.setLevel(player.getUniqueId(), 100);
        profiles.investPoints(player.getUniqueId(), Stat.STRENGTH, 50);
        profiles.investPoints(player.getUniqueId(), Stat.LUCK, 100); // 30%
        Zombie zombie = player.getWorld().spawn(player.getLocation(), Zombie.class);
        Arrow arrow = player.getWorld().spawn(player.getLocation(), Arrow.class);
        arrow.setShooter(player);

        assertEquals(10, damage(profiles, player, zombie, DamageCause.ENTITY_ATTACK, 0.30), 1e-6);
        assertEquals(15, damage(profiles, player, zombie, DamageCause.ENTITY_ATTACK, 0.29), 1e-6);
        assertEquals(15, damage(profiles, arrow, zombie, DamageCause.PROJECTILE, 0.99), 1e-6);
        assertEquals(22.5, damage(profiles, arrow, zombie, DamageCause.PROJECTILE, 0), 1e-6);
        assertEquals(10, damage(profiles, player, zombie, DamageCause.THORNS, 0), 1e-6);
    }

    private double damage(ProfileService profiles, Entity damager, Entity victim, DamageCause cause, double roll) {
        var event = new EntityDamageByEntityEvent(damager, victim, cause,
                DamageSource.builder(DamageType.GENERIC).build(), 10);
        new CombatListener(profiles, RpgSettings.from(config), () -> roll).onDamage(event);
        return event.getDamage();
    }

    @Test
    void resourcePackIsServedOverHttp() throws Exception {
        byte[] pack = RpgPlugin.class.getResourceAsStream("/resourcepack.zip").readAllBytes();
        var section = config.getConfigurationSection("resource-pack");
        section.set("port", 18163);
        try (ResourcePackHost host = new ResourcePackHost(pack, section); HttpClient client = HttpClient.newHttpClient()) {
            var response = client.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:18163/kkori.zip")).build(),
                    HttpResponse.BodyHandlers.ofByteArray());
            assertEquals(200, response.statusCode());
            assertArrayEquals(pack, response.body());
        }
    }

    @Test
    void rejoiningKeepsStatsWithoutStacking() {
        player.performCommand("rpg level Alice 11");
        invest(21, ClickType.SHIFT_LEFT, 1);
        player.disconnect();
        player.reconnect();
        assertEquals(24, StatEffects.maxHealth(player), 1e-6);
    }
}

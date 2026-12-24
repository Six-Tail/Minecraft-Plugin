package kr.kkori.rpg.reset;

import kr.kkori.economy.api.EconomyApi;
import kr.kkori.rpg.FakeEconomy;
import kr.kkori.rpg.RpgPlugin;
import kr.kkori.rpg.profile.Field;
import kr.kkori.rpg.profile.ProfileService;
import kr.kkori.rpg.profile.Stat;
import kr.kkori.rpg.profile.Talent;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Warden;
import org.bukkit.event.HandlerList;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.ServicePriority;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ResetScrollTest {

    private ServerMock server;
    private ProfileService profiles;
    private ResetScroll scroll;
    private ResetScroll talentScroll;
    private PlayerMock player;

    @BeforeEach
    void setUp() {
        YamlConfiguration config = YamlConfiguration.loadConfiguration(new InputStreamReader(
                RpgPlugin.class.getResourceAsStream("/config.yml"), StandardCharsets.UTF_8));
        config.set("sidebar.enabled", false);
        config.set("resource-pack.enabled", false);
        config.set("magic-book.give-on-join", false);
        config.set("stat-reset.drops.warden", 100);
        server = MockBukkit.mock();
        server.getServicesManager().register(EconomyApi.class, new FakeEconomy(),
                MockBukkit.createMockPlugin("Economy"), ServicePriority.Normal);
        RpgPlugin plugin = MockBukkit.loadWithConfig(RpgPlugin.class, config);
        profiles = plugin.profiles();
        scroll = find(plugin, ScrollKind.STATS);
        talentScroll = find(plugin, ScrollKind.TALENTS);
        server.addSimpleWorld("world");
        player = server.addPlayer("Alice");
        player.setOp(true);
        profiles.setLevel(player.getUniqueId(), 20);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    private static ResetScroll find(RpgPlugin plugin, ScrollKind kind) {
        return HandlerList.getRegisteredListeners(plugin).stream().map(registered -> registered.getListener())
                .filter(ResetScroll.class::isInstance).map(ResetScroll.class::cast)
                .filter(scroll -> scroll.kind() == kind).findFirst().orElseThrow();
    }

    private int scrolls() {
        return scrolls(scroll);
    }

    private int scrolls(ResetScroll scroll) {
        int count = 0;
        for (ItemStack item : player.getInventory().getContents()) {
            count += scroll.isScroll(item) ? item.getAmount() : 0;
        }
        return count;
    }

    @Test
    void returnsEveryStatPointForOneScroll() {
        assertTrue(player.performCommand("rpg scroll Alice 스탯 2"));
        assertEquals(2, scrolls());
        var talent = Talent.values()[0];
        profiles.setFieldLevel(player.getUniqueId(), talent.field(), 50);
        profiles.invest(player.getUniqueId(), talent, 1);
        int total = profiles.availableStatPoints(profiles.get(player.getUniqueId()));
        profiles.invest(player.getUniqueId(), Stat.STRENGTH, 7);
        profiles.invest(player.getUniqueId(), Stat.LUCK, 3);

        scroll.use(player, null);
        assertEquals(1, scrolls());
        assertEquals(0, profiles.get(player.getUniqueId()).spentStatPoints());
        assertEquals(total, profiles.availableStatPoints(profiles.get(player.getUniqueId())));
        assertEquals(1, profiles.get(player.getUniqueId()).talent(talent)); // 특성은 그대로

        scroll.use(player, null); // 되돌릴 스탯이 없으면 두루마리를 쓰지 않는다
        assertEquals(1, scrolls());
    }

    @Test
    void returnsTheTalentPointsOfOneField() {
        assertTrue(player.performCommand("rpg scroll Alice 특성"));
        assertEquals(1, scrolls(talentScroll));
        assertEquals(0, scrolls());
        for (Field field : Field.values()) {
            profiles.setFieldLevel(player.getUniqueId(), field, 50);
            profiles.invest(player.getUniqueId(), Talent.of(field).getFirst(), 2);
        }
        profiles.invest(player.getUniqueId(), Stat.STRENGTH, 7);

        talentScroll.use(player, Field.MINING);
        var profile = profiles.get(player.getUniqueId());
        assertEquals(0, scrolls(talentScroll));
        assertEquals(0, profile.spentTalentPoints(Field.MINING));
        assertEquals(2, profile.spentTalentPoints(Field.COMBAT));
        assertEquals(7, profile.stat(Stat.STRENGTH));

        talentScroll.use(player, Field.COMBAT); // 두루마리가 없으면 그대로
        assertEquals(2, profiles.get(player.getUniqueId()).spentTalentPoints(Field.COMBAT));
    }

    @Test
    void nothingHappensWithoutAScroll() {
        profiles.invest(player.getUniqueId(), Stat.STRENGTH, 7);
        player.getInventory().addItem(new ItemStack(Material.RECOVERY_COMPASS));
        scroll.use(player, null);
        assertEquals(7, profiles.get(player.getUniqueId()).stat(Stat.STRENGTH));
        assertFalse(scroll.isScroll(player.getInventory().getItem(0)));
    }

    @Test
    void bossesDropIt() {
        LivingEntity warden = player.getWorld().spawn(player.getLocation(), Warden.class);
        warden.setKiller(player);
        scroll.onKill(new EntityDeathEvent(warden, DamageSource.builder(DamageType.GENERIC).build(), new ArrayList<>()));
        assertEquals(1, player.getWorld().getEntitiesByClass(Item.class).stream()
                .filter(item -> scroll.isScroll(item.getItemStack())).count());
    }
}

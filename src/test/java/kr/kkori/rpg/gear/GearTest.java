package kr.kkori.rpg.gear;

import io.papermc.paper.event.entity.EntityEquipmentChangedEvent;
import kr.kkori.economy.api.EconomyApi;
import kr.kkori.rpg.Chance;
import kr.kkori.rpg.FakeEconomy;
import kr.kkori.rpg.RpgPlugin;
import kr.kkori.rpg.RpgSettings;
import kr.kkori.rpg.combat.CombatListener;
import kr.kkori.rpg.combat.Rewards;
import kr.kkori.rpg.combat.StatEffects;
import kr.kkori.rpg.gear.Smith.Outcome;
import kr.kkori.rpg.mob.MobLevels;
import kr.kkori.rpg.party.Parties;
import kr.kkori.rpg.party.PartySettings;
import kr.kkori.rpg.profile.ProfileService;
import kr.kkori.rpg.skill.Passives;
import kr.kkori.rpg.skill.SkillSettings;
import kr.kkori.rpg.ui.EnhanceMenu;
import kr.kkori.rpg.ui.Glyphs;
import kr.kkori.rpg.ui.MenuContext;
import kr.kkori.rpg.ui.MenuMasks;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Cow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Wither;
import org.bukkit.entity.Zombie;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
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
import java.util.List;
import java.util.Map;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GearTest {

    private final FakeEconomy economy = new FakeEconomy();
    private final List<String> warnings = new ArrayList<>();
    private YamlConfiguration config;
    private ServerMock server;
    private PlayerMock player;
    private Plugin plugin;
    private ProfileService profiles;
    private GearSettings settings;
    private GearItems items;
    private GearBonuses bonuses;
    /** 다음 판정에 쓸 난수 */
    private double roll;
    private final Chance chance = new Chance(() -> roll);

    private final Parties parties = new Parties(new PartySettings(5, 48, 30, 60, false), () -> 0);

    @BeforeEach
    void setUp() {
        config = YamlConfiguration.loadConfiguration(new InputStreamReader(
                RpgPlugin.class.getResourceAsStream("/config.yml"), StandardCharsets.UTF_8));
        config.set("sidebar.enabled", false);
        config.set("resource-pack.enabled", false);
        config.set("magic-book.give-on-join", false);
        server = MockBukkit.mock();
        server.getServicesManager().register(EconomyApi.class, economy,
                MockBukkit.createMockPlugin("Economy"), ServicePriority.Normal);
        RpgPlugin rpg = MockBukkit.loadWithConfig(RpgPlugin.class, config);
        plugin = rpg;
        profiles = rpg.profiles();
        server.addSimpleWorld("world");
        player = server.addPlayer("Alice");
        player.setOp(true);
        Logger logger = Logger.getAnonymousLogger();
        logger.setUseParentHandlers(false);
        logger.addHandler(new Handler() {
            @Override
            public void publish(LogRecord record) {
                warnings.add(record.getMessage());
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        });
        settings = new GearSettings(config, logger);
        items = new GearItems(plugin, settings, true);
        bonuses = new GearBonuses(items, settings, profiles);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    private ItemStack gear(Material material, Rarity rarity, int level, Map<GearStat, Double> options) {
        ItemStack item = new ItemStack(material);
        items.write(item, new Gear(rarity, level, options));
        return item;
    }

    private void setLevel(int level) {
        profiles.setLevel(player.getUniqueId(), level);
    }

    @Test
    void configHasNoUnknownNamesAndEveryOptionHasValue() {
        assertEquals(List.of(), warnings);
        assertEquals(10, settings.maxLevel());
        for (GearStat stat : GearStat.values()) {
            assertTrue(settings.maxOption(stat) > 0, stat.key());
        }
        for (Rarity rarity : Rarity.values()) {
            assertEquals(rarity == Rarity.COMMON || rarity == Rarity.MYTHIC, settings.rarity(rarity).materials().isEmpty());
        }
    }

    @Test
    void onlyWeaponsAndArmorAreGear() {
        assertEquals(GearType.WEAPON, GearType.of(Material.IRON_AXE));
        assertEquals(GearType.WEAPON, GearType.of(Material.DIAMOND_SPEAR));
        assertEquals(GearType.ARMOR, GearType.of(Material.LEATHER_BOOTS));
        assertNull(GearType.of(Material.IRON_PICKAXE));
        assertNull(GearType.of(Material.IRON_HORSE_ARMOR));
        assertNull(GearType.of((ItemStack) null));
    }

    @Test
    void gearSurvivesBeingStoredOnTheItem() {
        Gear gear = new Gear(Rarity.EPIC, 7, Map.of(GearStat.ATTACK, 12.3, GearStat.MONEY, 6.0));
        ItemStack item = gear(Material.DIAMOND_SWORD, Rarity.EPIC, 7, gear.options());
        assertEquals(gear, items.read(item));
        assertEquals("gear_epic", item.getItemMeta().getTooltipStyle().getKey());
        assertFalse(item.getItemMeta().hasCustomName()); // 모루 이름은 플레이어의 것
        assertEquals(Gear.PLAIN, items.read(new ItemStack(Material.IRON_SWORD)));
        assertFalse(items.isMarked(new ItemStack(Material.IRON_SWORD)));
    }

    @Test
    void enhancingTakesMoneyAndFollowsTheSafeLevel() {
        Smith smith = new Smith(items, settings, economy, chance);
        player.getInventory().setItem(3, new ItemStack(Material.IRON_SWORD));
        assertEquals(Outcome.NO_MONEY, smith.enhance(player, 3, Gear.PLAIN));
        assertEquals(Gear.PLAIN, items.read(player.getInventory().getItem(3)));

        economy.deposit(player.getUniqueId(), 100_000, "");
        roll = 0.999;
        assertEquals(Outcome.SUCCESS, smith.enhance(player, 3, Gear.PLAIN)); // 첫 단계는 항상 성공
        assertEquals(99_950, economy.getBalance(player.getUniqueId()));
        assertEquals(1, levelAt(3));
        assertEquals(Outcome.UNAVAILABLE, smith.enhance(player, 3, Gear.PLAIN)); // 화면에 보이던 장비와 다름
        assertEquals(99_950, economy.getBalance(player.getUniqueId()));

        assertEquals(Outcome.KEPT, enhance(smith, 1));
        assertEquals(1, levelAt(3));
        assertEquals(Outcome.KEPT, enhance(smith, 5)); // 안전 단계
        assertEquals(5, levelAt(3));
        assertEquals(Outcome.DROPPED, enhance(smith, 6));
        assertEquals(5, levelAt(3));
        assertEquals(Outcome.DROPPED, enhance(smith, 9));
        assertEquals(8, levelAt(3));
        roll = 0.39;
        assertEquals(Outcome.SUCCESS, enhance(smith, 9));
        assertEquals(10, levelAt(3));
        long before = economy.getBalance(player.getUniqueId());
        assertEquals(Outcome.UNAVAILABLE, enhance(smith, 10)); // 최대 단계
        assertEquals(before, economy.getBalance(player.getUniqueId()));
    }

    private Outcome enhance(Smith smith, int level) {
        player.getInventory().setItem(3, gear(Material.IRON_SWORD, Rarity.COMMON, level, Map.of()));
        return smith.enhance(player, 3, items.read(player.getInventory().getItem(3)));
    }

    private int levelAt(int slot) {
        return items.read(player.getInventory().getItem(slot)).level();
    }

    @Test
    void higherRarityCostsMore() {
        Smith smith = new Smith(items, settings, economy, chance);
        assertEquals(700, smith.cost(new Gear(Rarity.COMMON, 5, Map.of())));
        assertEquals(3500, smith.cost(new Gear(Rarity.LEGENDARY, 5, Map.of())));
    }

    @Test
    void bonusesNeedTheRequiredLevelAndTheRightSlot() {
        player.getInventory().setItemInMainHand(
                gear(Material.IRON_SWORD, Rarity.RARE, 2, Map.of(GearStat.ATTACK, 10.0, GearStat.MONEY, 5.0)));
        player.getInventory().setHelmet(
                gear(Material.IRON_HELMET, Rarity.RARE, 4, Map.of(GearStat.HEALTH, 3.0, GearStat.MONEY, 5.0)));
        setLevel(14);
        assertEquals(0, bonuses.of(player, GearStat.MONEY));
        setLevel(15);
        assertEquals(18, bonuses.of(player, GearStat.ATTACK), 1e-9); // 10 + 2강 × 4
        assertEquals(5, bonuses.of(player, GearStat.HEALTH), 1e-9); // 3 + 4강 × 0.5
        assertEquals(10, bonuses.of(player, GearStat.MONEY), 1e-9);
        player.getInventory().setItemInMainHand(gear(Material.IRON_BOOTS, Rarity.RARE, 0, Map.of(GearStat.MONEY, 5.0)));
        assertEquals(5, bonuses.of(player, GearStat.MONEY), 1e-9); // 손에 든 신발은 세지 않음
    }

    @Test
    void gearChangesDamageAndHealth() {
        CombatListener combat = new CombatListener(profiles, RpgSettings.from(config), bonuses, passives(), chance);
        Cow cow = player.getWorld().spawn(player.getLocation(), Cow.class);
        player.getInventory().setItemInMainHand(
                gear(Material.IRON_SWORD, Rarity.COMMON, 5, Map.of(GearStat.CRITICAL, 10.0)));
        roll = 0.5;
        assertEquals(12, attack(combat, cow), 1e-9);
        roll = 0.05;
        assertEquals(18, attack(combat, cow), 1e-9);

        ItemStack chest = gear(Material.IRON_CHESTPLATE, Rarity.COMMON, 4, Map.of(GearStat.TOUGHNESS, 4.0));
        player.getInventory().setChestplate(chest);
        server.getPluginManager().callEvent(new EntityEquipmentChangedEvent(player, Map.of(EquipmentSlot.CHEST,
                new EntityEquipmentChangedEvent.EquipmentChange() {
                    @Override
                    public ItemStack oldItem() {
                        return ItemStack.empty();
                    }

                    @Override
                    public ItemStack newItem() {
                        return chest;
                    }
                })));
        assertEquals(22, player.getAttribute(Attribute.MAX_HEALTH).getValue(), 1e-9);
        var hurt = new EntityDamageByEntityEvent(cow, player, DamageCause.ENTITY_ATTACK,
                DamageSource.builder(DamageType.GENERIC).build(), 10);
        combat.onHurt(hurt);
        assertEquals(9.6, hurt.getDamage(), 1e-9);

        player.getInventory().setChestplate(null);
        new StatEffects(plugin, RpgSettings.from(config), bonuses, passives()).apply(player, profiles.get(player.getUniqueId()));
        assertEquals(20, player.getAttribute(Attribute.MAX_HEALTH).getValue(), 1e-9);
    }

    @Test
    void higherRarityHitsMuchHarder() {
        CombatListener combat = new CombatListener(profiles, RpgSettings.from(config), bonuses, passives(), chance);
        Cow cow = player.getWorld().spawn(player.getLocation(), Cow.class);
        roll = 0.99;
        setLevel(59);
        double before = 0;
        for (Rarity rarity : List.of(Rarity.COMMON, Rarity.UNCOMMON, Rarity.RARE, Rarity.EPIC, Rarity.LEGENDARY)) {
            player.getInventory().setItemInMainHand(gear(Material.NETHERITE_SWORD, rarity, 0, Map.of()));
            double damage = attack(combat, cow);
            assertTrue(damage > before, rarity + " " + damage);
            before = damage;
        }
        assertEquals(17, before, 1e-9);
        player.getInventory().setItemInMainHand(gear(Material.NETHERITE_SWORD, Rarity.LEGENDARY, 10, Map.of()));
        assertEquals(23.8, attack(combat, cow), 1e-9); // 강화 40%와 더하지 않고 곱한다
        player.getInventory().setItemInMainHand(gear(Material.BOW, Rarity.LEGENDARY, 0, Map.of()));
        assertEquals(21.5, attack(combat, cow), 1e-9);
        player.getInventory().setItemInMainHand(new ItemStack(Material.IRON_SPEAR));
        assertEquals(20, attack(combat, cow), 1e-9);

        player.getInventory().setItemInMainHand(items.createMythic(WeaponKind.AZURE_DRAGON, Map.of()));
        assertEquals(10, attack(combat, cow), 1e-9); // 레벨이 모자라면 등급 보너스가 없다
        setLevel(60);
        assertEquals(25, attack(combat, cow), 1e-9);
    }

    private double attack(CombatListener combat, Entity victim) {
        var event = new EntityDamageByEntityEvent(player, victim, DamageCause.ENTITY_ATTACK,
                DamageSource.builder(DamageType.GENERIC).build(), 10);
        combat.onAttack(event);
        return event.getDamage();
    }

    @Test
    void createdGearHasDistinctOptionsWithinRange() {
        java.util.Random random = new java.util.Random(1);
        GearDrops drops = new GearDrops(items, settings, rewards(), new Chance(random::nextDouble), parties);
        for (Rarity rarity : List.of(Rarity.UNCOMMON, Rarity.RARE, Rarity.EPIC, Rarity.LEGENDARY)) {
            for (int i = 0; i < 200; i++) {
                ItemStack item = drops.create(rarity);
                Gear gear = items.read(item);
                assertEquals(rarity, gear.rarity());
                assertEquals(settings.rarity(rarity).options(), gear.options().size());
                assertTrue(settings.rarity(rarity).materials().stream().anyMatch(base -> base.material() == item.getType()));
                gear.options().forEach((stat, value) -> {
                    double max = settings.maxOption(stat) * settings.rarity(rarity).power() / 100;
                    assertTrue(GearStat.of(GearType.of(item)).contains(stat));
                    assertTrue(value >= max * 0.7 - 0.06 && value <= max + 0.06, stat + " " + value);
                });
            }
        }
    }

    private Passives passives() {
        return new Passives(plugin, items, new SkillSettings(config));
    }

    private Rewards rewards() {
        return new Rewards(config, new MobLevels(plugin, config, new Chance(() -> 0.5)), Logger.getAnonymousLogger());
    }

    @Test
    void monstersDropGearByTheirTable() {
        assertEquals(0, drops(Zombie.class, SpawnReason.NATURAL, 0.0201).size());
        assertEquals(1, drops(Zombie.class, SpawnReason.NATURAL, 0.0199).size());
        assertEquals(0, drops(Zombie.class, SpawnReason.SPAWNER, 0.0199).size()); // 0.4%
        assertEquals(1, drops(Zombie.class, SpawnReason.SPAWNER, 0.0039).size());
        assertEquals(0, drops(Cow.class, SpawnReason.NATURAL, 0).size());
        assertEquals(0, drops(Wither.class, SpawnReason.NATURAL, 0.95).size()); // 보스는 발밑에 직접 떨어짐
        List<ItemStack> onGround = player.getWorld().getEntitiesByClass(org.bukkit.entity.Item.class).stream()
                .map(org.bukkit.entity.Item::getItemStack).toList();
        assertEquals(1, onGround.size());
        assertEquals(Rarity.LEGENDARY, items.read(onGround.getFirst()).rarity());
    }

    private List<ItemStack> drops(Class<? extends LivingEntity> type, SpawnReason reason, double roll) {
        LivingEntity mob = player.getWorld().spawn(player.getLocation(), type, reason);
        mob.setKiller(player);
        this.roll = roll;
        var event = new EntityDeathEvent(mob, DamageSource.builder(DamageType.GENERIC).build(), new ArrayList<>());
        new GearDrops(items, settings, rewards(), chance, parties).onKill(event);
        return event.getDrops();
    }

    @Test
    void menuSelectsGearAndEnhancesIt() throws Exception {
        economy.deposit(player.getUniqueId(), 1_000_000, "");
        MenuContext context = new MenuContext(profiles, RpgSettings.from(config), null, new MenuMasks(), new Glyphs());
        Smith smith = new Smith(items, settings, economy, chance);
        new EnhanceMenu(player, context, smith).open(); // 빈손
        assertFilled();

        player.getInventory().setItem(12, gear(Material.DIAMOND_AXE, Rarity.RARE, 5, Map.of(GearStat.ATTACK, 8.0)));
        click(54 + 12 - 9); // 보관함 첫 줄이 메뉴 바로 아래에 온다
        assertEquals(Material.DIAMOND_AXE, top(21).getType());
        assertEquals(6, items.read(top(25)).level());
        assertFilled();
        roll = 0.3;
        click(41);
        assertEquals(6, levelAt(12));
        assertEquals(6, items.read(top(21)).level());
        roll = 0.9;
        click(39);
        assertEquals(5, levelAt(12));
        assertEquals(1_000_000 - 1400 - 2000, economy.getBalance(player.getUniqueId()));

        click(54 + 13 - 9); // 빈칸을 눌러도 고른 장비는 그대로
        assertEquals(Material.DIAMOND_AXE, top(21).getType());
        player.getInventory().setItem(12, null); // 그사이 장비가 사라짐
        click(41);
        assertEquals(1_000_000 - 3400, economy.getBalance(player.getUniqueId()));
        assertNull(GearType.of(top(21)));

        player.getInventory().setHelmet(gear(Material.IRON_HELMET, Rarity.LEGENDARY, 10, Map.of(GearStat.HEALTH, 4.0)));
        new EnhanceMenu(player, context, smith).open();
        click(10);
        assertEquals(Material.IRON_HELMET, top(21).getType());
        click(41); // 최대 단계
        assertEquals(1_000_000 - 3400, economy.getBalance(player.getUniqueId()));
        assertFilled();
    }

    private ItemStack top(int slot) {
        return player.getOpenInventory().getTopInventory().getItem(slot);
    }

    /** 54칸이 모두 채워져 있고, 안내 글자가 모두 글꼴에 있어야 한다. */
    private void assertFilled() {
        for (int slot = 0; slot < 54; slot++) {
            assertNotNull(top(slot), "slot " + slot);
        }
        String title = PlainTextComponentSerializer.plainText().serialize(player.getOpenInventory().title());
        assertFalse(title.contains("?"));
        assertTrue(title.contains(""));
    }

    private void click(int slot) {
        assertTrue(player.simulateInventoryClick(player.getOpenInventory(), ClickType.LEFT, slot).isCancelled());
        server.getScheduler().performOneTick();
    }

    @Test
    void newWeaponsKeepTheirKindAndStats() {
        ItemStack item = items.create(WeaponKind.GREATSWORD, Material.IRON_SWORD);
        assertEquals(WeaponKind.GREATSWORD, items.kind(item));
        assertEquals("weapon/iron_greatsword", item.getItemMeta().getItemModel().getKey());
        assertEquals(6 * 1.7 - 1, weaponAttribute(item, Attribute.ATTACK_DAMAGE), 1e-9);
        assertEquals(0.9 - 4, weaponAttribute(item, Attribute.ATTACK_SPEED), 1e-9);

        items.write(item, new Gear(Rarity.EPIC, 7, Map.of(GearStat.ATTACK, 5.0))); // 강화해도 종류는 그대로
        assertEquals(WeaponKind.GREATSWORD, items.kind(item));
        ItemStack upgraded = item.withType(Material.NETHERITE_SWORD); // 대장장이 작업대
        items.write(upgraded, items.read(upgraded));
        assertEquals("weapon/netherite_greatsword", upgraded.getItemMeta().getItemModel().getKey());
        assertEquals(8 * 1.7 - 1, weaponAttribute(upgraded, Attribute.ATTACK_DAMAGE), 1e-9);

        assertEquals(WeaponKind.SWORD, items.kind(new ItemStack(Material.IRON_SWORD)));
        assertEquals(WeaponKind.SPEAR, items.kind(new ItemStack(Material.STONE_SPEAR)));
        assertNull(items.kind(new ItemStack(Material.IRON_AXE)));
        assertNull(items.kind(ItemStack.empty()));
    }

    private static double weaponAttribute(ItemStack item, Attribute attribute) {
        var modifiers = item.getItemMeta().getAttributeModifiers(attribute);
        assertEquals(1, modifiers.size());
        return modifiers.iterator().next().getAmount();
    }

    @Test
    void daggerHasBaseCriticalEvenBelowTheRequiredLevel() {
        ItemStack dagger = items.create(WeaponKind.DAGGER, Material.IRON_SWORD);
        items.write(dagger, new Gear(Rarity.LEGENDARY, 0, Map.of(GearStat.CRITICAL, 9.0)));
        player.getInventory().setItemInMainHand(dagger);
        assertEquals(10, bonuses.of(player, GearStat.CRITICAL), 1e-9);
        setLevel(50);
        assertEquals(19, bonuses.of(player, GearStat.CRITICAL), 1e-9);
    }

    @Test
    void everySkillWeaponCanDrop() {
        GearDrops drops = new GearDrops(items, settings, rewards(), chance, parties);
        for (WeaponKind kind : WeaponKind.values()) {
            Rarity rarity = kind.isMythic() ? Rarity.MYTHIC : Rarity.LEGENDARY;
            ItemStack item = drops.create(rarity, kind);
            assertEquals(kind, items.kind(item));
            assertEquals(rarity, items.read(item).rarity());
            assertNull(drops.create(kind.isMythic() ? Rarity.LEGENDARY : Rarity.MYTHIC, kind)); // 등급과 무기는 짝이 맞아야 한다
        }
    }

    @Test
    void guardianWeaponsHaveTheirOwnLookAndSurviveEnhancing() {
        GearDrops drops = new GearDrops(items, settings, rewards(), chance, parties);
        for (WeaponKind kind : WeaponKind.mythic()) {
            ItemStack item = drops.create(Rarity.MYTHIC, kind);
            assertEquals("weapon/" + kind.key(), item.getItemMeta().getItemModel().getKey());
            assertTrue(item.getItemMeta().isUnbreakable());
            assertEquals(4, items.read(item).options().size());
            items.write(item, items.read(item).withLevel(7));
            assertEquals(kind, items.kind(item));
            assertEquals(7, items.read(item).level());
            assertTrue(WeaponKind.find(kind.shortName()).orElseThrow() == kind && !kind.shortName().contains(" "));
        }
    }

    /** 사방신 무기는 정해진 보스에게서만, 정해진 확률로 나온다. */
    @Test
    void guardianWeaponsDropFromTheirBoss() {
        assertEquals(WeaponKind.VERMILION_BIRD, settings.mythicDrop(org.bukkit.entity.EntityType.WITHER).kind());
        assertNull(settings.mythicDrop(org.bukkit.entity.EntityType.ZOMBIE));
        assertEquals(0, mythicOnGround(0.0501));
        assertEquals(1, mythicOnGround(0.0499));
    }

    private long mythicOnGround(double roll) {
        player.getWorld().getEntitiesByClass(org.bukkit.entity.Item.class).forEach(Entity::remove);
        drops(Wither.class, SpawnReason.NATURAL, roll);
        return player.getWorld().getEntitiesByClass(org.bukkit.entity.Item.class).stream()
                .filter(dropped -> items.read(dropped.getItemStack()).rarity() == Rarity.MYTHIC).count();
    }

    @Test
    void newWeaponsHaveRecipes() {
        for (String name : List.of("stone_dagger", "copper_staff", "iron_greatsword", "golden_dagger", "diamond_staff")) {
            var recipe = server.getRecipe(new org.bukkit.NamespacedKey(plugin, name));
            assertNotNull(recipe, name);
            assertTrue(items.isMarked(recipe.getResult()));
            assertTrue(name.endsWith(items.kind(recipe.getResult()).key()));
        }
    }

    @Test
    void adminCommandGivesGear() {
        player.performCommand("rpg gear Alice 전설");
        ItemStack given = player.getInventory().getItem(0);
        assertEquals(Rarity.LEGENDARY, items.read(given).rarity());
        player.performCommand("rpg gear Alice 일반"); // 드롭되지 않는 등급
        player.performCommand("rpg gear Alice 없는등급");
        player.performCommand("rpg gear Alice 전설 없는무기");
        assertNull(player.getInventory().getItem(1));
        player.performCommand("rpg gear Alice 영웅 지팡이");
        assertEquals(WeaponKind.STAFF, items.kind(player.getInventory().getItem(1)));
        player.performCommand("rpg gear Alice 신화"); // 무기를 정해야 한다
        assertNull(player.getInventory().getItem(2));
        player.performCommand("rpg gear Alice 신화 현무");
        assertEquals(WeaponKind.BLACK_TORTOISE, items.kind(player.getInventory().getItem(2)));
    }
}

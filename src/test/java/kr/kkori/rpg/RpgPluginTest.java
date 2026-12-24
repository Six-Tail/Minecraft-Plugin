package kr.kkori.rpg;

import kr.kkori.economy.api.EconomyApi;
import kr.kkori.rpg.combat.CombatListener;
import kr.kkori.rpg.combat.StatEffects;
import kr.kkori.rpg.gear.GearBonuses;
import kr.kkori.rpg.gear.GearItems;
import kr.kkori.rpg.gear.GearSettings;
import kr.kkori.rpg.profile.Field;
import kr.kkori.rpg.profile.Profile;
import kr.kkori.rpg.profile.ProfileService;
import kr.kkori.rpg.profile.ProfileStore;
import kr.kkori.rpg.profile.Progress;
import kr.kkori.rpg.profile.Stat;
import kr.kkori.rpg.profile.Talent;
import kr.kkori.rpg.skill.Passives;
import kr.kkori.rpg.skill.SkillSettings;
import kr.kkori.rpg.ui.Glyphs;
import kr.kkori.rpg.ui.HudLayout;
import kr.kkori.rpg.ui.ResourcePackHost;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.Ageable;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Cow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Zombie;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.CraftingInventory;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapelessRecipe;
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
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RpgPluginTest {

    @TempDir
    Path folder;

    private final FakeEconomy economy = new FakeEconomy();
    private YamlConfiguration config;
    private ServerMock server;
    private PlayerMock player;
    private ProfileStore store;
    private ProfileService profiles;

    @BeforeEach
    void setUp() {
        config = YamlConfiguration.loadConfiguration(new InputStreamReader(
                RpgPlugin.class.getResourceAsStream("/config.yml"), StandardCharsets.UTF_8));
        config.set("sidebar.enabled", false); // MockBukkit이 NumberFormat을 지원하지 않음
        config.set("resource-pack.enabled", false);
        server = MockBukkit.mock();
        server.getServicesManager().register(EconomyApi.class, economy,
                MockBukkit.createMockPlugin("Economy"), ServicePriority.Normal);
        config.set("fields.bonus-per-level.crafting", 0); // MockBukkit이 재료 환급에 쓰는 API를 지원하지 않음
        profiles = MockBukkit.loadWithConfig(RpgPlugin.class, config).profiles();
        config.set("fields.bonus-per-level.crafting", 0.5);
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
            server.getScheduler().performOneTick();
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
        Profile after = profiles.addOverallExp(id, settings.expToNext(1) + settings.expToNext(2) + 5).after();
        assertEquals(new Progress(3, 5), after.overall());
        assertEquals(6, profiles.availableStatPoints(after));
    }

    @Test
    void fieldExpIsSharedWithOverall() throws Exception {
        ProfileService profiles = service(folder.resolve("rpg.db"));
        UUID id = UUID.randomUUID();
        Profile after = profiles.addExp(id, Field.MINING, 10).after();
        assertEquals(new Progress(1, 10), after.field(Field.MINING));
        assertEquals(new Progress(1, 3), after.overall());
        assertEquals(new Progress(1, 13), profiles.addExp(id, Field.COMBAT, 10).after().overall());
        assertEquals(Progress.START, after.field(Field.COMBAT));
    }

    @Test
    void stopsAtMaxLevel() throws Exception {
        ProfileService profiles = service(folder.resolve("rpg.db"));
        UUID id = UUID.randomUUID();
        Profile after = profiles.addExp(id, Field.COMBAT, Integer.MAX_VALUE).after();
        assertEquals(new Progress(100, 0), after.overall());
        assertEquals(new Progress(50, 0), after.field(Field.COMBAT));
        assertEquals(after, profiles.addExp(id, Field.COMBAT, 1000).after());
    }

    @Test
    void investingIsLimitedByPointsAndCap() throws Exception {
        ProfileService profiles = service(folder.resolve("rpg.db"));
        UUID id = UUID.randomUUID();
        assertEquals(0, profiles.invest(id, Stat.LUCK, 1));
        profiles.setLevel(id, 100);
        assertEquals(100, profiles.invest(id, Stat.LUCK, 150));
        assertEquals(0, profiles.invest(id, Stat.LUCK, 1));
        assertEquals(197, profiles.availableStatPoints(profiles.get(id)));
        assertEquals(0, profiles.setLevel(id, 5).spentStatPoints());
    }

    @Test
    void talentPointsBelongToTheirField() throws Exception {
        ProfileService profiles = service(folder.resolve("rpg.db"));
        UUID id = UUID.randomUUID();
        profiles.setFieldLevel(id, Field.MINING, 50);
        assertEquals(16, profiles.availableTalentPoints(profiles.get(id), Field.MINING));
        assertEquals(0, profiles.invest(id, Talent.FURY, 1));
        assertEquals(5, profiles.invest(id, Talent.RICH_VEIN, 9));
        assertEquals(11, profiles.availableTalentPoints(profiles.get(id), Field.MINING));
        assertEquals(0, profiles.setFieldLevel(id, Field.MINING, 3).talent(Talent.RICH_VEIN));
    }

    @Test
    void everyFieldHasFiveTalentsWithValues() {
        RpgSettings settings = RpgSettings.from(config);
        for (Field field : Field.values()) {
            assertEquals(5, Talent.of(field).size());
            assertTrue(settings.fieldBonusPerLevel().get(field) > 0);
        }
        for (Talent talent : Talent.values()) {
            assertTrue(settings.effect(talent, 1) > 0, talent.key());
        }
    }

    @Test
    void profilesSurviveReopening() throws Exception {
        Path file = folder.resolve("rpg.db");
        Profile profile = Profile.fresh(UUID.randomUUID()).withOverall(new Progress(12, 34)).withStat(Stat.AGILITY, 7)
                .withField(Field.CRAFTING, new Progress(9, 8)).withTalent(Talent.THRIFT, 3).withTalent(Talent.SMELTER, 1);
        try (ProfileStore store = new ProfileStore(file, Logger.getLogger("test"))) {
            store.save(profile);
        }
        try (ProfileStore store = new ProfileStore(file, Logger.getLogger("test"))) {
            Profile loaded = store.loadAll().get(profile.id());
            assertEquals(7, loaded.stat(Stat.AGILITY));
            assertEquals(new Progress(12, 34), loaded.overall());
            assertEquals(new Progress(9, 8), loaded.field(Field.CRAFTING));
            assertEquals(3, loaded.talent(Talent.THRIFT));
            store.save(loaded.withoutTalents(Field.CRAFTING));
        }
        try (ProfileStore store = new ProfileStore(file, Logger.getLogger("test"))) {
            assertEquals(0, store.loadAll().get(profile.id()).spentTalentPoints(Field.CRAFTING));
        }
    }

    /** 실제 서버처럼 블록 파괴 → 드롭 이벤트를 차례로 부른다. */
    private List<Item> breakBlock(Block block, ItemStack... drops) {
        BlockState state = block.getState();
        state.setBlockData(block.getBlockData()); // MockBukkit은 상태를 만들 때 성장 단계를 잃어버림
        server.getPluginManager().callEvent(new BlockBreakEvent(block, player));
        block.setType(Material.AIR);
        List<Item> items = new ArrayList<>();
        for (ItemStack drop : drops) {
            items.add(block.getWorld().dropItem(block.getLocation(), drop));
        }
        server.getPluginManager().callEvent(new BlockDropItemEvent(block, state, player, items));
        return items;
    }

    private long exp(Field field) {
        return profiles.get(player.getUniqueId()).field(field).exp();
    }

    private Block block(int x, Material type) {
        Block block = player.getWorld().getBlockAt(x, 40, 5);
        block.setType(type);
        return block;
    }

    private void place(Block block) {
        server.getPluginManager().callEvent(new BlockPlaceEvent(block, block.getState(), block.getRelative(0, -1, 0),
                new ItemStack(block.getType()), player, true, EquipmentSlot.HAND));
    }

    @Test
    void miningGivesExpOnlyForNaturalBlocks() {
        breakBlock(block(1, Material.DEEPSLATE_COAL_ORE), new ItemStack(Material.COAL));
        assertEquals(8, exp(Field.MINING));
        place(block(2, Material.COAL_ORE));
        place(block(3, Material.COAL_ORE));
        breakBlock(block(2, Material.COAL_ORE), new ItemStack(Material.COAL));
        breakBlock(block(3, Material.COAL_ORE), new ItemStack(Material.COAL));
        assertEquals(8, exp(Field.MINING));
        breakBlock(block(2, Material.COAL_ORE), new ItemStack(Material.COAL)); // 기록이 지워진 뒤 새로 생긴 광석
        assertEquals(16, exp(Field.MINING));
        breakBlock(block(4, Material.COAL_ORE)); // 맞지 않는 도구라 아이템이 나오지 않음
        assertEquals(16, exp(Field.MINING));
    }

    @Test
    void onlyRipeCropsGiveExp() {
        Block wheat = block(1, Material.WHEAT);
        place(wheat);
        breakBlock(wheat, new ItemStack(Material.WHEAT_SEEDS));
        assertEquals(0, exp(Field.GATHERING));
        wheat = block(1, Material.WHEAT);
        Ageable ripe = (Ageable) wheat.getBlockData();
        ripe.setAge(ripe.getMaximumAge());
        wheat.setBlockData(ripe);
        breakBlock(wheat, new ItemStack(Material.WHEAT));
        assertEquals(4, exp(Field.GATHERING));
    }

    @Test
    void miningTalentsChangeDrops() {
        player.performCommand("rpg field Alice 채광 50"); // 기본 50% + 특성 15%
        profiles.invest(player.getUniqueId(), Talent.RICH_VEIN, 5);
        profiles.invest(player.getUniqueId(), Talent.AUTO_SMELT, 5);
        int ingots = 0;
        int total = 0;
        for (int i = 0; i < 400; i++) {
            ItemStack drop = breakBlock(block(1, Material.IRON_ORE), new ItemStack(Material.RAW_IRON)).getFirst().getItemStack();
            ingots += drop.getType() == Material.IRON_INGOT ? 1 : 0;
            total += drop.getAmount();
        }
        assertEquals(200, ingots, 60);
        assertEquals(660, total, 60);
    }

    @Test
    void craftingGearGivesExpButRepairingDoesNot() {
        craft(new ItemStack(Material.IRON_SWORD), new ItemStack(Material.IRON_INGOT), new ItemStack(Material.IRON_INGOT),
                new ItemStack(Material.STICK));
        assertEquals(18, exp(Field.CRAFTING));
        craft(new ItemStack(Material.LEATHER_HELMET), new ItemStack(Material.LEATHER_HELMET), new ItemStack(Material.RED_DYE));
        craft(new ItemStack(Material.IRON_BLOCK), new ItemStack(Material.IRON_INGOT));
        assertEquals(18, exp(Field.CRAFTING));
    }

    private void craft(ItemStack result, ItemStack... ingredients) {
        InventoryView view = player.openInventory(server.createInventory(player, InventoryType.WORKBENCH));
        CraftingInventory grid = (CraftingInventory) view.getTopInventory();
        ItemStack[] matrix = new ItemStack[9];
        System.arraycopy(ingredients, 0, matrix, 0, ingredients.length);
        grid.setMatrix(matrix);
        var recipe = new ShapelessRecipe(new NamespacedKey("test", "recipe"), result).addIngredient(Material.STICK);
        // MockBukkit은 결과 칸을 재료 목록에 섞어 두므로 결과를 직접 지정한다
        var event = new CraftItemEvent(recipe, view, InventoryType.SlotType.RESULT, 0,
                ClickType.LEFT, InventoryAction.PICKUP_ALL) {
            @Override
            public ItemStack getCurrentItem() {
                return result;
            }
        };
        server.getPluginManager().callEvent(event);
    }

    @Test
    void talentMenuInvestsAndGoesBack() {
        player.performCommand("rpg field Alice 전투 9"); // 3포인트
        player.performCommand("특성 전투");
        clickMenu(20, 5);
        assertEquals(3, profiles.get(player.getUniqueId()).talent(Talent.FURY));
        clickMenu(45, 1);
        clickMenu(25, 1); // 스탯 창의 채광
        clickMenu(20, 1); // 채광은 1레벨이라 포인트가 없음
        assertEquals(0, profiles.get(player.getUniqueId()).talent(Talent.RICH_VEIN));
        player.performCommand("rpg reset Alice");
        assertEquals(0, profiles.get(player.getUniqueId()).talent(Talent.FURY));
    }

    private void clickMenu(int slot, int times) {
        for (int i = 0; i < times; i++) {
            player.simulateInventoryClick(player.getOpenInventory(), ClickType.LEFT, slot);
            server.getScheduler().performOneTick();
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

    /** 메뉴의 54칸은 모두 기능이 있거나 덮개로 가려져 있어야 한다. */
    @Test
    void everyMenuSlotIsEitherUsedOrMasked() throws Exception {
        Properties masks = new Properties();
        masks.load(new InputStreamReader(RpgPlugin.class.getResourceAsStream("/menu-masks.properties"), StandardCharsets.UTF_8));
        Map<String, List<Integer>> used = Map.of("스탯", List.of(4, 19, 21, 37, 39, 23, 25, 41, 43),
                "특성 채광", List.of(4, 20, 22, 24, 39, 41, 45),
                "데미지스킨", List.of(20, 22, 24, 38, 40, 42),
                "스킬", java.util.stream.IntStream.range(0, 54)
                        .filter(slot -> slot == 8 || slot % 9 == 1 || slot % 9 >= 3 && slot % 9 <= 7).boxed().toList());
        Map<String, String> names = Map.of("스탯", "stats", "특성 채광", "mining", "데미지스킨", "skins", "스킬", "skills");
        used.forEach((command, slots) -> {
            player.performCommand(command);
            for (int slot = 0; slot < 54; slot++) {
                boolean masked = masks.containsKey(names.get(command) + "." + slot);
                assertEquals(slots.contains(slot), !masked, command + " " + slot);
                assertEquals(slots.contains(slot), player.getOpenInventory().getTopInventory().getItem(slot) != null);
            }
        });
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
    void nearbyPartyMembersShareRewards() {
        PlayerMock mate = server.addPlayer("Bob");
        PlayerMock far = server.addPlayer("Carol");
        for (PlayerMock other : List.of(mate, far)) {
            player.performCommand("파티 초대 " + other.getName());
            other.performCommand("파티 수락");
        }
        mate.teleport(player.getLocation().add(30, 0, 0));
        far.teleport(player.getLocation().add(60, 0, 0));
        kill(player.getWorld().spawn(player.getLocation(), Zombie.class));
        assertEquals(7, economy.getBalance(player.getUniqueId())); // 130%를 둘이 나눈 6.5
        assertEquals(7, economy.getBalance(mate.getUniqueId()));
        assertEquals(7, profiles.get(mate.getUniqueId()).field(Field.COMBAT).exp());
        assertEquals(0, economy.getBalance(far.getUniqueId()));

        player.performCommand("파티 해산");
        kill(player.getWorld().spawn(player.getLocation(), Zombie.class));
        assertEquals(17, economy.getBalance(player.getUniqueId()));
        assertEquals(7, economy.getBalance(mate.getUniqueId()));
    }

    @Test
    void criticalAndArrowDamage() throws Exception {
        ProfileService profiles = service(folder.resolve("rpg.db"));
        UUID id = player.getUniqueId();
        profiles.setLevel(id, 100);
        profiles.invest(id, Stat.STRENGTH, 50);
        profiles.invest(id, Stat.LUCK, 100); // 30%
        profiles.setFieldLevel(id, Field.COMBAT, 40); // 몬스터 피해 +20%
        Zombie zombie = player.getWorld().spawn(player.getLocation(), Zombie.class);
        Cow cow = player.getWorld().spawn(player.getLocation(), Cow.class);
        Arrow arrow = player.getWorld().spawn(player.getLocation(), Arrow.class);
        arrow.setShooter(player);

        assertEquals(12, damage(profiles, player, zombie, DamageCause.ENTITY_ATTACK, 0.30), 1e-6);
        assertEquals(18, damage(profiles, player, zombie, DamageCause.ENTITY_ATTACK, 0.29), 1e-6);
        assertEquals(10, damage(profiles, player, cow, DamageCause.ENTITY_ATTACK, 0.99), 1e-6);
        assertEquals(17, damage(profiles, arrow, zombie, DamageCause.PROJECTILE, 0.99), 1e-6);
        assertEquals(10, damage(profiles, player, zombie, DamageCause.THORNS, 0), 1e-6);

        profiles.invest(id, Talent.FURY, 5); // +15%
        profiles.invest(id, Talent.PRECISION, 5); // 치명타 40%
        assertEquals(13.5 * 1.5, damage(profiles, player, zombie, DamageCause.ENTITY_ATTACK, 0.39), 1e-6);
    }

    private double damage(ProfileService profiles, Entity damager, Entity victim, DamageCause cause, double roll) {
        var event = new EntityDamageByEntityEvent(damager, victim, cause,
                DamageSource.builder(DamageType.GENERIC).build(), 10);
        var settings = new GearSettings(config, Logger.getAnonymousLogger());
        var items = new GearItems(server.getPluginManager().getPlugin("RPG"), settings, false);
        new CombatListener(profiles, RpgSettings.from(config), new GearBonuses(items, settings, profiles),
                new Passives(server.getPluginManager().getPlugin("RPG"), items, new SkillSettings(config)), new Chance(() -> roll)).onAttack(event);
        return event.getDamage();
    }

    /** 전체 너비가 0이 아니면 화면에서 HUD의 위치가 어긋난다. */
    @Test
    void hudReturnsToItsStartingPoint() throws Exception {
        HudLayout layout = new HudLayout(new Glyphs());
        List<HudLayout.SkillIcon> skills = List.of(new HudLayout.SkillIcon(11, true, 0.37, "12", false),
                new HudLayout.SkillIcon(0, false, 0, "", false), new HudLayout.SkillIcon(2, true, 0, "", true),
                new HudLayout.SkillIcon(3, true, 1, "", false), new HudLayout.SkillIcon(29, true, 0.01, "0.1", false));
        String[] names = {"a", "_ggori_", "WWWWWWWWWWWWWWWW", "한글 이름"};
        for (String name : names) {
            for (int level : new int[] {1, 42, 100}) {
                for (double ratio : new double[] {-1, 0, 0.5, 0.999, 2}) {
                    assertEquals(0, hudWidth(layout.build(name, level, ratio, "20,011,075원", "0억", level > 1, skills)));
                }
            }
        }
        List<Glyphs.Piece> rich = layout.build("a", 1, 0, "9,000,000,000,000,000원", "90,000,000억", false, List.of());
        assertTrue(rich.stream().anyMatch(piece -> piece.text().replaceAll("[\\uF800-\\uF81F]", "").equals("90,000,000억")));
    }

    private static int hudWidth(List<Glyphs.Piece> pieces) throws Exception {
        Properties widths = new Properties();
        widths.load(new InputStreamReader(RpgPlugin.class.getResourceAsStream("/hud-widths.properties"), StandardCharsets.UTF_8));
        int total = 0; // 1/4픽셀 단위
        for (Glyphs.Piece piece : pieces) {
            if (piece.paint() == Glyphs.Paint.FACE) {
                total += 8 * 4;
            }
            for (char c : piece.text().toCharArray()) {
                if (c >= 0xF800 && c <= 0xF809) {
                    total -= 1 << c - 0xF800;
                } else if (c >= 0xF810 && c <= 0xF819) {
                    total += 1 << c - 0xF810;
                } else if (c >= 0xE020 && c <= 0xE026) {
                    total += ((1 << c - 0xE020) + 1) * 4;
                } else if (c == 0xE010) {
                    total += 161 * 4;
                } else if (c == 0xE030) {
                    total += 12 * 4;
                } else if (c == 0xE031) {
                    total += 10 * 4;
                } else if (c >= 0xE03E && c <= 0xE0A0) {
                    total += 19 * 4;
                } else {
                    total += Integer.parseInt(widths.getProperty("%04x".formatted((int) c)).split(",")[0]);
                }
            }
        }
        return total;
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

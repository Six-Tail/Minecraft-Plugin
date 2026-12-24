package kr.kkori.rpg.mob;

import kr.kkori.rpg.Chance;
import kr.kkori.rpg.RpgPlugin;
import kr.kkori.rpg.combat.Rewards;
import kr.kkori.rpg.combat.Rewards.Reward;
import org.bukkit.Location;
import org.bukkit.World.Environment;
import org.bukkit.attribute.Attribute;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Cow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Zombie;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent.RegainReason;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MobLevelsTest {

    private final YamlConfiguration config = YamlConfiguration.loadConfiguration(new InputStreamReader(
            RpgPlugin.class.getResourceAsStream("/config.yml"), StandardCharsets.UTF_8));
    private ServerMock server;
    private Plugin plugin;
    private WorldMock world;
    private Location spawn;
    private double random = 0.5; // 기준 레벨에서 벗어나지 않는 값

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        plugin = MockBukkit.createMockPlugin("RPG");
        world = server.addSimpleWorld("world");
        spawn = new Location(world, 100, 5, 0);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    private MobLevels levels() {
        return new MobLevels(plugin, config, new Chance(() -> random));
    }

    private Zombie zombie(double x) {
        return world.spawn(new Location(world, x, 5, 0), Zombie.class);
    }

    private static double maxHealth(LivingEntity mob) {
        return mob.getAttribute(Attribute.MAX_HEALTH).getValue();
    }

    @Test
    void levelRisesWithDistanceFromSpawn() {
        MobLevels levels = levels();
        assertEquals(1, levels.levelAt(new Location(world, 100, 5, 0), spawn));
        assertEquals(1, levels.levelAt(new Location(world, 349, 5, 0), spawn));
        assertEquals(2, levels.levelAt(new Location(world, 350, 5, 0), spawn));
        assertEquals(2, levels.levelAt(new Location(world, -150, 200, 0), spawn)); // 높이는 상관없다
        assertEquals(37, levels.levelAt(new Location(world, 100, 5, 2000), spawn));
        assertEquals(100, levels.levelAt(new Location(world, 100000, 5, 0), spawn));
    }

    @Test
    void endStartsFromItsCentralIsland() {
        WorldMock end = new WorldMock(org.bukkit.Material.END_STONE, 3);
        end.setEnvironment(Environment.THE_END);
        assertEquals(60, levels().levelAt(new Location(end, 0, 60, 0), spawn));
        assertEquals(80, levels().levelAt(new Location(end, 1000, 60, 0), spawn));
    }

    @Test
    void levelScalesHealthOnceAndIsRemembered() {
        MobLevels levels = levels();
        Zombie zombie = zombie(100 + 200 + 50 * 9); // 레벨 10
        zombie.setHealth(10);
        levels.apply(zombie, spawn);
        assertEquals(10, levels.level(zombie));
        assertEquals(20 * 1.72, maxHealth(zombie), 1e-6);
        assertEquals(10 * 1.72, zombie.getHealth(), 1e-6); // 다친 비율은 그대로
        zombie.teleport(spawn);
        levels.apply(zombie, spawn);
        assertEquals(10, levels.level(zombie));
        assertEquals(20 * 1.72, maxHealth(zombie), 1e-6);
        config.set("mob-levels.per-level.health", 0); // 설정을 바꾸면 다시 나타날 때 따라간다
        levels().apply(zombie, spawn);
        assertEquals(20, maxHealth(zombie), 1e-6);
        assertEquals(10, zombie.getHealth(), 1e-6);
    }

    @Test
    void levelsVaryButStayInRange() {
        random = 0;
        Zombie low = zombie(100);
        levels().apply(low, spawn);
        assertEquals(1, levels().level(low));
        random = 0.999;
        Zombie high = zombie(100);
        levels().apply(high, spawn);
        assertEquals(3, levels().level(high));
        Zombie far = zombie(100000);
        levels().apply(far, spawn);
        assertEquals(100, levels().level(far));
    }

    @Test
    void animalsHaveNoLevel() {
        Cow cow = world.spawn(new Location(world, 5000, 5, 0), Cow.class);
        double health = maxHealth(cow);
        levels().apply(cow, spawn);
        assertEquals(0, levels().level(cow));
        assertEquals(health, maxHealth(cow));
    }

    @Test
    void rewardsGrowWithLevel() {
        MobLevels levels = levels();
        Rewards rewards = new Rewards(config, levels, Logger.getLogger("test"));
        Zombie zombie = zombie(100 + 200 + 50 * 10); // 레벨 11
        assertEquals(new Reward(10, 10), rewards.of(zombie));
        levels.apply(zombie, spawn);
        assertEquals(new Reward(20, 14), rewards.of(zombie));
        assertEquals(1.1, rewards.gearMultiplier(zombie), 1e-9);
        assertEquals(1, rewards.multiplier(zombie));
        config.set("mob-levels.enabled", false);
        assertEquals(0, levels().level(zombie));
    }

    private double damage(LivingEntity victim, Entity source, DamageType type, DamageCause cause, double amount) {
        DamageSource.Builder builder = DamageSource.builder(type);
        if (source != null) {
            builder.withCausingEntity(source).withDirectEntity(source);
        }
        EntityDamageEvent event = new EntityDamageEvent(victim, cause, builder.build(), amount);
        new MobLevelListener(plugin, levels()).onDamage(event);
        return event.getDamage();
    }

    @Test
    void levelChangesDamageDealtAndDamageFromNature() {
        LivingEntity player = server.addPlayer();
        Zombie zombie = zombie(100 + 200 + 50 * 10); // 레벨 11
        levels().apply(zombie, spawn);
        assertEquals(5.2, damage(player, zombie, DamageType.MOB_ATTACK, DamageCause.ENTITY_ATTACK, 4), 1e-6);
        assertEquals(22, damage(player, zombie, DamageType.EXPLOSION, DamageCause.ENTITY_EXPLOSION, 20), 1e-6);
        assertEquals(4, damage(player, null, DamageType.FALL, DamageCause.FALL, 4));
        assertEquals(4, damage(zombie, player, DamageType.PLAYER_ATTACK, DamageCause.ENTITY_ATTACK, 4));
        assertEquals(1.8, damage(zombie, null, DamageType.ON_FIRE, DamageCause.FIRE_TICK, 1), 1e-6);
        zombie.setHealth(2);
        assertEquals(1, damage(zombie, null, DamageType.MAGIC, DamageCause.POISON, 1), 1e-6); // 독으로는 죽지 않는다
        EntityRegainHealthEvent heal = new EntityRegainHealthEvent(zombie, 10, RegainReason.WITHER_SPAWN);
        new MobLevelListener(plugin, levels()).onRegain(heal);
        assertEquals(18, heal.getAmount(), 1e-6);
        assertTrue(levels().healthRatio(player) == 1);
    }
}

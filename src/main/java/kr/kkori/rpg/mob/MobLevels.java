package kr.kkori.rpg.mob;

import kr.kkori.rpg.Chance;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.World.Environment;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.attribute.AttributeModifier.Operation;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.EnumMap;
import java.util.Map;

/** 몬스터의 레벨. 스폰에서 멀수록 높고, 레벨에 따라 체력과 피해와 보상이 커진다. */
public final class MobLevels {

    /** 레벨마다 커지는 것과 config.yml의 이름 */
    public enum Growth {
        HEALTH("health"), DAMAGE("damage"), EXPLOSION("explosion"), EXP("exp"), MONEY("money"), GEAR("gear");

        private final String key;

        Growth(String key) {
            this.key = key;
        }
    }

    /**
     * @param start          가장 가까운 곳의 레벨
     * @param safe           이 거리까지는 레벨이 오르지 않는다
     * @param blocksPerLevel 0이면 멀어져도 레벨이 오르지 않는다
     */
    private record Zone(int start, double safe, double blocksPerLevel) {

        private static Zone from(ConfigurationSection config, String name) {
            String path = "mob-levels.worlds." + name + ".";
            return new Zone(Math.max(1, config.getInt(path + "start")), Math.max(0, config.getDouble(path + "safe-distance")),
                    Math.max(0, config.getDouble(path + "blocks-per-level")));
        }

        private int level(double distance) {
            return blocksPerLevel == 0 ? start : start + (int) (Math.max(0, distance - safe) / blocksPerLevel);
        }
    }

    private final NamespacedKey levelKey;
    private final NamespacedKey healthKey;
    private final Chance chance;
    private final boolean enabled;
    private final int maxLevel;
    private final int variation;
    private final Zone overworld;
    private final Zone nether;
    private final Zone end;
    private final Map<Growth, Double> perLevel = new EnumMap<>(Growth.class);

    public MobLevels(Plugin plugin, ConfigurationSection config, Chance chance) {
        this.levelKey = new NamespacedKey(plugin, "mob_level");
        this.healthKey = new NamespacedKey(plugin, "mob_level_health");
        this.chance = chance;
        this.enabled = config.getBoolean("mob-levels.enabled");
        this.maxLevel = Math.max(1, config.getInt("mob-levels.max-level"));
        this.variation = Math.max(0, config.getInt("mob-levels.variation"));
        this.overworld = Zone.from(config, "overworld");
        this.nether = Zone.from(config, "nether");
        this.end = Zone.from(config, "end");
        for (Growth growth : Growth.values()) {
            perLevel.put(growth, Math.max(0, config.getDouble("mob-levels.per-level." + growth.key)));
        }
    }

    public boolean isEnabled() {
        return enabled;
    }

    /**
     * 그 자리의 기준 레벨. 실제 몬스터는 여기서 조금씩 다르다.
     *
     * @param spawn 기본 월드의 스폰
     */
    int levelAt(Location at, Location spawn) {
        World world = at.getWorld();
        Zone zone = world.getEnvironment() == Environment.NETHER ? nether
                : world.getEnvironment() == Environment.THE_END ? end : overworld;
        // 네더는 좌표가 8분의 1로 줄어들고, 엔드는 스폰과 관계없이 가운데 섬에서 시작한다
        double scale = zone == end ? 0 : 1 / world.getCoordinateScale();
        double distance = Math.hypot(at.getX() - spawn.getX() * scale, at.getZ() - spawn.getZ() * scale);
        return Math.min(maxLevel, zone.level(distance));
    }

    /** 그 자리에 나타나는 몬스터의 기준 레벨. 몬스터 레벨을 쓰지 않으면 0 */
    public int levelAt(Location at) {
        return enabled ? levelAt(at, Bukkit.getWorlds().getFirst().getSpawnLocation()) : 0;
    }

    /** 처음 보는 몬스터의 레벨을 정하고, 레벨에 맞는 체력을 준다. 이미 정한 레벨은 바꾸지 않는다. */
    void apply(LivingEntity mob, Location spawn) {
        if (!enabled || !(mob instanceof Enemy) || mob.isDead()) {
            return;
        }
        if (!mob.getPersistentDataContainer().has(levelKey, PersistentDataType.INTEGER)) {
            int level = levelAt(mob.getLocation(), spawn) + chance.below(variation * 2 + 1) - variation;
            mob.getPersistentDataContainer().set(levelKey, PersistentDataType.INTEGER, Math.clamp(level, 1, maxLevel));
        }
        AttributeInstance maxHealth = mob.getAttribute(Attribute.MAX_HEALTH);
        if (maxHealth == null) {
            return;
        }
        double filled = mob.getHealth() / maxHealth.getValue();
        maxHealth.removeModifier(healthKey);
        double original = maxHealth.getValue();
        double amount = multiplier(mob, Growth.HEALTH) - 1;
        if (amount > 0) {
            maxHealth.addModifier(new AttributeModifier(healthKey, amount, Operation.MULTIPLY_SCALAR_1));
            double limited = maxHealth.getValue() / original - 1;
            if (limited < amount - 1e-6) { // 서버의 최대 체력 한도에 걸리면 실제로 늘어난 만큼만 적어 둔다
                maxHealth.removeModifier(healthKey);
                maxHealth.addModifier(new AttributeModifier(healthKey, limited, Operation.MULTIPLY_SCALAR_1));
            }
        }
        mob.setHealth(Math.clamp(filled, 0, 1) * maxHealth.getValue());
    }

    /** 레벨이 없는 대상은 0 */
    public int level(Entity entity) {
        return enabled ? entity.getPersistentDataContainer().getOrDefault(levelKey, PersistentDataType.INTEGER, 0) : 0;
    }

    /** 레벨 1의 몇 배인지. 레벨이 없으면 1 */
    public double multiplier(Entity entity, Growth growth) {
        return 1 + perLevel.get(growth) / 100 * Math.max(0, level(entity) - 1);
    }

    /** 레벨 덕분에 체력이 원래의 몇 배가 됐는지 */
    double healthRatio(LivingEntity mob) {
        AttributeInstance maxHealth = level(mob) == 0 ? null : mob.getAttribute(Attribute.MAX_HEALTH);
        AttributeModifier modifier = maxHealth == null ? null : maxHealth.getModifier(healthKey);
        return modifier == null ? 1 : 1 + modifier.getAmount();
    }
}

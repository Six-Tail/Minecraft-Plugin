package kr.kkori.rpg.combat;

import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Logger;

/** 몬스터별 경험치와 돈 */
public final class Rewards {

    public record Reward(long exp, long money) {

        private static final Reward NONE = new Reward(0, 0);

        private static Reward from(ConfigurationSection section) {
            return section == null ? NONE
                    : new Reward(Math.max(0, section.getLong("exp")), Math.max(0, section.getLong("money")));
        }

        private Reward times(double multiplier) {
            return new Reward(Math.round(exp * multiplier), Math.round(money * multiplier));
        }
    }

    private final Map<EntityType, Reward> mobs = new HashMap<>();
    private final Reward fallback;
    private final double spawnerMultiplier;

    public Rewards(ConfigurationSection config, Logger logger) {
        this.fallback = Reward.from(config.getConfigurationSection("rewards.default"));
        this.spawnerMultiplier = Math.max(0, config.getDouble("rewards.spawner-multiplier"));
        ConfigurationSection section = config.getConfigurationSection("rewards.mobs");
        if (section == null) {
            return;
        }
        for (String name : section.getKeys(false)) {
            NamespacedKey key = NamespacedKey.fromString(name.toLowerCase(Locale.ROOT));
            EntityType type = key == null ? null : Registry.ENTITY_TYPE.get(key);
            if (type == null) {
                logger.warning("config.yml의 rewards.mobs에 알 수 없는 몬스터가 있습니다: " + name);
            } else {
                mobs.put(type, Reward.from(section.getConfigurationSection(name)));
            }
        }
    }

    public Reward of(Entity entity) {
        Reward reward = mobs.getOrDefault(entity.getType(), entity instanceof Enemy ? fallback : Reward.NONE);
        double multiplier = multiplier(entity);
        return multiplier == 1 ? reward : reward.times(multiplier);
    }

    /** 스포너에서 나온 몬스터면 설정한 배율, 아니면 1 */
    public double multiplier(Entity entity) {
        SpawnReason reason = entity.getEntitySpawnReason();
        boolean farmed = reason == SpawnReason.SPAWNER || reason == SpawnReason.TRIAL_SPAWNER;
        return farmed ? spawnerMultiplier : 1;
    }
}

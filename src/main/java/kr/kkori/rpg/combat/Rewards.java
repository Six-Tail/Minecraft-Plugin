package kr.kkori.rpg.combat;

import kr.kkori.rpg.mob.MobLevels;
import kr.kkori.rpg.mob.MobLevels.Growth;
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

/** 몬스터별 경험치와 돈. 레벨이 높은 몬스터일수록 많다. */
public final class Rewards {

    public record Reward(long exp, long money) {

        private static final Reward NONE = new Reward(0, 0);

        private static Reward from(ConfigurationSection section) {
            return section == null ? NONE
                    : new Reward(Math.max(0, section.getLong("exp")), Math.max(0, section.getLong("money")));
        }

        /**
         * 여럿이 나눌 때 한 사람의 몫. 보상이 있으면 적어도 1은 받는다.
         *
         * @param bonus 받는 사람이 한 명 늘 때마다 커지는 합계 (%)
         */
        public Reward share(int people, double bonus) {
            double portion = (1 + bonus / 100 * (people - 1)) / people;
            return new Reward(exp == 0 ? 0 : Math.max(1, Math.round(exp * portion)),
                    money == 0 ? 0 : Math.max(1, Math.round(money * portion)));
        }

        private Reward times(double expMultiplier, double moneyMultiplier) {
            return new Reward(Math.round(exp * expMultiplier), Math.round(money * moneyMultiplier));
        }
    }

    private final Map<EntityType, Reward> mobs = new HashMap<>();
    private final Reward fallback;
    private final double spawnerMultiplier;
    private final MobLevels levels;

    public Rewards(ConfigurationSection config, MobLevels levels, Logger logger) {
        this.levels = levels;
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
        return reward.times(multiplier * levels.multiplier(entity, Growth.EXP),
                multiplier * levels.multiplier(entity, Growth.MONEY));
    }

    /** 장비가 나올 확률에 곱하는 배율 */
    public double gearMultiplier(Entity entity) {
        return multiplier(entity) * levels.multiplier(entity, Growth.GEAR);
    }

    /** 스포너에서 나온 몬스터면 설정한 배율, 아니면 1 */
    public double multiplier(Entity entity) {
        SpawnReason reason = entity.getEntitySpawnReason();
        boolean farmed = reason == SpawnReason.SPAWNER || reason == SpawnReason.TRIAL_SPAWNER;
        return farmed ? spawnerMultiplier : 1;
    }
}

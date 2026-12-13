package kr.kkori.rpg;

import kr.kkori.rpg.profile.Stat;
import org.bukkit.configuration.ConfigurationSection;

import java.util.EnumMap;
import java.util.Map;

public record RpgSettings(int maxLevel, int pointsPerLevel, int maxStat, double expBase, double expExponent,
                          Map<Stat, Double> effectPerPoint, double criticalDamage) {

    public static RpgSettings from(ConfigurationSection config) {
        Map<Stat, Double> effects = new EnumMap<>(Stat.class);
        for (Stat stat : Stat.values()) {
            effects.put(stat, Math.max(0, config.getDouble("stats." + stat.key())));
        }
        return new RpgSettings(
                Math.max(1, config.getInt("max-level")),
                Math.max(0, config.getInt("points-per-level")),
                Math.max(1, config.getInt("max-stat")),
                Math.max(1, config.getDouble("exp.base")),
                Math.max(0, config.getDouble("exp.exponent")),
                effects,
                Math.max(1, config.getDouble("critical-damage")));
    }

    /** 해당 레벨에서 다음 레벨로 가는 데 필요한 경험치 */
    public long expToNext(int level) {
        return Math.max(1, Math.round(expBase * Math.pow(level, expExponent)));
    }

    /** 투자한 포인트의 효과. 공격력, 이동 속도, 치명타 확률은 % 단위 */
    public double effect(Stat stat, int points) {
        return effectPerPoint.get(stat) * points;
    }
}

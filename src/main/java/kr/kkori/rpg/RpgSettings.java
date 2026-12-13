package kr.kkori.rpg;

import kr.kkori.rpg.profile.Field;
import kr.kkori.rpg.profile.Profile;
import kr.kkori.rpg.profile.Stat;
import kr.kkori.rpg.profile.Talent;
import org.bukkit.configuration.ConfigurationSection;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Function;

public record RpgSettings(int maxLevel, int pointsPerLevel, int maxStat, double expBase, double expExponent,
                          Map<Stat, Double> statPerPoint, double criticalDamage,
                          int maxFieldLevel, int levelsPerTalentPoint, int maxTalent,
                          double fieldExpBase, double fieldExpExponent,
                          Map<Field, Double> fieldBonusPerLevel, Map<Field, Double> overallShare,
                          Map<Talent, Double> talentPerPoint) {

    public static RpgSettings from(ConfigurationSection config) {
        return new RpgSettings(
                Math.max(1, config.getInt("max-level")),
                Math.max(0, config.getInt("points-per-level")),
                Math.max(1, config.getInt("max-stat")),
                Math.max(1, config.getDouble("exp.base")),
                Math.max(0, config.getDouble("exp.exponent")),
                values(config, "stats", Stat.class, Stat::key),
                Math.max(1, config.getDouble("critical-damage")),
                Math.max(1, config.getInt("fields.max-level")),
                Math.max(1, config.getInt("fields.levels-per-talent-point")),
                Math.max(1, config.getInt("fields.max-talent")),
                Math.max(1, config.getDouble("fields.exp.base")),
                Math.max(0, config.getDouble("fields.exp.exponent")),
                values(config, "fields.bonus-per-level", Field.class, Field::key),
                values(config, "fields.overall-share", Field.class, Field::key),
                values(config, "talents", Talent.class, Talent::key));
    }

    private static <K extends Enum<K>> Map<K, Double> values(ConfigurationSection config, String path,
                                                             Class<K> type, Function<K, String> key) {
        Map<K, Double> values = new EnumMap<>(type);
        for (K constant : type.getEnumConstants()) {
            values.put(constant, Math.max(0, config.getDouble(path + "." + key.apply(constant))));
        }
        return values;
    }

    /** 종합 레벨의 다음 레벨에 필요한 경험치 */
    public long expToNext(int level) {
        return Math.max(1, Math.round(expBase * Math.pow(level, expExponent)));
    }

    /** 분야 레벨의 다음 레벨에 필요한 경험치 */
    public long fieldExpToNext(int level) {
        return Math.max(1, Math.round(fieldExpBase * Math.pow(level, fieldExpExponent)));
    }

    /** 투자한 포인트의 효과. 공격력, 이동 속도, 치명타 확률은 % 단위 */
    public double effect(Stat stat, int points) {
        return statPerPoint.get(stat) * points;
    }

    /** 특성 효과 (% 단위) */
    public double effect(Talent talent, int points) {
        return talentPerPoint.get(talent) * points;
    }

    public double effect(Profile profile, Stat stat) {
        return effect(stat, profile.stat(stat));
    }

    public double effect(Profile profile, Talent talent) {
        return effect(talent, profile.talent(talent));
    }

    /** 분야 레벨에 따라 저절로 붙는 보너스 (% 단위) */
    public double bonus(Profile profile, Field field) {
        return fieldBonusPerLevel.get(field) * profile.field(field).level();
    }
}

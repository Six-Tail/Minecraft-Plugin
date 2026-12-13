package kr.kkori.rpg.profile;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;

/**
 * 플레이어의 성장 정보. 남은 포인트는 레벨과 투자 내역으로 계산하므로 따로 저장하지 않는다.
 *
 * @param overall 스탯 포인트를 주는 종합 레벨
 */
public record Profile(UUID id, Progress overall, Map<Stat, Integer> stats,
                      Map<Field, Progress> fields, Map<Talent, Integer> talents) {

    public Profile {
        stats = Collections.unmodifiableMap(copy(Stat.class, stats));
        fields = Collections.unmodifiableMap(copy(Field.class, fields));
        talents = Collections.unmodifiableMap(copy(Talent.class, talents));
    }

    public static Profile fresh(UUID id) {
        return new Profile(id, Progress.START, Map.of(), Map.of(), Map.of());
    }

    public int stat(Stat stat) {
        return stats.getOrDefault(stat, 0);
    }

    public Progress field(Field field) {
        return fields.getOrDefault(field, Progress.START);
    }

    public int talent(Talent talent) {
        return talents.getOrDefault(talent, 0);
    }

    public int spentStatPoints() {
        return stats.values().stream().mapToInt(Integer::intValue).sum();
    }

    public int spentTalentPoints(Field field) {
        return Talent.of(field).stream().mapToInt(this::talent).sum();
    }

    public Profile withOverall(Progress progress) {
        return new Profile(id, progress, stats, fields, talents);
    }

    public Profile withStat(Stat stat, int points) {
        Map<Stat, Integer> changed = copy(Stat.class, stats);
        changed.put(stat, points);
        return new Profile(id, overall, changed, fields, talents);
    }

    public Profile withoutStats() {
        return new Profile(id, overall, Map.of(), fields, talents);
    }

    public Profile withField(Field field, Progress progress) {
        Map<Field, Progress> changed = copy(Field.class, fields);
        changed.put(field, progress);
        return new Profile(id, overall, stats, changed, talents);
    }

    public Profile withTalent(Talent talent, int points) {
        Map<Talent, Integer> changed = copy(Talent.class, talents);
        changed.put(talent, points);
        return new Profile(id, overall, stats, fields, changed);
    }

    public Profile withoutTalents(Field field) {
        Map<Talent, Integer> changed = copy(Talent.class, talents);
        changed.keySet().removeAll(Talent.of(field));
        return new Profile(id, overall, stats, fields, changed);
    }

    // EnumMap의 복사 생성자는 빈 일반 Map을 받으면 예외를 던진다
    private static <K extends Enum<K>, V> Map<K, V> copy(Class<K> type, Map<K, V> source) {
        Map<K, V> copy = new EnumMap<>(type);
        copy.putAll(source);
        return copy;
    }
}

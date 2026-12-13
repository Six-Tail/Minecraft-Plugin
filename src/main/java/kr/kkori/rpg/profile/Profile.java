package kr.kkori.rpg.profile;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;

/** 플레이어의 성장 정보. 남은 포인트는 레벨과 투자한 스탯으로 계산하므로 따로 저장하지 않는다. */
public record Profile(UUID id, int level, long exp, Map<Stat, Integer> stats) {

    public Profile {
        stats = Collections.unmodifiableMap(copy(stats));
    }

    public static Profile fresh(UUID id) {
        return new Profile(id, 1, 0, Map.of());
    }

    public int stat(Stat stat) {
        return stats.getOrDefault(stat, 0);
    }

    public int spentPoints() {
        return stats.values().stream().mapToInt(Integer::intValue).sum();
    }

    public Profile withProgress(int newLevel, long newExp) {
        return new Profile(id, newLevel, newExp, stats);
    }

    public Profile withStat(Stat stat, int value) {
        Map<Stat, Integer> changed = copy(stats);
        changed.put(stat, value);
        return new Profile(id, level, exp, changed);
    }

    public Profile withoutStats() {
        return new Profile(id, level, exp, Map.of());
    }

    // EnumMap의 복사 생성자는 빈 일반 Map을 받으면 예외를 던진다
    private static Map<Stat, Integer> copy(Map<Stat, Integer> source) {
        Map<Stat, Integer> copy = new EnumMap<>(Stat.class);
        copy.putAll(source);
        return copy;
    }
}

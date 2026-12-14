package kr.kkori.rpg.skill;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.IntSupplier;

/** 플레이어별 재사용 대기시간. 나갔다 들어와도 남은 시간이 유지된다. */
public final class Cooldowns {

    private final IntSupplier currentTick;
    private final Map<UUID, Map<Skill, Integer>> readyAt = new HashMap<>();

    public Cooldowns(IntSupplier currentTick) {
        this.currentTick = currentTick;
    }

    void start(UUID playerId, Skill skill, int ticks) {
        readyAt.computeIfAbsent(playerId, id -> new EnumMap<>(Skill.class)).put(skill, currentTick.getAsInt() + ticks);
    }

    void clear(UUID playerId) {
        readyAt.remove(playerId);
    }

    /** 남은 시간(틱). 쓸 수 있으면 0 */
    public int remaining(UUID playerId, Skill skill) {
        int ready = readyAt.getOrDefault(playerId, Map.of()).getOrDefault(skill, 0);
        return Math.max(0, ready - currentTick.getAsInt());
    }
}

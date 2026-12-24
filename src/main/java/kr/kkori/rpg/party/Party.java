package kr.kkori.rpg.party;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** 함께 사냥하는 무리. 들어온 순서대로 이름과 함께 기억한다. */
public final class Party {

    private final Map<UUID, String> members = new LinkedHashMap<>();
    private UUID leader;

    Party(UUID leader, String name) {
        this.leader = leader;
        members.put(leader, name);
    }

    public UUID leader() {
        return leader;
    }

    public boolean isLeader(UUID playerId) {
        return leader.equals(playerId);
    }

    /** 들어온 순서의 UUID와 이름 */
    public Map<UUID, String> members() {
        return Collections.unmodifiableMap(members);
    }

    public int size() {
        return members.size();
    }

    public Optional<UUID> find(String name) {
        return members.entrySet().stream().filter(member -> member.getValue().equalsIgnoreCase(name))
                .map(Map.Entry::getKey).findFirst();
    }

    void add(UUID playerId, String name) {
        members.put(playerId, name);
    }

    void remove(UUID playerId) {
        members.remove(playerId);
    }

    void lead(UUID playerId) {
        leader = playerId;
    }
}

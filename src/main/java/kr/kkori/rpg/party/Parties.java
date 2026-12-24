package kr.kkori.rpg.party;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.LongSupplier;
import java.util.stream.Stream;

/** 파티와 초대. 저장하지 않으므로 서버를 다시 켜면 모두 사라진다. */
public final class Parties {

    public enum Invited { SENT, NOT_LEADER, FULL, HAS_PARTY }

    public enum Joined { DONE, NO_INVITE, FULL, HAS_PARTY }

    private final PartySettings settings;
    private final LongSupplier clock;
    private final Map<UUID, Party> parties = new HashMap<>();
    /** 초대받은 사람 → 초대한 사람 → 끝나는 시각 */
    private final Map<UUID, Map<UUID, Long>> invites = new HashMap<>();

    /** @param clock 지금 시각 (밀리초) */
    public Parties(PartySettings settings, LongSupplier clock) {
        this.settings = settings;
        this.clock = clock;
    }

    public PartySettings settings() {
        return settings;
    }

    /** @return 파티가 없으면 null */
    public Party of(UUID playerId) {
        return parties.get(playerId);
    }

    /** 파티가 없어도 초대할 수 있으며, 파티는 상대가 수락할 때 만들어진다. */
    public Invited invite(UUID inviter, UUID invitee) {
        Party party = of(inviter);
        if (party != null && !party.isLeader(inviter)) {
            return Invited.NOT_LEADER;
        }
        if (of(invitee) != null) {
            return Invited.HAS_PARTY;
        }
        if (party != null && party.size() >= settings.maxSize()) {
            return Invited.FULL;
        }
        invites.computeIfAbsent(invitee, id -> new HashMap<>())
                .put(inviter, clock.getAsLong() + settings.inviteSeconds() * 1000L);
        return Invited.SENT;
    }

    /** 아직 수락할 수 있는 초대를 보낸 사람들 */
    public List<UUID> inviters(UUID invitee) {
        Map<UUID, Long> received = invites.get(invitee);
        if (received == null) {
            return List.of();
        }
        received.values().removeIf(end -> end <= clock.getAsLong());
        if (received.isEmpty()) {
            invites.remove(invitee);
        }
        return List.copyOf(received.keySet());
    }

    public Joined accept(Player invitee, Player inviter) {
        UUID id = invitee.getUniqueId();
        if (of(id) != null) {
            return Joined.HAS_PARTY;
        }
        Party party = of(inviter.getUniqueId());
        if (!inviters(id).contains(inviter.getUniqueId()) || party != null && !party.isLeader(inviter.getUniqueId())) {
            return Joined.NO_INVITE;
        }
        if (party != null && party.size() >= settings.maxSize()) {
            return Joined.FULL;
        }
        if (party == null) {
            party = new Party(inviter.getUniqueId(), inviter.getName());
            parties.put(inviter.getUniqueId(), party);
        }
        party.add(id, invitee.getName());
        parties.put(id, party);
        invites.remove(id);
        return Joined.DONE;
    }

    /** @return 받은 초대가 있었는지 */
    public boolean decline(UUID invitee, UUID inviter) {
        boolean received = inviters(invitee).contains(inviter);
        if (received) {
            invites.get(invitee).remove(inviter);
        }
        return received;
    }

    /** 파티에서 뺀다. 파티장이 나가면 접속 중인 다음 사람이 이어받고, 혼자 남으면 파티가 없어진다. */
    public void remove(UUID playerId) {
        Party party = parties.remove(playerId);
        if (party == null) {
            return;
        }
        party.remove(playerId);
        if (party.size() < 2) {
            disband(party);
        } else if (party.isLeader(playerId)) {
            party.lead(online(party).map(Player::getUniqueId).findFirst().orElse(party.members().keySet().iterator().next()));
        }
    }

    public void disband(Party party) {
        party.members().keySet().forEach(parties::remove);
    }

    public void promote(Party party, UUID playerId) {
        party.lead(playerId);
    }

    /**
     * 접속을 끊어도 파티에는 남는다. 파티장이면 접속 중인 사람에게 넘기고, 모두 나가면 파티가 없어진다.
     *
     * @return 새 파티장. 바뀌지 않았으면 비어 있다.
     */
    Optional<Player> quit(UUID playerId) {
        invites.remove(playerId);
        invites.values().forEach(received -> received.remove(playerId));
        Party party = of(playerId);
        if (party == null) {
            return Optional.empty();
        }
        Optional<Player> next = online(party).filter(member -> !member.getUniqueId().equals(playerId)).findFirst();
        if (next.isEmpty()) {
            disband(party);
        } else if (party.isLeader(playerId)) {
            party.lead(next.get().getUniqueId());
            return next;
        }
        return Optional.empty();
    }

    public static Stream<Player> online(Party party) {
        return party.members().keySet().stream().map(Bukkit::getPlayer).filter(Objects::nonNull);
    }

    /** 접속 중인 다른 파티원. 들어온 순서대로 */
    public List<Player> mates(Player player) {
        Party party = of(player.getUniqueId());
        return party == null ? List.of() : online(party).filter(member -> !member.equals(player)).toList();
    }

    /** 처치 보상을 함께 받을 만큼 가까이 살아 있는지 */
    public boolean isNear(Player player, Player mate) {
        return !mate.isDead() && player.getWorld().equals(mate.getWorld())
                && player.getLocation().distanceSquared(mate.getLocation()) <= settings.shareRange() * settings.shareRange();
    }

    /** 처치 보상을 받을 사람. 처치한 사람이 맨 앞이다. */
    public List<Player> sharers(Player killer) {
        return Stream.concat(Stream.of(killer), mates(killer).stream().filter(mate -> isNear(killer, mate))).toList();
    }

    /** 서로 다치게 할 수 없는 사이인지 */
    public boolean areAllies(Player one, Player other) {
        Party party = settings.friendlyFire() ? null : of(one.getUniqueId());
        return party != null && party == of(other.getUniqueId());
    }
}

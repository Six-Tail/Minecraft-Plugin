package kr.kkori.rpg.party;

import kr.kkori.rpg.combat.Rewards.Reward;
import kr.kkori.rpg.party.Parties.Invited;
import kr.kkori.rpg.party.Parties.Joined;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PartiesTest {

    private long now;
    private final Parties parties = parties(false);
    private PlayerMock alice;
    private PlayerMock bob;
    private PlayerMock carol;
    private PlayerMock dave;

    private Parties parties(boolean friendlyFire) {
        return new Parties(new PartySettings(3, 48, 30, 60, friendlyFire), () -> now);
    }

    @BeforeEach
    void setUp() {
        ServerMock server = MockBukkit.mock();
        alice = server.addPlayer("Alice");
        bob = server.addPlayer("Bob");
        carol = server.addPlayer("Carol");
        dave = server.addPlayer("Dave");
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    private static Joined join(Parties parties, Player leader, Player member) {
        parties.invite(leader.getUniqueId(), member.getUniqueId());
        return parties.accept(member, leader);
    }

    @Test
    void partyIsMadeWhenAnInviteIsAccepted() {
        assertEquals(Invited.SENT, parties.invite(alice.getUniqueId(), bob.getUniqueId()));
        assertNull(parties.of(alice.getUniqueId()));
        assertEquals(Joined.NO_INVITE, parties.accept(bob, carol));
        assertEquals(Joined.DONE, parties.accept(bob, alice));
        assertTrue(parties.of(bob.getUniqueId()).isLeader(alice.getUniqueId()));
        assertEquals(List.of(bob), parties.mates(alice));
        assertEquals(Joined.HAS_PARTY, parties.accept(bob, alice));
    }

    @Test
    void invitesExpireAndCanBeDeclined() {
        parties.invite(alice.getUniqueId(), bob.getUniqueId());
        now = 59_999;
        assertEquals(List.of(alice.getUniqueId()), parties.inviters(bob.getUniqueId()));
        now = 60_000;
        assertEquals(Joined.NO_INVITE, parties.accept(bob, alice));
        parties.invite(alice.getUniqueId(), bob.getUniqueId());
        assertTrue(parties.decline(bob.getUniqueId(), alice.getUniqueId()));
        assertFalse(parties.decline(bob.getUniqueId(), alice.getUniqueId()));
        assertEquals(Joined.NO_INVITE, parties.accept(bob, alice));
    }

    @Test
    void onlyTheLeaderInvitesUntilFull() {
        parties.invite(alice.getUniqueId(), dave.getUniqueId());
        join(parties, alice, bob);
        assertEquals(Invited.NOT_LEADER, parties.invite(bob.getUniqueId(), carol.getUniqueId()));
        assertEquals(Invited.HAS_PARTY, parties.invite(carol.getUniqueId(), bob.getUniqueId()));
        join(parties, alice, carol);
        assertEquals(Joined.FULL, parties.accept(dave, alice)); // 초대받은 사이에 가득 찼다
        parties.remove(carol.getUniqueId());
        assertEquals(Invited.SENT, parties.invite(alice.getUniqueId(), carol.getUniqueId()));
    }

    @Test
    void leadershipPassesOnAndLonelyPartiesEnd() {
        join(parties, alice, bob);
        join(parties, alice, carol);
        parties.remove(alice.getUniqueId());
        assertTrue(parties.of(carol.getUniqueId()).isLeader(bob.getUniqueId()));
        parties.remove(carol.getUniqueId());
        assertNull(parties.of(bob.getUniqueId()));
    }

    @Test
    void leavingTheServerKeepsMembership() {
        join(parties, alice, bob);
        assertEquals(bob, parties.quit(alice.getUniqueId()).orElseThrow());
        alice.disconnect();
        assertEquals(2, parties.of(bob.getUniqueId()).size());
        assertEquals(List.of(), parties.mates(bob));
        alice.reconnect();
        assertEquals(List.of(alice), parties.mates(bob));
        parties.quit(bob.getUniqueId());
        bob.disconnect();
        parties.quit(alice.getUniqueId());
        assertNull(parties.of(bob.getUniqueId()));
    }

    @Test
    void rewardIsSplitWithABonus() {
        Reward reward = new Reward(1000, 1);
        assertEquals(reward, reward.share(1, 30));
        assertEquals(new Reward(650, 1), reward.share(2, 30));
        assertEquals(new Reward(440, 1), reward.share(5, 30));
        assertEquals(new Reward(0, 0), new Reward(0, 0).share(3, 30));
    }

    private boolean blocked(Parties parties, Player attacker, Player victim) {
        EntityDamageByEntityEvent event = new EntityDamageByEntityEvent(attacker, victim, DamageCause.ENTITY_ATTACK,
                DamageSource.builder(DamageType.PLAYER_ATTACK).withCausingEntity(attacker).withDirectEntity(attacker).build(), 1);
        new PartyListener(parties).onAttack(event);
        return event.isCancelled();
    }

    @Test
    void membersCannotHurtEachOther() {
        join(parties, alice, bob);
        assertTrue(blocked(parties, alice, bob));
        assertFalse(blocked(parties, alice, carol));
        assertFalse(blocked(parties, carol, dave));
        Parties rough = parties(true);
        join(rough, alice, bob);
        assertFalse(blocked(rough, alice, bob));
    }
}

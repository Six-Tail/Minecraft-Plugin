package kr.kkori.rpg.training;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DamageTallyTest {

    private final DamageTally tally = new DamageTally();

    @Test
    void dividesByTheTimeBetweenFirstAndLastHit() {
        tally.add(10, 100);
        tally.add(30, 120);
        tally.add(20, 140);
        assertEquals(60, tally.total());
        assertEquals(30, tally.highest());
        assertEquals(3, tally.hits());
        assertEquals(2, tally.seconds());
        assertEquals(30, tally.perSecond());
        assertEquals(60, tally.idleTicks(200));
    }

    @Test
    void aSingleBurstCountsAsOneSecond() {
        tally.add(50, 7);
        tally.add(50, 7);
        assertEquals(100, tally.perSecond());
    }

    @Test
    void mergesSeveralBotsHitTogether() {
        DamageTally other = new DamageTally();
        tally.add(10, 100);
        other.add(40, 90);
        other.add(10, 130);
        DamageTally sum = new DamageTally();
        sum.add(tally);
        sum.add(new DamageTally());
        sum.add(other);
        assertEquals(60, sum.total());
        assertEquals(40, sum.highest());
        assertEquals(3, sum.hits());
        assertEquals(30, sum.perSecond());
        assertEquals(70, sum.idleTicks(200));
    }

    @Test
    void startsOverAfterClearing() {
        tally.add(50, 0);
        tally.clear();
        assertTrue(tally.isEmpty());
        tally.add(5, 1000);
        assertEquals(5, tally.total());
        assertEquals(5, tally.highest());
        assertEquals(5, tally.perSecond());
    }
}

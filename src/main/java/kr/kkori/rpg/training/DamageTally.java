package kr.kkori.rpg.training;

/** 이어서 때린 피해의 기록. 한동안 맞지 않으면 {@link #clear()}로 끝낸다. */
final class DamageTally {

    private static final double TICKS_PER_SECOND = 20;

    private double total;
    private double highest;
    private int hits;
    private int firstTick;
    private int lastTick;

    void add(double damage, int tick) {
        if (hits == 0) {
            firstTick = tick;
        }
        lastTick = tick;
        hits++;
        total += damage;
        highest = Math.max(highest, damage);
    }

    /** 다른 봇이 받은 피해를 합친다. */
    void add(DamageTally other) {
        if (other.isEmpty()) {
            return;
        }
        firstTick = isEmpty() ? other.firstTick : Math.min(firstTick, other.firstTick);
        lastTick = isEmpty() ? other.lastTick : Math.max(lastTick, other.lastTick);
        hits += other.hits;
        total += other.total;
        highest = Math.max(highest, other.highest);
    }

    boolean isEmpty() {
        return hits == 0;
    }

    int idleTicks(int tick) {
        return tick - lastTick;
    }

    double total() {
        return total;
    }

    double highest() {
        return highest;
    }

    int hits() {
        return hits;
    }

    /** 첫 타격부터 마지막 타격까지의 시간. 한 번에 몰아친 피해가 부풀지 않게 1초보다 짧으면 1초로 본다. */
    double seconds() {
        return Math.max(1, (lastTick - firstTick) / TICKS_PER_SECOND);
    }

    double perSecond() {
        return total / seconds();
    }

    void clear() {
        total = 0;
        highest = 0;
        hits = 0;
    }
}

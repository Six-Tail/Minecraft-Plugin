package kr.kkori.rpg.profile;

import java.util.function.IntToLongFunction;

/** 레벨과 현재 레벨에서 모은 경험치 */
public record Progress(int level, long exp) {

    public static final Progress START = new Progress(1, 0);

    /** 경험치를 더한다. 여러 레벨이 한 번에 오를 수 있고, 최대 레벨에서는 더 쌓이지 않는다. */
    public Progress plus(long amount, int maxLevel, IntToLongFunction expToNext) {
        if (amount <= 0 || level >= maxLevel) {
            return this;
        }
        int newLevel = level;
        long newExp = exp + amount;
        while (newLevel < maxLevel && newExp >= expToNext.applyAsLong(newLevel)) {
            newExp -= expToNext.applyAsLong(newLevel);
            newLevel++;
        }
        return new Progress(newLevel, newLevel >= maxLevel ? 0 : newExp);
    }
}

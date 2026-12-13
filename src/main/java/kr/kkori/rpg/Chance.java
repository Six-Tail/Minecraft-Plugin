package kr.kkori.rpg;

import java.util.function.DoubleSupplier;

/** 퍼센트 확률 판정. 테스트에서는 난수를 고정할 수 있다. */
public final class Chance {

    private final DoubleSupplier random;

    /** @param random 0 이상 1 미만의 난수 */
    public Chance(DoubleSupplier random) {
        this.random = random;
    }

    public boolean roll(double percent) {
        return percent > 0 && random.getAsDouble() * 100 < percent;
    }

    /** 같은 확률을 여러 번 시도해 성공한 횟수 */
    public int count(int tries, double percent) {
        int successes = 0;
        for (int i = 0; i < tries; i++) {
            if (roll(percent)) {
                successes++;
            }
        }
        return successes;
    }

    /** 0 이상 bound 미만의 정수 */
    public int below(int bound) {
        return (int) (random.getAsDouble() * bound);
    }
}

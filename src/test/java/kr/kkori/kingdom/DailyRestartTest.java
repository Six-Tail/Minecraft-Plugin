package kr.kkori.kingdom;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DailyRestartTest {

    private static final LocalTime FIVE = LocalTime.of(5, 0);

    @Test
    void timeIsRead() {
        assertEquals(FIVE, DailyRestart.parse("05:00"));
        assertEquals(FIVE, DailyRestart.parse("5:00"));
        assertNull(DailyRestart.parse(""));
        assertThrows(IllegalArgumentException.class, () -> DailyRestart.parse("새벽"));
    }

    @Test
    void restartIsTodayOrTomorrow() {
        LocalDateTime day = LocalDateTime.of(2026, 12, 31, 0, 0);
        assertEquals(day.plusHours(5), DailyRestart.next(day, FIVE));
        assertEquals(day.plusDays(1).plusHours(5), DailyRestart.next(day.plusHours(6), FIVE));
    }

    /** 재시작한 직후나 그 시각 바로 앞에 켰을 때 곧바로 다시 꺼지면 안 된다. */
    @Test
    void justStartedServerIsNotStopped() {
        LocalDateTime five = LocalDateTime.of(2026, 12, 20, 5, 0);
        assertEquals(five.plusDays(1), DailyRestart.next(five.plusSeconds(40), FIVE));
        assertEquals(five.plusDays(1), DailyRestart.next(five.minusMinutes(10), FIVE));
    }
}

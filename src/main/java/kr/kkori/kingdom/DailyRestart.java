package kr.kkori.kingdom;

import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.logging.Level;

/**
 * 정해진 시각에 서버를 끈다. 끄기 전에 표시 파일을 남기므로, 서버를 켜는 쪽에서 그것을 보고 백업한 뒤 다시 켤 수 있다.
 * 켜져 있는 월드를 복사하면 깨질 수 있어 백업은 꺼진 사이에 한다.
 */
final class DailyRestart {

    static final String FLAG = "restart.flag";

    /** 미리 알리는 때. 끄기까지 남은 시간(초) */
    private static final List<Integer> WARNINGS = List.of(600, 300, 60, 10);
    /** 켜자마자 다시 꺼지지 않게 이만큼은 지나야 한다. */
    private static final Duration SOONEST = Duration.ofMinutes(30);
    private static final int PERIOD = 20;

    private final Plugin plugin;
    private final LocalDateTime at;
    private long lastLeft = Long.MAX_VALUE;

    private DailyRestart(Plugin plugin, LocalDateTime at) {
        this.plugin = plugin;
        this.at = at;
    }

    /**
     * @param time 예: 05:00. 비어 있으면 하지 않는다.
     * @throws IllegalArgumentException 시각을 읽을 수 없을 때
     */
    static LocalTime parse(String time) {
        if (time == null || time.isBlank()) {
            return null;
        }
        try {
            return LocalTime.parse(time.strip(), DateTimeFormatter.ofPattern("H:mm"));
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("restart-time은 05:00처럼 쓰거나 비워 두세요: " + time);
        }
    }

    /** now 뒤에 처음 오는 그 시각 */
    static LocalDateTime next(LocalDateTime now, LocalTime time) {
        LocalDateTime next = now.toLocalDate().atTime(time);
        while (next.isBefore(now.plus(SOONEST))) {
            next = next.plusDays(1);
        }
        return next;
    }

    static void start(Plugin plugin, LocalTime time) {
        DailyRestart restart = new DailyRestart(plugin, next(LocalDateTime.now(), time));
        plugin.getServer().getScheduler().runTaskTimer(plugin, restart::tick, PERIOD, PERIOD);
    }

    private void tick() {
        long left = Duration.between(LocalDateTime.now(), at).toSeconds();
        for (int warning : WARNINGS) {
            if (left <= warning && lastLeft > warning && left > 0) {
                Text.broadcast(Text.INFO + "<#FFD76A>%s<white> 뒤에 서버를 잠시 껐다 켭니다.", warning >= 60 ? warning / 60 + "분" : warning + "초");
                break;
            }
        }
        lastLeft = left;
        if (left <= 0) {
            restart();
        }
    }

    private void restart() {
        Path flag = plugin.getServer().getWorldContainer().toPath().resolve(FLAG);
        try {
            Files.writeString(flag, "");
        } catch (IOException e) {
            // 표시를 남기지 못하면 꺼진 채로 있게 되므로 오늘은 끄지 않는다
            plugin.getLogger().log(Level.SEVERE, "재시작 표시를 남기지 못해 서버를 끄지 않습니다.", e);
            plugin.getServer().getScheduler().cancelTasks(plugin);
            return;
        }
        for (Player player : List.copyOf(plugin.getServer().getOnlinePlayers())) {
            player.kick(Text.of("<#FFD76A>서버를 다시 켜고 있습니다.\n<white>1~2분 뒤에 들어와 주세요."));
        }
        plugin.getServer().shutdown();
    }
}

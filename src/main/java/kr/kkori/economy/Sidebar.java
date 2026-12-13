package kr.kkori.economy;

import io.papermc.paper.scoreboard.numbers.NumberFormat;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Score;
import org.bukkit.scoreboard.Scoreboard;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 화면 오른쪽 잔고 표시. 잔고가 바뀔 때만 해당 줄을 갱신하므로 깜빡이지 않는다. */
public final class Sidebar {

    private final boolean enabled;
    private final boolean compact;
    private final Component title;
    private final Map<UUID, Score> balanceLines = new HashMap<>();

    public Sidebar(ConfigurationSection config) {
        this.enabled = config.getBoolean("scoreboard.enabled");
        this.compact = "compact".equalsIgnoreCase(config.getString("scoreboard.format"));
        this.title = LegacyComponentSerializer.legacyAmpersand()
                .deserialize(config.getString("scoreboard.title", "&6&l경제"));
    }

    public void show(Player player, String balance) {
        if (!enabled) {
            return;
        }
        Scoreboard scoreboard = Bukkit.getScoreboardManager().getNewScoreboard();
        Objective objective = scoreboard.registerNewObjective("economy", Criteria.DUMMY, title);
        objective.setDisplaySlot(DisplaySlot.SIDEBAR);
        objective.numberFormat(NumberFormat.blank());

        line(objective, 5, Msg.of("<gold>━━━━━━━━━━━━━━━"));
        line(objective, 4, Msg.of("<yellow>💰 내 잔고"));
        balanceLines.put(player.getUniqueId(), line(objective, 3, balanceText(balance)));
        if (!compact) {
            line(objective, 2, Component.empty());
            line(objective, 1, Msg.of("<gray>플레이어: <white>%s", player.getName()));
        }
        player.setScoreboard(scoreboard);
    }

    public void update(UUID playerId, String balance) {
        Score line = balanceLines.get(playerId);
        if (line != null) {
            line.customName(balanceText(balance));
        }
    }

    public void remove(Player player) {
        if (balanceLines.remove(player.getUniqueId()) != null) {
            player.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
        }
    }

    private static Component balanceText(String balance) {
        return Msg.of("  <green><bold>%s", balance);
    }

    private static Score line(Objective objective, int position, Component text) {
        Score score = objective.getScore("line" + position);
        score.setScore(position);
        score.customName(text);
        return score;
    }
}

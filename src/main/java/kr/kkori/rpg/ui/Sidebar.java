package kr.kkori.rpg.ui;

import io.papermc.paper.scoreboard.numbers.NumberFormat;
import kr.kkori.economy.api.EconomyApi;
import kr.kkori.rpg.RpgSettings;
import kr.kkori.rpg.Text;
import kr.kkori.rpg.profile.Profile;
import kr.kkori.rpg.profile.ProfileService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Score;
import org.bukkit.scoreboard.Scoreboard;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 리소스팩을 쓰지 않을 때의 통합 사이드바. 내용이 바뀔 때만 갱신한다. */
public final class Sidebar implements StatusView {

    private static final int BAR_CELLS = 10;

    private final boolean enabled;
    private final Component title;
    private final ProfileService profiles;
    private final RpgSettings settings;
    private final EconomyApi economy;
    private final Map<UUID, Objective> objectives = new HashMap<>();

    public Sidebar(ConfigurationSection config, ProfileService profiles, RpgSettings settings, EconomyApi economy) {
        this.enabled = config.getBoolean("sidebar.enabled");
        this.title = MiniMessage.miniMessage().deserialize(config.getString("sidebar.title", "RPG"));
        this.profiles = profiles;
        this.settings = settings;
        this.economy = economy;
    }

    @Override
    public void show(Player player) {
        if (!enabled) {
            return;
        }
        Scoreboard scoreboard = Bukkit.getScoreboardManager().getNewScoreboard();
        Objective objective = scoreboard.registerNewObjective("rpg", Criteria.DUMMY, title);
        objective.setDisplaySlot(DisplaySlot.SIDEBAR);
        objective.numberFormat(NumberFormat.blank());
        objectives.put(player.getUniqueId(), objective);
        refresh(player);
        player.setScoreboard(scoreboard);
    }

    @Override
    public void refresh(Player player) {
        Objective objective = objectives.get(player.getUniqueId());
        if (objective == null) {
            return;
        }
        List<Component> lines = lines(player);
        for (int i = 0; i < lines.size(); i++) {
            Score score = objective.getScore("line" + i);
            if (!lines.get(i).equals(score.customName())) {
                score.setScore(lines.size() - i);
                score.customName(lines.get(i));
            }
        }
    }

    @Override
    public void remove(Player player) {
        if (objectives.remove(player.getUniqueId()) != null) {
            player.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
        }
    }

    private List<Component> lines(Player player) {
        Profile profile = profiles.get(player.getUniqueId());
        boolean max = profiles.isMaxLevel(profile);
        double ratio = max ? 1 : (double) profile.overall().exp() / settings.expToNext(profile.overall().level());
        int points = profiles.availableStatPoints(profile);
        return List.of(
                Component.empty(),
                Text.of(" <white>%s", player.getName()),
                Text.of(" <#8A8A99>레벨  <#FFD76A>%s", profile.overall().level()),
                Text.of(" " + Text.bar(ratio, BAR_CELLS) + " <#B8B8C8>%s", max ? "MAX" : (int) (ratio * 100) + "%"),
                Component.empty(),
                Text.of(" <#8A8A99>소지금"),
                Text.of(" <#FFD76A>%s", economy.format(economy.getBalance(player.getUniqueId()))),
                Component.empty(),
                points > 0 ? Text.of(" <#6BE585>▲ 스탯 포인트 %s", points) : Text.of(" <#6E6E80>/스탯"));
    }
}

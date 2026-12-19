package kr.kkori.kingdom.capital;

import kr.kkori.kingdom.need.Needs;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.List;

/** config.yml의 goals를 읽는다. 잘못된 값이 있으면 어디가 틀렸는지 알리고 멈춘다. */
public final class Goals {

    /** 메뉴 한 줄에 보여 줄 수 있는 건물의 수 */
    private static final int MAX_GOALS = 7;

    private Goals() {
    }

    /** @throws IllegalArgumentException 설정이 잘못되었을 때 */
    public static List<Goal> read(ConfigurationSection config, double scale) {
        ConfigurationSection goals = Needs.section(config, "goals");
        List<Goal> result = new ArrayList<>();
        for (String key : goals.getKeys(false)) {
            result.add(goal(key, Needs.section(goals, key), scale));
        }
        if (result.isEmpty() || result.size() > MAX_GOALS) {
            throw new IllegalArgumentException("goals에는 건물이 1~" + MAX_GOALS + "개 있어야 합니다.");
        }
        return List.copyOf(result);
    }

    private static Goal goal(String key, ConfigurationSection config, double scale) {
        return new Goal(key, config.getString("name", key), config.getString("description", ""), config.getString("reward", ""),
                Needs.material(config, config.getString("icon", "")), Needs.read(config, scale), List.copyOf(config.getStringList("on-complete")));
    }
}

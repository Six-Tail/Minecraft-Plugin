package kr.kkori.kingdom.village;

import kr.kkori.kingdom.need.Need;
import kr.kkori.kingdom.need.Needs;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.List;

/**
 * config.yml의 villages
 *
 * @param maxCounted 필요한 재료를 정할 때 세는 주민의 최대 수
 */
public record Stages(List<Stage> list, int maxCounted) {

    /** 메뉴 한 줄에 보여 줄 수 있는 단계의 수 */
    private static final int MAX = 7;

    /** @throws IllegalArgumentException 설정이 잘못되었을 때 */
    public static Stages read(ConfigurationSection config, double scale) {
        ConfigurationSection villages = Needs.section(config, "villages");
        ConfigurationSection section = Needs.section(villages, "stages");
        List<Stage> list = new ArrayList<>();
        for (String key : section.getKeys(false)) {
            ConfigurationSection stage = Needs.section(section, key);
            List<Need> needs = list.isEmpty() ? List.of() : Needs.read(stage, scale);
            int claims = stage.getInt("claims");
            if (claims <= (list.isEmpty() ? 0 : list.getLast().claims())) {
                throw new IllegalArgumentException(stage.getCurrentPath() + ".claims는 앞 단계보다 커야 합니다.");
            }
            list.add(new Stage(key, stage.getString("name", key), Needs.material(stage, stage.getString("icon", "")), claims, needs));
        }
        if (list.isEmpty() || list.size() > MAX) {
            throw new IllegalArgumentException(section.getCurrentPath() + "에는 단계가 1~" + MAX + "개 있어야 합니다.");
        }
        return new Stages(List.copyOf(list), Math.max(1, villages.getInt("max-counted-residents")));
    }

    Stage find(String key) {
        return list.stream().filter(stage -> stage.key().equals(key)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("config.yml에 없는 마을 단계입니다: " + key));
    }
}

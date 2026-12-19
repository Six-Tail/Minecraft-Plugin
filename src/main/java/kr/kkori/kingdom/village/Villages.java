package kr.kkori.kingdom.village;

import kr.kkori.kingdom.need.Need;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 마을마다의 성장 단계와 모은 재료. 필요한 양은 주민 수에 비례하므로 작은 마을도 같은 속도로 자란다. */
public final class Villages {

    private static final class Growth {

        private Stage stage;
        /** 다음 단계를 위해 모은 재료 */
        private final Map<String, Integer> donated = new HashMap<>();

        private Growth(Stage stage) {
            this.stage = stage;
        }
    }

    private final Stages stages;
    private final Map<UUID, Growth> villages = new HashMap<>();

    public Villages(Stages stages) {
        this.stages = stages;
    }

    public List<Stage> stages() {
        return stages.list();
    }

    public Stage stage(UUID village) {
        Growth growth = villages.get(village);
        return growth == null ? stages().getFirst() : growth.stage;
    }

    /** @return 다음 단계. 다 자랐으면 null */
    public Stage next(UUID village) {
        int next = stages().indexOf(stage(village)) + 1;
        return next < stages().size() ? stages().get(next) : null;
    }

    public int needed(Need need, int residents) {
        return (int) Math.min(Integer.MAX_VALUE, (long) need.amount() * Math.clamp(residents, 1, stages.maxCounted()));
    }

    public int donated(UUID village, Need need, int residents) {
        Growth growth = villages.get(village);
        return growth == null ? 0 : Math.min(needed(need, residents), growth.donated.getOrDefault(need.key(), 0));
    }

    /** 재료마다 채운 비율의 평균(0~1). 다 자랐으면 1 */
    public double progress(UUID village, int residents) {
        Stage next = next(village);
        return next == null ? 1 : next.needs().stream()
                .mapToDouble(need -> (double) donated(village, need, residents) / needed(need, residents)).average().orElse(1);
    }

    /** @return 받은 개수. 필요한 만큼만 받는다. */
    int donate(UUID village, Need need, int amount, int residents) {
        Stage next = next(village);
        if (amount <= 0 || next == null || !next.needs().contains(need)) {
            return 0;
        }
        int accepted = Math.min(amount, needed(need, residents) - donated(village, need, residents));
        if (accepted > 0) {
            villages.computeIfAbsent(village, id -> new Growth(stages().getFirst())).donated.merge(need.key(), accepted, Integer::sum);
        }
        return accepted;
    }

    /** 재료가 다 모였으면 다음 단계로 자란다. @return 자란 단계. 아직이면 null */
    Stage grow(UUID village, int residents) {
        Stage next = next(village);
        if (next == null || next.needs().stream().anyMatch(need -> donated(village, need, residents) < needed(need, residents))) {
            return null;
        }
        Growth growth = villages.computeIfAbsent(village, id -> new Growth(stages().getFirst()));
        growth.stage = next;
        growth.donated.clear();
        return next;
    }

    void forget(UUID village) {
        villages.remove(village);
    }

    // 저장

    /** 파일에 쓸 내용 */
    public String saveText() {
        YamlConfiguration data = new YamlConfiguration();
        villages.forEach((id, growth) -> {
            data.set(id + ".stage", growth.stage.key());
            growth.donated.forEach((need, amount) -> data.set(id + ".donated." + need, amount));
        });
        return data.saveToString();
    }

    /** @throws IllegalArgumentException 저장된 내용을 이해할 수 없을 때 */
    public void load(ConfigurationSection data) {
        for (String id : data.getKeys(false)) {
            Growth growth = new Growth(stages.find(data.getString(id + ".stage")));
            ConfigurationSection donated = data.getConfigurationSection(id + ".donated");
            if (donated != null) {
                donated.getKeys(false).forEach(need -> growth.donated.put(need, donated.getInt(need)));
            }
            villages.put(UUID.fromString(id), growth);
        }
    }
}

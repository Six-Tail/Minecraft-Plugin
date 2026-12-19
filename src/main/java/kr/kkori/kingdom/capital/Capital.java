package kr.kkori.kingdom.capital;

import kr.kkori.kingdom.need.Need;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 수도의 진행 상황. 건물은 한 번에 하나만 열리고, 재료가 다 모이면 짓기 시작한다.
 * 기부한 재료는 사라지지 않고 창고에 쌓여, 지을 때 꺼내 쓴다. 남은 재료는 다음 건물로 넘어간다.
 */
public final class Capital {

    public enum Phase {
        /** 재료를 모으는 중 */
        GATHERING,
        /** 모은 재료로 짓는 중 */
        BUILDING,
        /** 모든 건물을 완공함 */
        FINISHED
    }

    private final List<Goal> goals;
    private final Set<String> completed = new LinkedHashSet<>();
    private final Map<String, Map<String, Integer>> donated = new HashMap<>();
    private final Map<String, Map<UUID, String>> donors = new HashMap<>();
    private final Map<Material, Integer> stock = new EnumMap<>(Material.class);

    public Capital(List<Goal> goals) {
        this.goals = List.copyOf(goals);
    }

    public List<Goal> goals() {
        return goals;
    }

    /** 지금 짓는 건물. 모두 완공했으면 null */
    public Goal current() {
        return goals.stream().filter(goal -> !isCompleted(goal)).findFirst().orElse(null);
    }

    public boolean isCompleted(Goal goal) {
        return completed.contains(goal.key());
    }

    public Phase phase() {
        Goal goal = current();
        if (goal == null) {
            return Phase.FINISHED;
        }
        return goal.needs().stream().allMatch(need -> remaining(goal, need) == 0) ? Phase.BUILDING : Phase.GATHERING;
    }

    public int donated(Goal goal, Need need) {
        return Math.min(need.amount(), donated.getOrDefault(goal.key(), Map.of()).getOrDefault(need.key(), 0));
    }

    public int remaining(Goal goal, Need need) {
        return need.amount() - donated(goal, need);
    }

    /** 재료마다 채운 비율의 평균(0~1). 개수가 많은 재료만으로 다 찬 것처럼 보이지 않게 한다. */
    public double progress(Goal goal) {
        return goal.needs().stream().mapToDouble(need -> (double) donated(goal, need) / need.amount()).average().orElse(1);
    }

    /**
     * 지금 짓는 건물에 기부한다. 필요한 만큼만 받는다.
     *
     * @return 받은 개수
     */
    public int donate(Need need, Material item, int amount, UUID donor, String name) {
        Goal goal = current();
        if (amount <= 0 || goal == null || !goal.needs().contains(need) || !need.items().contains(item)) {
            return 0;
        }
        int accepted = Math.min(amount, remaining(goal, need));
        if (accepted > 0) {
            donated.computeIfAbsent(goal.key(), key -> new HashMap<>()).merge(need.key(), accepted, Integer::sum);
            donors.computeIfAbsent(goal.key(), key -> new LinkedHashMap<>()).put(donor, name);
            stock.merge(item, accepted, Integer::sum);
        }
        return accepted;
    }

    /** 이 건물에 기부한 사람들의 이름. 많이 낸 순서가 아니라 이름순이다. */
    public List<String> donors(Goal goal) {
        return donors.getOrDefault(goal.key(), Map.of()).values().stream().sorted(String.CASE_INSENSITIVE_ORDER).toList();
    }

    /** 창고에 있는 재료 */
    public Map<Material, Integer> stock() {
        return Collections.unmodifiableMap(stock);
    }

    /** 창고는 짓는 동안에만 열린다. 모두 완공한 뒤에는 남은 재료를 마음껏 쓴다. */
    public boolean isStockOpen() {
        return phase() != Phase.GATHERING;
    }

    /** @return 꺼낸 개수 */
    public int take(Material item, int amount) {
        int taken = isStockOpen() ? Math.clamp(amount, 0, stock.getOrDefault(item, 0)) : 0;
        if (taken > 0) {
            stock.computeIfPresent(item, (key, left) -> left == taken ? null : left - taken);
        }
        return taken;
    }

    /** 쓰고 남은 재료를 돌려놓는다. 기부로 세지 않는다. */
    public boolean putBack(Material item, int amount) {
        if (amount <= 0 || !isStockOpen() || goals.stream().flatMap(goal -> goal.needs().stream())
                .noneMatch(need -> need.items().contains(item))) {
            return false;
        }
        stock.merge(item, amount, Integer::sum);
        return true;
    }

    /** 꺼냈다가 보관함에 들어가지 않은 만큼을 다시 넣는다. */
    void restock(Material item, int amount) {
        stock.merge(item, amount, Integer::sum);
    }

    /** 짓고 있는 건물을 완공한다. @return 완공한 건물. 짓는 중이 아니면 null */
    public Goal complete() {
        if (phase() != Phase.BUILDING) {
            return null;
        }
        Goal goal = current();
        completed.add(goal.key());
        return goal;
    }

    // 저장

    /** 파일에 쓸 내용 */
    public String saveText() {
        YamlConfiguration data = new YamlConfiguration();
        data.set("completed", List.copyOf(completed));
        donated.forEach((goal, needs) -> needs.forEach((need, amount) -> data.set("donated." + goal + "." + need, amount)));
        donors.forEach((goal, names) -> names.forEach((id, name) -> data.set("donors." + goal + "." + id, name)));
        stock.forEach((item, amount) -> data.set("stock." + item.name(), amount));
        return data.saveToString();
    }

    /** @throws IllegalArgumentException 저장된 내용을 이해할 수 없을 때 */
    public void load(ConfigurationSection data) {
        completed.addAll(data.getStringList("completed"));
        for (String goal : keys(data, "donated")) {
            Map<String, Integer> needs = donated.computeIfAbsent(goal, key -> new HashMap<>());
            keys(data, "donated." + goal).forEach(need -> needs.put(need, amount(data, "donated." + goal + "." + need)));
        }
        for (String goal : keys(data, "donors")) {
            Map<UUID, String> names = donors.computeIfAbsent(goal, key -> new LinkedHashMap<>());
            keys(data, "donors." + goal).forEach(id -> names.put(UUID.fromString(id), data.getString("donors." + goal + "." + id)));
        }
        keys(data, "stock").forEach(item -> stock.put(Material.valueOf(item), amount(data, "stock." + item)));
    }

    private static Set<String> keys(ConfigurationSection data, String path) {
        ConfigurationSection section = data.getConfigurationSection(path);
        return section == null ? Set.of() : section.getKeys(false);
    }

    private static int amount(ConfigurationSection data, String path) {
        if (!data.isInt(path) || data.getInt(path) < 0) {
            throw new IllegalArgumentException(path + "의 값이 잘못되었습니다: " + data.get(path));
        }
        return data.getInt(path);
    }
}

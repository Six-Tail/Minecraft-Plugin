package kr.kkori.kingdom.travel;

import kr.kkori.kingdom.capital.Plot;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** 관리자가 정한 수도의 자리와 공사 구역, 자원 월드를 만든 때 */
public final class Places {

    private String capital;
    private UUID capitalTown;
    /** 건물마다의 공사 구역 */
    private final Map<String, Set<Plot>> zones = new HashMap<>();
    private long resourceCreated;

    /** @return 아직 정하지 않았으면 null */
    public Location capital() {
        return Spot.load(capital);
    }

    public void setCapital(Location at) {
        capital = Spot.save(at);
    }

    /** 수도의 땅을 지키는 마을. 없으면 null */
    public UUID capitalTown() {
        return capitalTown;
    }

    public void setCapitalTown(UUID town) {
        capitalTown = town;
    }

    public Map<String, Set<Plot>> zones() {
        return zones;
    }

    /** 자원 월드를 만든 때(밀리초). 만든 적이 없으면 0 */
    long resourceCreated() {
        return resourceCreated;
    }

    void setResourceCreated(long time) {
        resourceCreated = time;
    }

    /** 파일에 쓸 내용 */
    public String saveText() {
        YamlConfiguration data = new YamlConfiguration();
        data.set("capital", capital);
        data.set("capital-town", capitalTown == null ? null : capitalTown.toString());
        zones.forEach((goal, plots) -> data.set("zones." + goal, plots.stream().map(Plot::save).toList()));
        data.set("resource-created", resourceCreated);
        return data.saveToString();
    }

    /** @throws IllegalArgumentException 저장된 내용을 이해할 수 없을 때 */
    public void load(ConfigurationSection data) {
        capital = data.getString("capital");
        String town = data.getString("capital-town");
        capitalTown = town == null ? null : UUID.fromString(town);
        ConfigurationSection saved = data.getConfigurationSection("zones");
        if (saved != null) {
            for (String goal : saved.getKeys(false)) {
                zones.put(goal, saved.getStringList(goal).stream().map(Plot::load).collect(Collectors.toSet()));
            }
        }
        resourceCreated = data.getLong("resource-created");
    }
}

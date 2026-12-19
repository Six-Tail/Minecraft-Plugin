package kr.kkori.kingdom.travel;

import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

/** 관리자가 정한 수도의 위치와 자원 월드를 만든 때 */
public final class Places {

    private String capital;
    private long resourceCreated;

    /** @return 아직 정하지 않았으면 null */
    Location capital() {
        return Spot.load(capital);
    }

    void setCapital(Location at) {
        capital = Spot.save(at);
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
        data.set("resource-created", resourceCreated);
        return data.saveToString();
    }

    public void load(ConfigurationSection data) {
        capital = data.getString("capital");
        resourceCreated = data.getLong("resource-created");
    }
}

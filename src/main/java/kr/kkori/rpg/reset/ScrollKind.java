package kr.kkori.rpg.reset;

import org.bukkit.Material;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/** 투자한 포인트를 돌려받는 두루마리의 종류 */
public enum ScrollKind {
    STATS("스탯", "망각의 두루마리", "#8FE8D8", "reset_scroll", "stat-reset", Material.DIAMOND,
            List.of("투자한 스탯을 모두 초기화하고", "포인트를 돌려받습니다. 특성은 그대로입니다.")),
    TALENTS("특성", "깨달음의 두루마리", "#C9A6FF", "talent_scroll", "talent-reset", Material.EMERALD,
            List.of("분야 하나를 골라 특성을 초기화하고", "포인트를 돌려받습니다. 스탯은 그대로입니다."));

    private final String target;
    private final String label;
    private final String color;
    private final String key;
    private final String path;
    private final Material gem;
    private final List<String> description;

    ScrollKind(String target, String label, String color, String key, String path, Material gem, List<String> description) {
        this.target = target;
        this.label = label;
        this.color = color;
        this.key = key;
        this.path = path;
        this.gem = gem;
        this.description = description;
    }

    /** @param text "스탯" 또는 "특성" */
    public static Optional<ScrollKind> find(String text) {
        return Arrays.stream(values()).filter(kind -> kind.target.equals(text)).findFirst();
    }

    /** 무엇을 초기화하는지. 명령어에 쓰인다. */
    public String target() {
        return target;
    }

    public String label() {
        return label;
    }

    String color() {
        return color;
    }

    /** 아이템 데이터, 조합법, 리소스팩에서 쓰는 이름 */
    String key() {
        return key;
    }

    /** config.yml에서의 위치 */
    String path() {
        return path;
    }

    /** 만들 때 들어가는 보석 */
    Material gem() {
        return gem;
    }

    List<String> description() {
        return description;
    }
}

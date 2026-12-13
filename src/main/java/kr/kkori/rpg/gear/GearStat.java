package kr.kkori.rpg.gear;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** 장비에 붙는 추가 능력치 */
public enum GearStat {
    ATTACK("공격력", "%", GearType.WEAPON),
    CRITICAL("치명타 확률", "%", GearType.WEAPON),
    LIFESTEAL("흡혈", "%", GearType.WEAPON),
    HEALTH("최대 체력", "", GearType.ARMOR),
    TOUGHNESS("받는 피해 감소", "%", GearType.ARMOR),
    SPEED("이동 속도", "%", GearType.ARMOR),
    MONEY("몬스터 처치 돈", "%", GearType.WEAPON, GearType.ARMOR),
    EXP("몬스터 처치 경험치", "%", GearType.WEAPON, GearType.ARMOR);

    private final String label;
    private final String unit;
    private final Set<GearType> types;

    GearStat(String label, String unit, GearType... types) {
        this.label = label;
        this.unit = unit;
        this.types = Set.of(types);
    }

    static List<GearStat> of(GearType type) {
        return Arrays.stream(values()).filter(stat -> stat.types.contains(type)).toList();
    }

    /** 설정 파일과 아이템 데이터에서 쓰는 이름 */
    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String label() {
        return label;
    }

    public String unit() {
        return unit;
    }
}

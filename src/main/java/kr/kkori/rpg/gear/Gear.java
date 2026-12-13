package kr.kkori.rpg.gear;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

/**
 * 아이템에 저장되는 장비 정보
 *
 * @param level   강화 단계
 * @param options 드롭될 때 정해진 추가 능력치
 */
public record Gear(Rarity rarity, int level, Map<GearStat, Double> options) {

    /** 직접 만들었거나 아직 강화하지 않은 장비 */
    public static final Gear PLAIN = new Gear(Rarity.COMMON, 0, Map.of());

    public Gear {
        Map<GearStat, Double> copy = new EnumMap<>(GearStat.class);
        copy.putAll(options);
        options = Collections.unmodifiableMap(copy);
    }

    public Gear withLevel(int level) {
        return new Gear(rarity, level, options);
    }
}

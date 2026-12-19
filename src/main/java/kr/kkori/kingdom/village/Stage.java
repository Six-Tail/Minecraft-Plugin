package kr.kkori.kingdom.village;

import kr.kkori.kingdom.need.Need;
import org.bukkit.Material;

import java.util.List;

/**
 * 마을의 성장 단계
 *
 * @param key    저장할 때 쓰는 이름
 * @param claims 이 단계에서 가질 수 있는 땅(청크)
 * @param needs  이 단계로 자라는 데 필요한 재료. 양은 주민 한 명당이다. 첫 단계는 비어 있다.
 */
public record Stage(String key, String name, Material icon, int claims, List<Need> needs) {
}

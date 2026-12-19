package kr.kkori.kingdom.need;

import org.bukkit.Material;

import java.util.List;

/**
 * 기부로 모으는 재료 한 가지
 *
 * @param key   저장할 때 쓰는 이름
 * @param items 이 재료로 낼 수 있는 아이템. 첫 번째를 메뉴에 보여 준다.
 */
public record Need(String key, String label, int amount, List<Material> items) {
}

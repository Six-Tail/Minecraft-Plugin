package kr.kkori.kingdom.capital;

import kr.kkori.kingdom.need.Need;
import org.bukkit.Material;

import java.util.List;

/**
 * 함께 짓는 수도의 건물 하나
 *
 * @param key      저장할 때 쓰는 이름
 * @param reward   완공하면 열리는 것
 * @param commands 완공했을 때 콘솔에서 실행할 명령어
 */
public record Goal(String key, String name, String description, String reward, Material icon, List<Need> needs,
                   List<String> commands) {
}

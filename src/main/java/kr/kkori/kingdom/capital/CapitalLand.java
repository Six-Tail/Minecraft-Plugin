package kr.kkori.kingdom.capital;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.util.Set;
import java.util.UUID;

/** 수도의 땅을 지키는 플러그인과의 연결 */
public interface CapitalLand {

    /** 수도로 삼을 수 없는 까닭. 메시지를 그대로 보여 준다. */
    final class Refused extends Exception {

        public Refused(String reason) {
            super(reason);
        }
    }

    /**
     * 이 땅을 수도로 만들거나 수도를 이곳으로 옮긴다. 예전 땅은 놓지만 지은 것은 그대로 남는다.
     *
     * @param id     이미 있는 수도. 없으면 null
     * @param center 수도의 중심
     * @return 수도를 가리키는 값. 다음에 id로 넘긴다.
     */
    UUID claim(UUID id, String name, Location center, Set<Plot> plots, Player admin) throws Refused;

    /** 이 땅이 모두 수도에 들어 있는지 */
    boolean owns(UUID id, World world, Set<Plot> plots);

    /** 이 땅에서만 누구나 짓고 부술 수 있게 하고, 나머지는 잠근다. 문과 상자는 어디서나 쓸 수 있다. */
    void open(UUID id, Set<Plot> plots);
}

package kr.kkori.kingdom.village;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.UUID;

/** 땅과 주민을 관리하는 플러그인과의 연결 */
public interface Towns {

    /**
     * 마을의 지금 모습
     *
     * @param name      명령어에 쓰는 이름
     * @param mayorId   촌장. 없으면 null
     * @param residents 주민의 이름. 이름순
     * @param claimed   가진 땅(청크)
     */
    record Town(UUID id, String name, UUID mayorId, String mayor, List<String> residents, int claimed) {

        /** 보여 줄 이름. Towny는 이름의 빈칸을 밑줄로 저장한다. */
        public String title() {
            return title(name);
        }

        public static String title(String name) {
            return name.replace('_', ' ');
        }

        public int size() {
            return residents.size();
        }
    }

    /** @return 플레이어가 사는 마을. 없으면 null */
    Town of(Player player);

    /** @return 그곳을 가진 마을. 아무도 갖지 않았으면 null */
    Town at(Location location);

    /** 모든 마을. 이름순 */
    List<Town> all();

    /** 마을이 가질 수 있는 땅의 수를 정한다. */
    void setClaims(UUID town, int claims);

    /** 이 월드에서는 마을을 만들거나 땅을 넓힐 수 없게 한다. */
    void forbidClaims(World world);

    /** 플레이어를 초대한 마을의 이름 */
    List<String> invitations(Player player);

    /** 접속 중인 주민 */
    List<Player> online(UUID town);
}

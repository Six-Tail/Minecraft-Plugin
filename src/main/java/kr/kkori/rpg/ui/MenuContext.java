package kr.kkori.rpg.ui;

import kr.kkori.rpg.Growth;
import kr.kkori.rpg.RpgSettings;
import kr.kkori.rpg.profile.ProfileService;

/** @param masks 리소스팩의 메뉴 이미지를 쓸 때의 빈칸 덮개. 이미지를 쓰지 않으면 null */
public record MenuContext(ProfileService profiles, RpgSettings settings, Growth growth, MenuMasks masks) {

    boolean images() {
        return masks != null;
    }
}

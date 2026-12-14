package kr.kkori.rpg.skill;

import kr.kkori.rpg.gear.WeaponKind;

/** 무기마다 다른 스킬의 색. 밝은 심에서 짙은 색으로 사그라든다. */
enum Palette {

    CRIMSON(0xFFE0B0, 0xFF4630, 0x7A0A18, 5, 2),
    GOLD(0xFFF4B8, 0xFFA21E, 0x8A4208, 8, 2),
    VIOLET(0xEAC8FF, 0x9A48FF, 0x1E0636, 7, 3),
    AZURE(0xE0FAFF, 0x38B4FF, 0x0A38A8, 6, 2),
    JADE(0xF2FFC8, 0x6CE04E, 0x0E6A34, 5, 2),
    ARCANE(0xDCE8FF, 0x5C88FF, 0x2C18C0, 6, 2),
    FLAME(0xFFE88A, 0xFF7A1E, 0xA81A08, 8, 3),
    FROST(0xFFFFFF, 0xA8E4FF, 0x3A86E0, 6, 2),
    TIGER(0xFFFFFF, 0xC4DCF4, 0x5A78A8, 8, 3),
    PHOENIX(0xFFE27A, 0xFF5A1A, 0x9A0E0A, 7, 3),
    DRAGON(0xB4FFF6, 0x22A8F0, 0x0A1E8E, 8, 3),
    TORTOISE(0xD6FFF4, 0x2E9CC8, 0x0A3468, 6, 1);

    private final int core;
    private final int main;
    private final int deep;
    private final int corners;
    private final int skip;

    /**
     * @param corners 마법진에 그리는 별의 꼭짓점
     * @param skip    꼭짓점을 몇 개씩 건너뛰며 잇는지
     */
    Palette(int core, int main, int deep, int corners, int skip) {
        this.core = core;
        this.main = main;
        this.deep = deep;
        this.corners = corners;
        this.skip = skip;
    }

    static Palette of(WeaponKind weapon) {
        return switch (weapon) {
            case SWORD -> CRIMSON;
            case GREATSWORD -> GOLD;
            case DAGGER -> VIOLET;
            case SPEAR -> AZURE;
            case BOW -> JADE;
            case STAFF -> ARCANE;
            case WHITE_TIGER -> TIGER;
            case VERMILION_BIRD -> PHOENIX;
            case AZURE_DRAGON -> DRAGON;
            case BLACK_TORTOISE -> TORTOISE;
        };
    }

    int core() {
        return core;
    }

    int main() {
        return main;
    }

    int deep() {
        return deep;
    }

    int corners() {
        return corners;
    }

    int skip() {
        return skip;
    }
}

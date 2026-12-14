package kr.kkori.rpg.skill;

import kr.kkori.rpg.gear.WeaponKind;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import static kr.kkori.rpg.gear.WeaponKind.BOW;
import static kr.kkori.rpg.gear.WeaponKind.DAGGER;
import static kr.kkori.rpg.gear.WeaponKind.GREATSWORD;
import static kr.kkori.rpg.gear.WeaponKind.SPEAR;
import static kr.kkori.rpg.gear.WeaponKind.STAFF;
import static kr.kkori.rpg.gear.WeaponKind.SWORD;
import static kr.kkori.rpg.skill.Input.LEFT;
import static kr.kkori.rpg.skill.Input.PASSIVE;
import static kr.kkori.rpg.skill.Input.RIGHT;
import static kr.kkori.rpg.skill.Input.ULTIMATE_LEFT;
import static kr.kkori.rpg.skill.Input.ULTIMATE_RIGHT;

/** 무기마다 다섯 개씩 있는 스킬. 이름이 아이콘 파일과 설정 파일에, 순서가 HUD 글꼴에 쓰인다. */
public enum Skill {
    BLADE_WAVE(SWORD, LEFT, "검기", "공격할 때 앞으로 날아가는 검기를 쏜다"),
    WHIRLWIND(SWORD, RIGHT, "회전 베기", "주변의 적을 모두 벤다"),
    BATTLE_STANCE(SWORD, PASSIVE, "전투 태세", "방어를 버리고 공격에 집중한다"),
    DASH_SLASH(SWORD, ULTIMATE_LEFT, "돌진 베기", "길게 돌진하며 지나가는 적을 모두 벤다"),
    BLADE_STORM(SWORD, ULTIMATE_RIGHT, "검의 폭풍", "3초 동안 주변을 휘몰아치며 벤다"),

    HEAVY_BLOW(GREATSWORD, LEFT, "강타", "공격한 적에게 추가 피해를 주고 휘청이게 한다"),
    SMASH(GREATSWORD, RIGHT, "내려찍기", "앞쪽 땅을 내리쳐 적을 띄운다"),
    IRON_STANCE(GREATSWORD, PASSIVE, "철벽 태세", "느려지는 대신 단단해진다"),
    EARTH_SPLITTER(GREATSWORD, ULTIMATE_LEFT, "대지 가르기", "땅을 갈라 일직선의 적을 모두 띄운다"),
    ENDURE(GREATSWORD, ULTIMATE_RIGHT, "버티기", "8초 동안 받는 피해가 60% 줄고 주변 적의 공격을 끌어온다"),

    TWIN_STAB(DAGGER, LEFT, "연속 찌르기", "공격한 적을 두 번 더 찌른다"),
    SHADOW_STEP(DAGGER, RIGHT, "그림자 이동", "바라보는 적의 뒤로 이동해 찌른다"),
    VENOM(DAGGER, PASSIVE, "독날", "공격한 적을 중독시킨다"),
    SHADOW_DANCE(DAGGER, ULTIMATE_LEFT, "그림자 난무", "주변의 적 사이를 오가며 여덟 번 벤다"),
    SMOKE_VEIL(DAGGER, ULTIMATE_RIGHT, "연막", "6초 동안 모습을 감추고 치명타 확률이 50% 오른다"),

    FLURRY(SPEAR, LEFT, "삼연격", "공격에 이어 앞으로 두 번 더 찌른다"),
    PIERCE(SPEAR, RIGHT, "꿰뚫기", "일직선에 있는 적을 모두 꿰뚫는다"),
    LONG_REACH(SPEAR, PASSIVE, "장창 자세", "창을 길게 잡아 멀리 찌른다"),
    DRAGON_CHARGE(SPEAR, ULTIMATE_LEFT, "용의 돌진", "용의 기운을 두르고 돌진해 모두 꿰뚫는다"),
    SPEAR_RAIN(SPEAR, ULTIMATE_RIGHT, "창의 비", "바라보는 곳에 창이 쏟아진다"),

    LEAP_BACK(BOW, LEFT, "물러서기", "뒤로 뛰어 물러나며 화살을 쏜다"),
    VOLLEY(BOW, RIGHT, "다발 사격", "시위를 끝까지 당겨 쏘면 화살 네 발이 함께 나간다"),
    HAWK_EYE(BOW, PASSIVE, "매의 눈", "느려지는 대신 정확히 노린다"),
    BLAST_ARROW(BOW, ULTIMATE_LEFT, "폭발 화살", "닿는 곳에서 크게 폭발하는 화살을 쏜다"),
    ARROW_RAIN(BOW, ULTIMATE_RIGHT, "화살비", "바라보는 곳에 화살이 쏟아진다"),

    MAGIC_BOLT(STAFF, LEFT, "마법탄", "곧게 날아가는 마법탄을 쏜다"),
    FIREBALL(STAFF, RIGHT, "화염구", "터지면서 적을 불태우는 불덩이를 쏜다"),
    ARCANE_FOCUS(STAFF, PASSIVE, "마력 집중", "몸을 지키던 마력까지 공격에 쓴다"),
    METEOR(STAFF, ULTIMATE_LEFT, "유성 낙하", "바라보는 곳에 거대한 유성을 떨어뜨린다"),
    FROST(STAFF, ULTIMATE_RIGHT, "빙결", "주변의 적을 모두 얼려 꼼짝 못 하게 한다");

    private final WeaponKind weapon;
    private final Input input;
    private final String label;
    private final String description;

    Skill(WeaponKind weapon, Input input, String label, String description) {
        this.weapon = weapon;
        this.input = input;
        this.label = label;
        this.description = description;
    }

    /** {@link Input}의 순서대로 다섯 개 */
    public static List<Skill> of(WeaponKind weapon) {
        return Arrays.stream(values()).filter(skill -> skill.weapon == weapon).toList();
    }

    static Skill of(WeaponKind weapon, Input input) {
        return of(weapon).get(input.ordinal());
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public WeaponKind weapon() {
        return weapon;
    }

    public Input input() {
        return input;
    }

    public String label() {
        return label;
    }

    public String description() {
        return description;
    }
}

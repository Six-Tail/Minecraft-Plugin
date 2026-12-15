package kr.kkori.rpg.skill;

import kr.kkori.rpg.gear.WeaponKind;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import static kr.kkori.rpg.gear.WeaponKind.AZURE_DRAGON;
import static kr.kkori.rpg.gear.WeaponKind.BLACK_TORTOISE;
import static kr.kkori.rpg.gear.WeaponKind.BOW;
import static kr.kkori.rpg.gear.WeaponKind.DAGGER;
import static kr.kkori.rpg.gear.WeaponKind.GREATSWORD;
import static kr.kkori.rpg.gear.WeaponKind.SPEAR;
import static kr.kkori.rpg.gear.WeaponKind.STAFF;
import static kr.kkori.rpg.gear.WeaponKind.SWORD;
import static kr.kkori.rpg.gear.WeaponKind.VERMILION_BIRD;
import static kr.kkori.rpg.gear.WeaponKind.WHITE_TIGER;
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
    DASH_SLASH(SWORD, ULTIMATE_LEFT, "돌진 베기", "길게 돌진하며 적을 모두 베고, 벤 자리가 뒤늦게 터진다"),
    BLADE_STORM(SWORD, ULTIMATE_RIGHT, "검의 폭풍", "3초 동안 검을 휘몰아치다가 크게 터뜨린다"),

    HEAVY_BLOW(GREATSWORD, LEFT, "강타", "공격한 적에게 추가 피해를 주고 휘청이게 한다"),
    SMASH(GREATSWORD, RIGHT, "내려찍기", "앞쪽 땅을 내리쳐 적을 띄운다"),
    IRON_STANCE(GREATSWORD, PASSIVE, "철벽 태세", "느려지는 대신 단단해진다"),
    EARTH_SPLITTER(GREATSWORD, ULTIMATE_LEFT, "대지 가르기", "땅을 갈라 일직선의 적을 띄우고 끝에서 폭발한다"),
    ENDURE(GREATSWORD, ULTIMATE_RIGHT, "버티기", "8초 동안 받는 피해가 60% 줄고 주변 적의 공격을 끌어온다"),

    TWIN_STAB(DAGGER, LEFT, "연속 찌르기", "공격한 적을 두 번 더 찌른다"),
    SHADOW_STEP(DAGGER, RIGHT, "그림자 이동", "바라보는 적의 뒤로 이동해 찌른다"),
    VENOM(DAGGER, PASSIVE, "독날", "공격한 적을 중독시킨다"),
    SHADOW_DANCE(DAGGER, ULTIMATE_LEFT, "그림자 난무", "적 사이를 오가며 여덟 번 베고 한꺼번에 터뜨린다"),
    SMOKE_VEIL(DAGGER, ULTIMATE_RIGHT, "연막", "6초 동안 모습을 감추고 치명타 확률이 50% 오른다"),

    FLURRY(SPEAR, LEFT, "삼연격", "공격에 이어 앞으로 두 번 더 찌른다"),
    PIERCE(SPEAR, RIGHT, "꿰뚫기", "일직선에 있는 적을 모두 꿰뚫는다"),
    LONG_REACH(SPEAR, PASSIVE, "장창 자세", "창을 길게 잡아 멀리 찌른다"),
    DRAGON_CHARGE(SPEAR, ULTIMATE_LEFT, "용의 돌진", "용의 기운을 두르고 돌진해 모두 꿰뚫는다"),
    SPEAR_RAIN(SPEAR, ULTIMATE_RIGHT, "창의 비", "창이 쏟아진 뒤 거대한 창이 내리꽂힌다"),

    LEAP_BACK(BOW, LEFT, "물러서기", "뒤로 뛰어 물러나며 화살을 쏜다"),
    VOLLEY(BOW, RIGHT, "다발 사격", "시위를 끝까지 당겨 쏘면 화살 네 발이 함께 나간다"),
    HAWK_EYE(BOW, PASSIVE, "매의 눈", "느려지는 대신 정확히 노린다"),
    BLAST_ARROW(BOW, ULTIMATE_LEFT, "폭발 화살", "닿는 곳에서 크게 폭발하는 화살을 쏜다"),
    ARROW_RAIN(BOW, ULTIMATE_RIGHT, "화살비", "화살이 쏟아진 뒤 거대한 화살이 내리꽂힌다"),

    MAGIC_BOLT(STAFF, LEFT, "마법탄", "곧게 날아가는 마법탄을 쏜다"),
    FIREBALL(STAFF, RIGHT, "화염구", "터지면서 적을 불태우는 불덩이를 쏜다"),
    ARCANE_FOCUS(STAFF, PASSIVE, "마력 집중", "몸을 지키던 마력까지 공격에 쓴다"),
    METEOR(STAFF, ULTIMATE_LEFT, "유성 낙하", "바라보는 곳에 거대한 유성을 떨어뜨린다"),
    FROST(STAFF, ULTIMATE_RIGHT, "빙결", "주변의 적을 모두 얼린 뒤 얼음을 터뜨린다"),

    TIGER_CLAW(WHITE_TIGER, LEFT, "할퀴기", "앞을 세 번 할퀸다"),
    TIGER_ROAR(WHITE_TIGER, RIGHT, "포효", "주변을 밀쳐 내고 힘을 약하게 만든다"),
    PREDATOR(WHITE_TIGER, PASSIVE, "맹수의 본능", "다친 사냥감에게 더 강해진다"),
    TIGER_DESCENT(WHITE_TIGER, ULTIMATE_LEFT, "백호 강림", "하늘에서 내리꽂힌 뒤 발톱과 송곳니로 휩쓴다"),
    HUNTING_HOUR(WHITE_TIGER, ULTIMATE_RIGHT, "사냥의 시간", "10초 동안 몹시 빨라지고 준 피해의 15%를 회복한다"),

    FLAME_FEATHER(VERMILION_BIRD, LEFT, "불깃", "불타는 깃털 세 개를 던진다"),
    FIRE_GLIDE(VERMILION_BIRD, RIGHT, "불새 활강", "불길을 남기며 돌진한다"),
    BURNING_PLUME(VERMILION_BIRD, PASSIVE, "불꽃 깃", "불에 다치지 않고, 공격한 적을 불태운다"),
    PHOENIX(VERMILION_BIRD, ULTIMATE_LEFT, "주작 비상", "주작이 적진을 가르고 하늘에서 불의 깃을 쏟는다"),
    REBIRTH(VERMILION_BIRD, ULTIMATE_RIGHT, "환생", "12초 안에 쓰러지면 절반의 체력으로 되살아나며 폭발한다"),

    CHAIN_LIGHTNING(AZURE_DRAGON, LEFT, "뇌전", "적 사이로 번지는 번개를 친다"),
    WATERSPOUT(AZURE_DRAGON, RIGHT, "용오름", "주변의 적을 끌어모아 하늘로 띄운다"),
    DRAGON_SCALE(AZURE_DRAGON, PASSIVE, "용린", "몸이 가벼워지고 공격한 적을 감전시킨다"),
    ASCENSION(AZURE_DRAGON, ULTIMATE_LEFT, "청룡 승천", "솟아오른 청룡이 숨결을 뿜고 하늘에서 내리꽂힌다"),
    JUDGMENT(AZURE_DRAGON, ULTIMATE_RIGHT, "천둥의 심판", "벼락을 쏟아붓고 거대한 뇌검을 떨어뜨린다"),

    FROST_THRUST(BLACK_TORTOISE, LEFT, "서리 찌르기", "차가운 기운으로 멀리 찔러 느리게 만든다"),
    TURTLE_SHELL(BLACK_TORTOISE, RIGHT, "등껍질", "8초 동안 피해를 대신 받는 보호막을 두른다"),
    TORTOISE_ARMOR(BLACK_TORTOISE, PASSIVE, "현무갑", "느려지는 대신 단단해지고 피해를 되돌려준다"),
    TIDAL_WAVE(BLACK_TORTOISE, ULTIMATE_LEFT, "해일", "세 겹의 파도로 쓸어 내고 소용돌이에 가둔다"),
    SANCTUARY(BLACK_TORTOISE, ULTIMATE_RIGHT, "현무진", "10초 동안 아군은 회복하고 적은 느려지는 진을 펼친다");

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

package kr.kkori.rpg.profile;

import org.bukkit.Material;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** 분야 레벨로 얻은 포인트를 투자하는 특성. 포인트당 수치는 config.yml의 talents에 있다. */
public enum Talent {
    FURY(Field.COMBAT, "맹공", Material.IRON_AXE, "근접 공격과 마법 피해 +%s%%"),
    MARKSMAN(Field.COMBAT, "명사수", Material.BOW, "화살 피해 +%s%%"),
    PRECISION(Field.COMBAT, "급소 공격", Material.SPIDER_EYE, "치명타 확률 +%s%%"),
    LIFESTEAL(Field.COMBAT, "흡혈", Material.REDSTONE, "준 피해의 %s%%만큼 체력 회복"),
    TOUGHNESS(Field.COMBAT, "강철 피부", Material.IRON_CHESTPLATE, "받는 피해 -%s%%"),

    RICH_VEIN(Field.MINING, "풍부한 광맥", Material.RAW_GOLD, "광물을 2배로 얻을 확률 +%s%%"),
    SWIFT_MINING(Field.MINING, "신속 채굴", Material.GOLDEN_PICKAXE, "블록을 캐는 속도 +%s%%"),
    AUTO_SMELT(Field.MINING, "자동 제련", Material.BLAST_FURNACE, "원석이 바로 주괴가 될 확률 %s%%"),
    GEM_FINDER(Field.MINING, "보석 탐지", Material.DIAMOND, "돌을 캘 때 광물을 발견할 확률 %s%%"),
    TOOL_CARE(Field.MINING, "도구 관리", Material.ANVIL, "곡괭이가 닳지 않을 확률 %s%%"),

    HARVEST(Field.GATHERING, "풍작", Material.GOLDEN_CARROT, "작물을 2배로 얻을 확률 +%s%%"),
    LUMBERJACK(Field.GATHERING, "벌목꾼", Material.OAK_LOG, "원목을 2배로 얻을 확률 +%s%%"),
    ANGLER(Field.GATHERING, "강태공", Material.FISHING_ROD, "입질을 기다리는 시간 -%s%%"),
    REPLANT(Field.GATHERING, "자동 파종", Material.WHEAT_SEEDS, "수확한 작물을 다시 심을 확률 %s%%"),
    GOURMET(Field.GATHERING, "미식가", Material.COOKED_BEEF, "음식으로 채우는 허기 +%s%%"),

    THRIFT(Field.CRAFTING, "재료 절약", Material.CHEST, "재료를 돌려받을 확률 +%s%%"),
    MASTERWORK(Field.CRAFTING, "장인의 손길", Material.SMITHING_TABLE, "제작한 장비에 내구성이 붙을 확률 %s%%"),
    SMELTER(Field.CRAFTING, "제련 숙련", Material.FURNACE, "제련 결과물을 하나 더 얻을 확률 %s%%"),
    REPAIRER(Field.CRAFTING, "모루 장인", Material.DAMAGED_ANVIL, "모루 사용 비용 -%s%%"),
    SCHOLAR(Field.CRAFTING, "빠른 학습", Material.BOOK, "제작 경험치 +%s%%");

    private final Field field;
    private final String label;
    private final Material icon;
    private final String description;

    Talent(Field field, String label, Material icon, String description) {
        this.field = field;
        this.label = label;
        this.icon = icon;
        this.description = description;
    }

    public static List<Talent> of(Field field) {
        return Arrays.stream(values()).filter(talent -> talent.field == field).toList();
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public Field field() {
        return field;
    }

    public String label() {
        return label;
    }

    public Material icon() {
        return icon;
    }

    /** 효과 설명. %s 자리에 수치가 들어간다. */
    public String description() {
        return description;
    }
}

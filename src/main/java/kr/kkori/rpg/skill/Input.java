package kr.kkori.rpg.skill;

/** 스킬을 쓰는 방법. 무기마다 하나씩 있다. */
public enum Input {
    LEFT("left", "좌클릭", "일반 스킬"),
    RIGHT("right", "우클릭", "일반 스킬"),
    PASSIVE("passive", "Shift 2번", "패시브"),
    ULTIMATE_LEFT("ultimate-left", "Shift+좌클릭", "궁극기"),
    ULTIMATE_RIGHT("ultimate-right", "Shift+우클릭", "궁극기");

    private final String key;
    private final String label;
    private final String category;

    Input(String key, String label, String category) {
        this.key = key;
        this.label = label;
        this.category = category;
    }

    /** 설정 파일에서 쓰는 이름 */
    String key() {
        return key;
    }

    public String label() {
        return label;
    }

    public String category() {
        return category;
    }

    public boolean isUltimate() {
        return this == ULTIMATE_LEFT || this == ULTIMATE_RIGHT;
    }
}

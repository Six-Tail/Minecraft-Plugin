package kr.kkori.rpg.ui;

import kr.kkori.rpg.ui.Glyphs.Paint;
import kr.kkori.rpg.ui.Glyphs.Piece;

import java.util.List;

/**
 * HUD를 이루는 글자 조각의 배치. 좌표는 리소스팩의 textures/hud/panel.png 기준이며, 커서는 1/4픽셀 단위로 움직인다.
 * 마지막에 커서를 처음 위치로 되돌려 전체 너비를 0으로 만들어야 셰이더가 정확한 위치로 옮길 수 있다.
 */
public final class HudLayout {

    private static final String IMAGE_FONT = "hud";
    private static final String NAME_FONT = "hud_name";
    private static final String MONEY_FONT = "hud_money";
    private static final String PANEL = "\uE010";
    private static final String BADGE = "\uE030";
    private static final String COIN = "\uE031";
    /** 너비가 1, 2, 4, ... 64인 경험치 막대 조각의 첫 글자 */
    private static final char BAR_PIECES = '\uE020';

    private static final int PANEL_WIDTH = 160;
    private static final int FACE_X = 5;
    private static final int FACE_WIDTH = 8;
    private static final int BADGE_X = 31;
    private static final int BADGE_WIDTH = 11;
    private static final int NAME_X = 47;
    private static final int COIN_X = 47;
    private static final int COIN_WIDTH = 9;
    private static final int MONEY_X = 58;
    private static final int BAR_X = 48;
    private static final int BAR_WIDTH = 104;
    private static final int RIGHT_EDGE = 152;
    private static final String SKILL_FONT = "hud_skill";
    /** 스킬 아이콘의 첫 글자. 순서는 스킬의 순서와 같다. */
    private static final char SKILLS = '\uE040';
    private static final String LOCKED = "\uE03F";
    private static final String ACTIVE = "\uE03E";
    /** 대기시간 덮개. 1부터 SHADE_STEPS까지 더한 글자를 쓴다. */
    private static final char SHADES = '\uE090';
    private static final int SHADE_STEPS = 16;
    private static final int SKILL_WIDTH = 18;
    private static final int FIRST_SKILL_X = 1;
    private static final int SKILL_GAP = 21;

    /**
     * 들고 있는 무기의 스킬
     *
     * @param icon     아이콘 번호
     * @param unlocked 전투 레벨이 충분한지
     * @param waiting  남은 대기시간의 비율 (0~1)
     * @param time     남은 시간. 표시하지 않으려면 빈 문자열
     * @param active   켜져 있는 패시브인지
     */
    public record SkillIcon(int icon, boolean unlocked, double waiting, String time, boolean active) {
    }

    private final Glyphs glyphs;

    public HudLayout(Glyphs glyphs) {
        this.glyphs = glyphs;
    }

    /**
     * @param expRatio 현재 레벨의 경험치 진행도 (0~1)
     * @param money    소지금 표시
     * @param shortMoney money가 칸을 넘칠 때 대신 쓰는 표시
     * @param badge    투자할 포인트가 있는지
     * @param skills   패널 아래에 차례로 표시할 스킬
     */
    public List<Piece> build(String name, int level, double expRatio, String money, String shortMoney, boolean badge,
                             List<SkillIcon> skills) {
        Glyphs.Line line = glyphs.line();
        line.image(0, IMAGE_FONT, PANEL, PANEL_WIDTH);
        line.face(FACE_X, IMAGE_FONT, FACE_WIDTH);
        if (badge) {
            line.image(BADGE_X, IMAGE_FONT, BADGE, BADGE_WIDTH);
        }

        String levelText = "Lv." + level;
        int levelX = RIGHT_EDGE - glyphs.width(levelText);
        line.text(levelX, NAME_FONT, levelText, Paint.GOLD);
        line.text(NAME_X, NAME_FONT, glyphs.fit(glyphs.printable(name), levelX - NAME_X - 4), Paint.WHITE);

        int filled = (int) Math.round(Math.clamp(expRatio, 0, 1) * BAR_WIDTH);
        int x = BAR_X;
        for (int bit = 6; bit >= 0; bit--) {
            int width = 1 << bit;
            if ((filled & width) != 0) {
                line.image(x, IMAGE_FONT, String.valueOf((char) (BAR_PIECES + bit)), width);
                x += width;
            }
        }

        line.image(COIN_X, IMAGE_FONT, COIN, COIN_WIDTH);
        String moneyText = glyphs.printable(money);
        if (glyphs.width(moneyText) > RIGHT_EDGE - MONEY_X) {
            moneyText = glyphs.printable(shortMoney);
        }
        line.text(MONEY_X, MONEY_FONT, moneyText, Paint.GOLD);
        for (int i = 0; i < skills.size(); i++) {
            addSkill(line, FIRST_SKILL_X + SKILL_GAP * i, skills.get(i));
        }
        line.moveTo(0);
        return line.pieces();
    }

    private void addSkill(Glyphs.Line line, int at, SkillIcon skill) {
        line.image(at, IMAGE_FONT, skill.unlocked() ? String.valueOf((char) (SKILLS + skill.icon())) : LOCKED, SKILL_WIDTH);
        int shade = (int) Math.ceil(Math.clamp(skill.waiting(), 0, 1) * SHADE_STEPS);
        if (skill.unlocked() && shade > 0) {
            line.image(at, IMAGE_FONT, String.valueOf((char) (SHADES + shade)), SKILL_WIDTH);
            line.text(at + (SKILL_WIDTH - glyphs.width(skill.time()) + 1) / 2, SKILL_FONT, skill.time(), Paint.WHITE);
        }
        if (skill.active()) {
            line.image(at, IMAGE_FONT, ACTIVE, SKILL_WIDTH);
        }
    }
}

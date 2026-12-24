package kr.kkori.rpg.ui;

import kr.kkori.rpg.ui.Glyphs.Paint;
import kr.kkori.rpg.ui.Glyphs.Piece;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** 스킬 아이콘 아래에 한 줄씩 놓는 파티원의 이름, 레벨, 체력. {@link HudLayout}처럼 끝나면 커서를 처음 위치로 되돌린다. */
final class PartyLayout {

    /** @param near 처치 보상을 나눠 받을 만큼 가까운지. 멀면 체력 막대가 회색이 된다. */
    record Member(String name, int level, long health, long maxHealth, boolean near) {
    }

    /** 줄마다 높이가 다른 글꼴을 쓴다. 뒤에 줄 번호가 붙는다. */
    private static final String FONT = "hud_party_";
    private static final String HEALTH_FONT = "hud_party_health_";
    static final int ROWS = 4;
    private static final String FRAME = "\uE200";
    /** 너비가 1, 2, 4, ... 64인 막대 조각. 가까울 때의 색 다음에 멀 때의 색이 있다. */
    private static final char BARS = '\uE210';
    private static final int BAR_PIECES = 7;

    private static final int FRAME_WIDTH = 104;
    private static final int LEFT = 1;
    private static final int NAME_X = LEFT + 3;
    private static final int RIGHT_EDGE = LEFT + FRAME_WIDTH - 3;
    private static final int BAR_X = LEFT + 1;
    private static final int BAR_WIDTH = FRAME_WIDTH - 2;

    private final Glyphs glyphs;
    private final Glyphs numbers = new Glyphs("hud-vitals");

    PartyLayout(Glyphs glyphs) throws IOException {
        this.glyphs = glyphs;
    }

    List<Piece> build(List<Member> members) {
        List<Piece> pieces = new ArrayList<>();
        for (int row = 0; row < Math.min(ROWS, members.size()); row++) {
            Member member = members.get(row);
            Glyphs.Line line = glyphs.line();
            line.image(LEFT, FONT + row, FRAME, FRAME_WIDTH);
            String level = "Lv." + member.level();
            int levelX = RIGHT_EDGE - glyphs.width(level);
            line.text(levelX, FONT + row, level, Paint.GOLD);
            line.text(NAME_X, FONT + row, glyphs.fit(glyphs.printable(member.name()), levelX - NAME_X - 4), Paint.WHITE);
            bar(line, FONT + row, member);
            line.moveTo(0);
            pieces.addAll(line.pieces());

            Glyphs.Line health = numbers.line();
            String text = member.health() + " / " + member.maxHealth();
            health.text(BAR_X + (BAR_WIDTH - numbers.width(text)) / 2, HEALTH_FONT + row, text, Paint.WHITE);
            health.moveTo(0);
            pieces.addAll(health.pieces());
        }
        return pieces;
    }

    private static void bar(Glyphs.Line line, String font, Member member) {
        double ratio = member.maxHealth() == 0 ? 0 : (double) member.health() / member.maxHealth();
        int filled = member.health() > 0 ? Math.clamp(Math.round(ratio * BAR_WIDTH), 1, BAR_WIDTH) : 0;
        int x = BAR_X;
        for (int bit = BAR_PIECES - 1; bit >= 0; bit--) {
            int width = 1 << bit;
            if ((filled & width) != 0) {
                line.image(x, font, String.valueOf((char) (BARS + (member.near() ? 0 : BAR_PIECES) + bit)), width);
                x += width;
            }
        }
    }
}

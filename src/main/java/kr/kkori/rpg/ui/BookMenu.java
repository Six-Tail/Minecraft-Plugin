package kr.kkori.rpg.ui;

import kr.kkori.rpg.Text;
import kr.kkori.rpg.book.BookTools;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;

/** 마법 책을 펼치면 나오는 첫 창 */
public final class BookMenu extends Menu {

    // 칸과 이름표의 위치는 배경 이미지(menu_book.png)와 맞춰야 한다
    private static final int CONTACTS = 19;
    private static final int MAP = 21;
    private static final int PARTY = 23;
    private static final int QUIET = 25;
    private static final int STATS = 37;
    private static final int SKILLS = 39;
    private static final int ENHANCE = 41;
    private static final int SKINS = 43;
    /** 이름표 글자를 칸 순서대로 */
    private static final String LABELS = "\uE031\uE032\uE033\uE034\uE035\uE036\uE037\uE038";
    static final int LABEL_WIDTH = 36;

    private final BookTools tools;

    public BookMenu(Player player, MenuContext context, BookTools tools) {
        super(player, context, title(context), "book");
        this.tools = tools;
    }

    private static Component title(MenuContext context) {
        if (!context.images()) {
            return Component.text("마법 책");
        }
        Glyphs.Line line = context.glyphs().line();
        line.image(WINDOW_X, "menu", "\uE00A", WINDOW_WIDTH);
        line.image(WINDOW_X + 56, "menu", "\uE030", 64);
        for (int i = 0; i < LABELS.length(); i++) {
            line.image(WINDOW_X + 16 + i % 4 * 36, "menu", LABELS.substring(i, i + 1), LABEL_WIDTH);
        }
        return title(line);
    }

    @Override
    protected void render() {
        int unread = tools.whispers().unread(player.getUniqueId());
        set(CONTACTS, icon(Material.WRITABLE_BOOK, "book/contacts", Text.item("<#C9A6FF>연락처"), List.of(
                Text.item("<#8A8A99>접속 중인 친구에게 귓속말, 순간이동 요청"),
                unread > 0 ? Text.item("<#6BE585>읽지 않은 귓속말 %s개", unread) : Component.empty())));
        set(MAP, icon(Material.MAP, "book/map", Text.item("<#FFD76A>지도 펼치기"), List.of(
                Text.item("<#8A8A99>주변 지형과 파티원, 시작 지점, 죽은 곳을 봅니다"))));
        set(PARTY, icon(Material.PLAYER_HEAD, "book/party", Text.item("<#7FD4FF>파티"), List.of(
                Text.item("<#8A8A99>파티원 보기와 관리"))));
        boolean quiet = tools.quiet().isOn(player);
        set(QUIET, icon(quiet ? Material.REDSTONE_TORCH : Material.BELL, quiet ? "book/quiet_on" : "book/quiet_off",
                Text.item("<#FFB38A>방해 금지  %s", quiet ? "켜짐" : "꺼짐"), List.of(
                        Text.item("<#8A8A99>켜면 파티원의 연락만 받습니다"))));
        set(STATS, icon(Material.EXPERIENCE_BOTTLE, "book/stats", Text.item("<#FFD76A>스탯과 특성"), List.of()));
        set(SKILLS, icon(Material.BLAZE_POWDER, "book/skills", Text.item("<#8FB0FF>스킬"), List.of()));
        set(ENHANCE, icon(Material.ANVIL, "book/enhance", Text.item("<#FF9A5E>장비 강화"), List.of()));
        set(SKINS, icon(Material.PAINTING, "book/skins", Text.item("<#E6D8FF>데미지 스킨"), List.of()));
    }

    @Override
    protected void click(int slot, boolean shift) {
        switch (slot) {
            case CONTACTS -> {
                clickSound();
                new ContactsMenu(player, context, tools, 0).open();
            }
            case MAP -> {
                clickSound();
                if (context.images()) {
                    new MapMenu(player, context, tools).open();
                } else {
                    MapMenu.unfold(player, tools);
                }
            }
            case PARTY -> {
                player.closeInventory();
                player.performCommand("파티");
            }
            case QUIET -> {
                tools.quiet().toggle(player);
                clickSound();
                render();
            }
            case STATS -> go("스탯");
            case SKILLS -> go("스킬");
            case ENHANCE -> go("강화");
            case SKINS -> go("데미지스킨");
            default -> {
            }
        }
    }

    private void go(String command) {
        clickSound();
        player.performCommand(command);
    }
}

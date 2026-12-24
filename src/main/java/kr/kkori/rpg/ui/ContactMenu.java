package kr.kkori.rpg.ui;

import kr.kkori.rpg.Text;
import kr.kkori.rpg.book.BookTools;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** 연락처에서 고른 한 사람에게 할 수 있는 일 */
public final class ContactMenu extends Menu {

    // 칸 위치는 배경 이미지(menu_contact.png)와 맞춰야 한다
    private static final int HEAD_SLOT = 4;
    private static final int WHISPER_SLOT = 20;
    private static final int TELEPORT_SLOT = 22;
    private static final int PARTY_SLOT = 24;
    private static final int BACK_SLOT = 45;

    private final BookTools tools;
    private final UUID otherId;
    private final String name;

    ContactMenu(Player player, MenuContext context, BookTools tools, Player other) {
        super(player, context, title(context, other), "contact");
        this.tools = tools;
        this.otherId = other.getUniqueId();
        this.name = other.getName();
    }

    private static Component title(MenuContext context, Player other) {
        if (!context.images()) {
            return Component.text(other.getName());
        }
        Glyphs.Line line = context.glyphs().line();
        line.image(WINDOW_X, "menu", "\uE00C", WINDOW_WIDTH);
        for (int i = 0; i < 3; i++) {
            line.image(WINDOW_X + 34 + i * 36, "menu", String.valueOf((char) ('\uE03A' + i)), BookMenu.LABEL_WIDTH);
        }
        return title(line);
    }

    /** 레벨, 파티원인지, 읽지 않은 귓속말 */
    static List<Component> about(Player player, Player other, MenuContext context, BookTools tools) {
        List<Component> lines = new ArrayList<>();
        lines.add(Text.item("<#FFD76A>Lv.%s", context.profiles().get(other.getUniqueId()).overall().level()));
        if (tools.parties().mates(player).contains(other)) {
            lines.add(Text.item("<#7FD4FF>파티원"));
        }
        if (tools.quiet().isOn(other)) {
            lines.add(Text.item("<#FFB38A>방해 금지 중"));
        }
        int unread = tools.whispers().unread(player.getUniqueId(), other.getUniqueId());
        if (unread > 0) {
            lines.add(Text.item("<#6BE585>읽지 않은 귓속말 %s개", unread));
        }
        return lines;
    }

    @Override
    protected void render() {
        Player other = Bukkit.getPlayer(otherId);
        set(BACK_SLOT, button("뒤로"));
        if (other != null) {
            set(HEAD_SLOT, ContactsMenu.head(other, about(player, other, context, tools)));
        }
        set(WHISPER_SLOT, icon(Material.FEATHER, "book/whisper", Text.item("<#C9A6FF>귓속말"),
                List.of(Text.item("<#8A8A99>나눈 말을 보고 답장합니다"))));
        set(TELEPORT_SLOT, icon(Material.ENDER_PEARL, "book/teleport", Text.item("<#6BE585>순간이동 요청"),
                List.of(Text.item("<#8A8A99>상대가 수락하면 그 곁으로 이동합니다"))));
        set(PARTY_SLOT, icon(Material.PLAYER_HEAD, "book/party", Text.item("<#7FD4FF>파티 초대"), List.of()));
    }

    @Override
    protected void click(int slot, boolean shift) {
        if (slot == BACK_SLOT) {
            clickSound();
            new ContactsMenu(player, context, tools, 0).open();
            return;
        }
        if (slot != WHISPER_SLOT && slot != TELEPORT_SLOT && slot != PARTY_SLOT) {
            return;
        }
        player.closeInventory();
        Player other = Bukkit.getPlayer(otherId);
        if (other == null) {
            Text.send(player, Text.FAIL + "%s님이 접속을 끊었습니다.", name);
        } else if (slot == WHISPER_SLOT) {
            tools.dialog().open(player, other);
        } else if (slot == TELEPORT_SLOT) {
            tools.teleports().request(player, other);
        } else {
            player.performCommand("파티 초대 " + name);
        }
    }
}

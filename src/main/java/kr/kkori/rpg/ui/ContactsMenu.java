package kr.kkori.rpg.ui;

import kr.kkori.rpg.Text;
import kr.kkori.rpg.book.BookTools;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** 접속 중인 다른 플레이어의 목록 */
public final class ContactsMenu extends Menu {

    // 칸 위치는 배경 이미지(menu_contacts.png)와 맞춰야 한다
    private static final int ROWS = 4;
    private static final int COLUMNS = 7;
    private static final int BACK_SLOT = 45;
    private static final int NEXT_SLOT = 53;

    private final BookTools tools;
    private final int page;
    private final int pages;
    /** 이 쪽에 보이는 사람들 */
    private final List<UUID> shown;

    public ContactsMenu(Player player, MenuContext context, BookTools tools, int page) {
        super(player, context, title(context), "contacts");
        this.tools = tools;
        List<Player> others = new ArrayList<>(Bukkit.getOnlinePlayers());
        others.removeIf(other -> other.equals(player) || !player.canSee(other));
        List<Player> mates = tools.parties().mates(player);
        others.sort(Comparator.comparing((Player other) -> tools.whispers().unread(player.getUniqueId(), other.getUniqueId()) == 0)
                .thenComparing(other -> !mates.contains(other)).thenComparing(Player::getName, String.CASE_INSENSITIVE_ORDER));
        int size = ROWS * COLUMNS;
        this.pages = Math.max(1, Math.ceilDiv(others.size(), size));
        this.page = page % pages;
        this.shown = others.stream().skip((long) this.page * size).limit(size).map(Player::getUniqueId).toList();
    }

    private static Component title(MenuContext context) {
        if (!context.images()) {
            return Component.text("연락처");
        }
        Glyphs.Line line = context.glyphs().line();
        line.image(WINDOW_X, "menu", "\uE00B", WINDOW_WIDTH);
        line.image(WINDOW_X + 64, "menu", "\uE039", 48);
        return title(line);
    }

    @Override
    protected void render() {
        set(BACK_SLOT, button("뒤로"));
        set(NEXT_SLOT, button("다음 쪽 (%d/%d)".formatted(page + 1, pages)));
        for (int i = 0; i < ROWS * COLUMNS; i++) {
            Player other = i < shown.size() ? Bukkit.getPlayer(shown.get(i)) : null;
            set(9 + i / COLUMNS * 9 + 1 + i % COLUMNS, other == null ? null : head(other));
        }
    }

    private ItemStack head(Player other) {
        List<Component> lore = new ArrayList<>(ContactMenu.about(player, other, context, tools));
        lore.add(Component.empty());
        lore.add(Text.item("<#6EC6FF>▶ 클릭하여 연락하기"));
        return head(other, lore);
    }

    static ItemStack head(Player other, List<Component> lore) {
        ItemStack item = item(Material.PLAYER_HEAD, Text.item("<white>%s", other.getName()), lore);
        item.editMeta(SkullMeta.class, meta -> meta.setPlayerProfile(other.getPlayerProfile()));
        return item;
    }

    @Override
    protected void click(int slot, boolean shift) {
        if (slot == BACK_SLOT) {
            clickSound();
            new BookMenu(player, context, tools).open();
        } else if (slot == NEXT_SLOT) {
            clickSound();
            new ContactsMenu(player, context, tools, page + 1).open();
        } else {
            int index = (slot / 9 - 1) * COLUMNS + slot % 9 - 1;
            boolean head = slot / 9 >= 1 && slot / 9 <= ROWS && slot % 9 >= 1 && slot % 9 <= COLUMNS;
            Player other = head && index < shown.size() ? Bukkit.getPlayer(shown.get(index)) : null;
            if (other != null) {
                clickSound();
                new ContactMenu(player, context, tools, other).open();
            }
        }
    }
}

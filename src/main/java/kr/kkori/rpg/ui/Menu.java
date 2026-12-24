package kr.kkori.rpg.ui;

import kr.kkori.rpg.Text;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.Plugin;

import java.util.List;

/** 6줄짜리 상자 메뉴의 공통 부분. 배경은 제목 자리에 넣은 리소스팩 이미지로 그린다. */
public abstract class Menu implements InventoryHolder {

    /** 모든 메뉴의 클릭을 처리한다. 메뉴가 열린 동안 아이템은 옮길 수 없다. */
    public static final class ClickListener implements Listener {

        private final Plugin plugin;

        public ClickListener(Plugin plugin) {
            this.plugin = plugin;
        }

        @EventHandler
        public void onClick(InventoryClickEvent event) {
            Inventory top = event.getView().getTopInventory();
            if (top.getHolder(false) instanceof Menu menu) {
                event.setCancelled(true);
                boolean own = event.getClickedInventory() instanceof PlayerInventory;
                if (event.getClickedInventory() == top || own) {
                    int slot = event.getSlot();
                    boolean shift = event.isShiftClick();
                    // 클릭 이벤트 안에서 다른 창을 열면 안 되므로 다음 틱에 처리한다
                    plugin.getServer().getScheduler().runTask(plugin, () -> {
                        if (menu.player.getOpenInventory().getTopInventory() == top) {
                            if (own) {
                                menu.clickOwn(slot);
                            } else {
                                menu.click(slot, shift);
                            }
                        }
                    });
                }
            }
        }

        @EventHandler
        public void onDrag(InventoryDragEvent event) {
            if (event.getView().getTopInventory().getHolder(false) instanceof Menu) {
                event.setCancelled(true);
            }
        }
    }

    private static final int SIZE = 54;
    private static final Key FONT = Key.key("kkori", "menu");
    /** 제목이 시작하는 8픽셀 여백을 되돌려 이미지를 창의 왼쪽 끝에 맞춘다. */
    private static final String SHIFT_LEFT = "\uF008";
    private static final NamespacedKey BLANK = new NamespacedKey("kkori", "blank");

    /** Glyphs.Line으로 제목을 그릴 때, 제목이 시작하는 위치에서 창의 왼쪽 끝까지 */
    protected static final int WINDOW_X = -8;
    protected static final int WINDOW_WIDTH = 176;
    private static final TextColor GOLD = TextColor.color(0xFFD76A);

    protected final Player player;
    protected final MenuContext context;
    private final Inventory inventory;

    /**
     * @param name  배경 이미지 이름 (menu_*.png의 * 부분)
     * @param image 리소스팩 kkori:menu 폰트에서 배경 이미지와 그 위의 제목 그림에 해당하는 글자들
     */
    protected Menu(Player player, MenuContext context, String title, String name, String image) {
        this(player, context, context.images()
                ? Component.text(SHIFT_LEFT + image, NamedTextColor.WHITE).font(FONT)
                : Component.text(title), name);
    }

    protected Menu(Player player, MenuContext context, Component title, String name) {
        this.player = player;
        this.context = context;
        this.inventory = Bukkit.createInventory(this, SIZE, title);
        if (context.images()) {
            context.masks().of(name).forEach(inventory::setItem);
        }
    }

    /** 위치를 맞춰 놓은 그림과 글자를 창 제목으로 바꾼다. */
    protected static Component title(Glyphs.Line line) {
        TextComponent.Builder title = Component.text();
        for (Glyphs.Piece piece : line.pieces()) {
            title.append(Component.text(piece.text(), piece.paint() == Glyphs.Paint.GOLD ? GOLD : NamedTextColor.WHITE)
                    .font(Key.key("kkori", piece.font())));
        }
        return title.build();
    }

    protected abstract void render();

    protected abstract void click(int slot, boolean shift);

    /** 메뉴 아래에 보이는 플레이어 보관함을 클릭했을 때. slot은 보관함의 칸 번호 */
    protected void clickOwn(int slot) {
    }

    public final void open() {
        render();
        player.openInventory(inventory);
    }

    @Override
    public final Inventory getInventory() {
        return inventory;
    }

    protected final void set(int slot, ItemStack item) {
        inventory.setItem(slot, item);
    }

    /** 투자 결과에 맞는 소리를 내고, 성공했으면 화면을 새로 그린다. */
    protected final void invested(int points) {
        if (points > 0) {
            player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.5f, 1.4f);
            render();
        } else {
            deniedSound();
        }
    }

    protected final void deniedSound() {
        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.6f, 0.7f);
    }

    protected final void clickSound() {
        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.4f, 1.2f);
    }

    protected static ItemStack item(Material material, Component name, List<Component> lore) {
        ItemStack item = new ItemStack(material);
        item.editMeta(meta -> {
            meta.displayName(name);
            meta.lore(lore);
        });
        return item;
    }

    /** @param model 이미지를 쓸 때의 모양 (kkori:model). 쓰지 않으면 material 그대로 보인다. */
    protected final ItemStack icon(Material material, String model, Component name, List<Component> lore) {
        ItemStack item = item(material, name, lore);
        if (context.images()) {
            item.editMeta(meta -> meta.setItemModel(new NamespacedKey("kkori", model)));
        }
        return item;
    }

    /** 배경 이미지에 그려진 버튼 위에 얹는 투명 아이템. 이미지를 쓰지 않으면 화살로 보인다. */
    protected final ItemStack button(String label) {
        ItemStack item = item(Material.ARROW, Text.item("<white>%s", label), List.of());
        if (context.images()) {
            item.editMeta(meta -> meta.setItemModel(BLANK));
        }
        return item;
    }
}

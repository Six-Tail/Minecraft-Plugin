package kr.kkori.kingdom.ui;

import kr.kkori.kingdom.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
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

import java.util.ArrayList;
import java.util.List;

/** 6줄짜리 상자 메뉴의 공통 부분 */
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
            if (!(top.getHolder(false) instanceof Menu menu)) {
                return;
            }
            event.setCancelled(true);
            boolean own = event.getClickedInventory() instanceof PlayerInventory;
            if (event.getClickedInventory() != top && !own || !event.isLeftClick() && !event.isRightClick()) {
                return;
            }
            int slot = event.getSlot();
            boolean shift = event.isShiftClick();
            // 클릭 이벤트 안에서 보관함을 바꾸거나 다른 창을 열면 안 되므로 다음 틱에 처리한다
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

        @EventHandler
        public void onDrag(InventoryDragEvent event) {
            if (event.getView().getTopInventory().getHolder(false) instanceof Menu) {
                event.setCancelled(true);
            }
        }
    }

    private static final int SIZE = 54;
    private static final int NAMES_PER_LINE = 5;

    protected final Player player;
    private final Inventory inventory;

    protected Menu(Player player, Component title) {
        this.player = player;
        this.inventory = Bukkit.createInventory(this, SIZE, title);
    }

    protected abstract void render();

    protected abstract void click(int slot, boolean shift);

    /** 메뉴 아래에 보이는 플레이어 보관함을 클릭했을 때. slot은 보관함의 칸 번호 */
    protected void clickOwn(int slot) {
    }

    public final void open() {
        redraw();
        player.openInventory(inventory);
    }

    protected final void redraw() {
        inventory.clear();
        render();
    }

    @Override
    public final Inventory getInventory() {
        return inventory;
    }

    protected final void set(int slot, ItemStack item) {
        inventory.setItem(slot, item);
    }

    /** 열려 있는 이 종류의 창을 모두 새로 그린다. */
    public static void refreshAll(Class<? extends Menu> type) {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.getOpenInventory().getTopInventory().getHolder(false) instanceof Menu menu && type.isInstance(menu)) {
                menu.redraw();
            }
        }
    }

    /** 이름을 한 줄에 몇 개씩 나누어 적는다. */
    protected static List<Component> nameLines(List<String> names) {
        List<Component> lines = new ArrayList<>();
        for (int i = 0; i < names.size(); i += NAMES_PER_LINE) {
            lines.add(Text.item("<white>%s", String.join(", ", names.subList(i, Math.min(names.size(), i + NAMES_PER_LINE)))));
        }
        return lines;
    }

    /** 창을 닫고 Towny 명령어를 대신 쳐 준다. 되는지와 그 이유는 Towny가 채팅으로 알려 준다. */
    protected final void run(String command) {
        player.closeInventory();
        player.performCommand(command);
    }

    protected final void sound(Sound sound) {
        player.playSound(player.getLocation(), sound, 0.5f, 1);
    }

    static ItemStack item(Material material, Component name, List<Component> lore) {
        ItemStack item = new ItemStack(material);
        item.editMeta(meta -> {
            meta.displayName(name);
            meta.lore(lore);
        });
        return item;
    }
}

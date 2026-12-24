package kr.kkori.rpg.book;

import kr.kkori.rpg.Text;
import kr.kkori.rpg.skill.SkillListener;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ShapelessRecipe;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/** 마법 책을 나눠 주고, 들고 우클릭하면 펼친다. */
public final class BookListener implements Listener {

    private final Plugin plugin;
    private final MagicBook book;
    private final Consumer<Player> menu;
    private final boolean giveOnJoin;
    private final NamespacedKey givenKey;
    private final NamespacedKey recipeKey;
    /** 블록을 우클릭하면 이벤트가 두 번 올 수 있어 마지막으로 쓴 틱을 기억한다 */
    private final Map<UUID, Integer> lastUse = new HashMap<>();

    /** @param menu 책을 펼쳤을 때 여는 창 */
    public BookListener(Plugin plugin, MagicBook book, Consumer<Player> menu, boolean giveOnJoin) {
        this.plugin = plugin;
        this.book = book;
        this.menu = menu;
        this.giveOnJoin = giveOnJoin;
        this.givenKey = new NamespacedKey(plugin, "magic_book_given");
        this.recipeKey = new NamespacedKey(plugin, "magic_book");
    }

    public void addRecipe() {
        ShapelessRecipe recipe = new ShapelessRecipe(recipeKey, book.create());
        recipe.addIngredient(Material.BOOK);
        recipe.addIngredient(Material.AMETHYST_SHARD);
        plugin.getServer().addRecipe(recipe);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        player.discoverRecipe(recipeKey);
        if (giveOnJoin && !player.getPersistentDataContainer().has(givenKey)
                && player.getInventory().addItem(book.create()).isEmpty()) { // 자리가 없으면 다음에 들어올 때 준다
            player.getPersistentDataContainer().set(givenKey, PersistentDataType.BOOLEAN, true);
            Text.send(player, "<#C9A6FF>✦ <white>마법 책을 받았습니다. 들고 우클릭하면 연락처와 지도가 펼쳐집니다.");
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        lastUse.remove(event.getPlayer().getUniqueId());
    }

    // 허공을 클릭한 이벤트는 처음부터 취소된 상태로 오므로 ignoreCancelled를 쓰지 않는다
    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        if (event.getHand() != EquipmentSlot.HAND || !event.getAction().isRightClick() || !book.isBook(event.getItem())
                || event.useItemInHand() == Event.Result.DENY || SkillListener.opensBlock(event)) {
            return;
        }
        event.setCancelled(true);
        int now = Bukkit.getCurrentTick();
        Integer before = lastUse.put(player.getUniqueId(), now);
        if (before != null && now - before <= 2) {
            return;
        }
        player.playSound(player.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, 0.8f, 1);
        if (book.isMap(event.getItem())) {
            book.fold(player, EquipmentSlot.HAND);
        } else {
            menu.accept(player);
        }
    }
}

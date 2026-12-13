package kr.kkori.economy;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;

public final class PlayerListener implements Listener {

    private final EconomyService economy;
    private final Checks checks;
    private final Sidebar sidebar;

    public PlayerListener(EconomyService economy, Checks checks, Sidebar sidebar) {
        this.economy = economy;
        this.checks = checks;
        this.sidebar = sidebar;
    }

    // 다른 플러그인이 접속 이벤트에서 잔고를 쓸 수 있도록 먼저 계좌를 만든다
    @EventHandler(priority = EventPriority.LOWEST)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        economy.register(player.getUniqueId(), player.getName());
        sidebar.show(player, economy.format(economy.getBalance(player.getUniqueId())));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        sidebar.remove(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onUseCheck(PlayerInteractEvent event) {
        if (event.getAction().isRightClick() && event.getHand() == EquipmentSlot.HAND
                && checks.isCheck(event.getItem())) {
            event.setCancelled(true);
            checks.redeemHeld(event.getPlayer());
        }
    }
}

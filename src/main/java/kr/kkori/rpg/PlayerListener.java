package kr.kkori.rpg;

import com.destroystokyo.paper.event.player.PlayerPostRespawnEvent;
import kr.kkori.economy.api.BalanceChangeEvent;
import kr.kkori.economy.api.EconomyApi;
import kr.kkori.rpg.combat.Rewards;
import kr.kkori.rpg.combat.Rewards.Reward;
import kr.kkori.rpg.combat.StatEffects;
import kr.kkori.rpg.profile.ProfileService;
import kr.kkori.rpg.ui.ExpBar;
import kr.kkori.rpg.ui.Sidebar;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent.RespawnReason;

public final class PlayerListener implements Listener {

    private final ProfileService profiles;
    private final StatEffects effects;
    private final Growth growth;
    private final Rewards rewards;
    private final EconomyApi economy;
    private final Sidebar sidebar;
    private final ExpBar expBar;

    public PlayerListener(ProfileService profiles, StatEffects effects, Growth growth, Rewards rewards,
                          EconomyApi economy, Sidebar sidebar, ExpBar expBar) {
        this.profiles = profiles;
        this.effects = effects;
        this.growth = growth;
        this.rewards = rewards;
        this.economy = economy;
        this.sidebar = sidebar;
        this.expBar = expBar;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        effects.apply(player, profiles.get(player.getUniqueId()));
        sidebar.show(player);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        expBar.hide(event.getPlayer());
        sidebar.remove(event.getPlayer());
    }

    /** 부활하면 속성이 초기화되므로 다시 적용하고 늘어난 최대 체력까지 채운다. */
    @EventHandler
    public void onRespawn(PlayerPostRespawnEvent event) {
        Player player = event.getPlayer();
        effects.apply(player, profiles.get(player.getUniqueId()));
        if (event.getRespawnReason() == RespawnReason.DEATH) { // 엔드에서 돌아올 때는 채우지 않음
            player.setHealth(StatEffects.maxHealth(player));
        }
    }

    @EventHandler
    public void onBalanceChange(BalanceChangeEvent event) {
        Player player = Bukkit.getPlayer(event.getPlayerId());
        if (player != null) {
            sidebar.refresh(player);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onKill(EntityDeathEvent event) {
        Player killer = event.getEntity().getKiller();
        if (killer == null || event.getEntity() instanceof Player) {
            return;
        }
        Reward reward = rewards.of(event.getEntity());
        boolean paid = reward.money() > 0
                && economy.deposit(killer.getUniqueId(), reward.money(), "몬스터 처치").isSuccess();
        if (paid || reward.exp() > 0) {
            growth.addExp(killer, reward.exp(), paid ? "+" + economy.format(reward.money()) : "");
        }
    }
}

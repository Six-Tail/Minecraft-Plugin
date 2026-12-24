package kr.kkori.rpg;

import com.destroystokyo.paper.event.player.PlayerPostRespawnEvent;
import kr.kkori.economy.api.BalanceChangeEvent;
import kr.kkori.economy.api.EconomyApi;
import kr.kkori.rpg.combat.Rewards;
import kr.kkori.rpg.combat.Rewards.Reward;
import kr.kkori.rpg.combat.StatEffects;
import kr.kkori.rpg.gear.GearBonuses;
import kr.kkori.rpg.gear.GearStat;
import kr.kkori.rpg.party.Parties;
import kr.kkori.rpg.profile.Field;
import kr.kkori.rpg.profile.ProfileService;
import kr.kkori.rpg.ui.ExpBar;
import kr.kkori.rpg.ui.StatusView;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent.RespawnReason;

import java.util.List;

public final class PlayerListener implements Listener {

    private final ProfileService profiles;
    private final StatEffects effects;
    private final Growth growth;
    private final Rewards rewards;
    private final GearBonuses gear;
    private final Parties parties;
    private final EconomyApi economy;
    private final StatusView statusView;
    private final ExpBar expBar;

    public PlayerListener(ProfileService profiles, StatEffects effects, Growth growth, Rewards rewards,
                          GearBonuses gear, Parties parties, EconomyApi economy, StatusView statusView, ExpBar expBar) {
        this.profiles = profiles;
        this.effects = effects;
        this.growth = growth;
        this.rewards = rewards;
        this.gear = gear;
        this.parties = parties;
        this.economy = economy;
        this.statusView = statusView;
        this.expBar = expBar;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        effects.apply(player, profiles.get(player.getUniqueId()));
        statusView.show(player);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        expBar.hide(event.getPlayer());
        statusView.remove(event.getPlayer());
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
            statusView.refresh(player);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onKill(EntityDeathEvent event) {
        Player killer = event.getEntity().getKiller();
        if (killer == null || event.getEntity() instanceof Player) {
            return;
        }
        List<Player> sharers = parties.sharers(killer);
        Reward reward = rewards.of(event.getEntity()).share(sharers.size(), parties.settings().bonusPerMember());
        sharers.forEach(player -> give(player, reward));
    }

    private void give(Player player, Reward reward) {
        long money = Math.round(reward.money() * (1 + gear.of(player, GearStat.MONEY) / 100));
        long exp = Math.round(reward.exp() * (1 + gear.of(player, GearStat.EXP) / 100));
        boolean paid = money > 0 && economy.deposit(player.getUniqueId(), money, "몬스터 처치").isSuccess();
        if (paid || exp > 0) {
            growth.addExp(player, Field.COMBAT, exp, paid ? "+" + economy.format(money) : "");
        }
    }
}

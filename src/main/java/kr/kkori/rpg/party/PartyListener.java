package kr.kkori.rpg.party;

import kr.kkori.rpg.Text;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/** 파티원끼리 다치지 않게 하고, 파티장이 접속을 끊으면 다른 사람에게 넘긴다. */
public final class PartyListener implements Listener {

    private final Parties parties;

    public PartyListener(Parties parties) {
        this.parties = parties;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onAttack(EntityDamageByEntityEvent event) {
        if (event.getEntity() instanceof Player victim && event.getDamageSource().getCausingEntity() instanceof Player attacker
                && attacker != victim && parties.areAllies(attacker, victim)) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        parties.quit(event.getPlayer().getUniqueId()).ifPresent(leader ->
                Parties.online(parties.of(leader.getUniqueId())).filter(member -> !member.equals(event.getPlayer()))
                        .forEach(member -> Text.send(member, PartyCommand.PREFIX + "%s님이 접속을 끊어 %s님이 파티장이 됐습니다.",
                                event.getPlayer().getName(), leader.getName())));
    }
}

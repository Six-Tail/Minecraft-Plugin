package kr.kkori.kingdom;

import kr.kkori.kingdom.capital.Capital;
import kr.kkori.kingdom.capital.Goal;
import kr.kkori.kingdom.village.VillageService;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

/** 접속하면 지금 함께 짓는 건물을, 마을이 없으면 마을을 만드는 방법을 알려 준다. */
final class WelcomeListener implements Listener {

    private final Capital capital;
    private final VillageService villages;

    /** @param villages Towny가 없으면 null */
    WelcomeListener(Capital capital, VillageService villages) {
        this.capital = capital;
        this.villages = villages;
    }

    /** Towny가 주민을 불러온 뒤에 알린다. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        Goal goal = capital.current();
        switch (capital.phase()) {
            case GATHERING -> Text.send(player, Text.INFO + "지금 모으는 재료: <#FFD76A>%s %s%%<white>  /수도",
                    goal.name(), (int) (capital.progress(goal) * 100));
            case BUILDING -> Text.send(player, Text.INFO + "지금 함께 짓는 건물: <#FFD76A>%s<white>  재료는 /수도", goal.name());
            case FINISHED -> {
            }
        }
        if (villages != null && villages.towns().of(player) == null) {
            Text.send(player, Text.INFO + "아직 마을이 없습니다. 만들거나 초대를 받으려면 /마을");
        }
    }
}

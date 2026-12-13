package kr.kkori.rpg;

import kr.kkori.rpg.combat.StatEffects;
import kr.kkori.rpg.profile.Profile;
import kr.kkori.rpg.profile.ProfileService;
import kr.kkori.rpg.profile.ProfileService.ExpGain;
import kr.kkori.rpg.profile.Stat;
import kr.kkori.rpg.ui.ExpBar;
import kr.kkori.rpg.ui.Sidebar;
import net.kyori.adventure.title.Title;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.time.Duration;

/** 프로필 변경과 그에 따른 능력치, 화면 갱신을 한곳에서 처리한다. */
public final class Growth {

    private final ProfileService profiles;
    private final StatEffects effects;
    private final Sidebar sidebar;
    private final ExpBar expBar;

    public Growth(ProfileService profiles, StatEffects effects, Sidebar sidebar, ExpBar expBar) {
        this.profiles = profiles;
        this.effects = effects;
        this.sidebar = sidebar;
        this.expBar = expBar;
    }

    /** @param moneyText 함께 받은 돈 표시. 없으면 빈 문자열 */
    public void addExp(Player player, long amount, String moneyText) {
        ExpGain gain = profiles.addExp(player.getUniqueId(), amount);
        long shownExp = profiles.isMaxLevel(gain.before()) ? 0 : amount;
        expBar.show(player, gain.after(), shownExp, moneyText);
        if (gain.levelsGained() > 0) {
            celebrate(player, gain.after());
        }
        sidebar.refresh(player);
    }

    public Profile setLevel(Player player, int level) {
        return applied(player, profiles.setLevel(player.getUniqueId(), level));
    }

    public Profile resetStats(Player player) {
        return applied(player, profiles.resetStats(player.getUniqueId()));
    }

    public int invest(Player player, Stat stat, int points) {
        int invested = profiles.investPoints(player.getUniqueId(), stat, points);
        if (invested > 0) {
            applied(player, profiles.get(player.getUniqueId()));
        }
        return invested;
    }

    private Profile applied(Player player, Profile profile) {
        effects.apply(player, profile);
        sidebar.refresh(player);
        return profile;
    }

    private void celebrate(Player player, Profile profile) {
        player.showTitle(Title.title(
                Text.of("<gradient:#FFD76A:#FF8A3D>LEVEL UP"),
                Text.of("<white>레벨 <#FFD76A>%s <white>달성", profile.level()),
                Title.Times.times(Duration.ofMillis(200), Duration.ofMillis(1600), Duration.ofMillis(500))));
        player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.6f, 1.3f);
        int points = profiles.availablePoints(profile);
        if (points > 0) {
            Text.send(player, "<#6BE585>▲ <white>투자할 수 있는 스탯 포인트가 <#6BE585>%s<white>점 있습니다. "
                    + "<click:run_command:'/스탯'><hover:show_text:'스탯 창 열기'><#FFD76A>[스탯 창 열기]</hover></click>", points);
        }
    }
}

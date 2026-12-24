package kr.kkori.rpg;

import kr.kkori.rpg.combat.StatEffects;
import kr.kkori.rpg.profile.Field;
import kr.kkori.rpg.profile.Profile;
import kr.kkori.rpg.profile.ProfileService;
import kr.kkori.rpg.profile.ProfileService.Gain;
import kr.kkori.rpg.profile.Stat;
import kr.kkori.rpg.profile.Talent;
import kr.kkori.rpg.ui.ExpBar;
import kr.kkori.rpg.ui.StatusView;
import net.kyori.adventure.title.Title;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.time.Duration;

/** 프로필 변경과 그에 따른 능력치, 화면 갱신을 한곳에서 처리한다. */
public final class Growth {

    private final ProfileService profiles;
    private final StatEffects effects;
    private final StatusView statusView;
    private final ExpBar expBar;

    public Growth(ProfileService profiles, StatEffects effects, StatusView statusView, ExpBar expBar) {
        this.profiles = profiles;
        this.effects = effects;
        this.statusView = statusView;
        this.expBar = expBar;
    }

    /** @param moneyText 함께 받은 돈 표시. 없으면 빈 문자열 */
    public void addExp(Player player, Field field, long amount, String moneyText) {
        Gain gain = profiles.addExp(player.getUniqueId(), field, amount);
        expBar.show(player, gain.after(), field, profiles.isMaxLevel(gain.before(), field) ? 0 : amount, moneyText);
        if (gain.fieldLevelUp(field)) {
            announceField(player, gain.after(), field);
        }
        announceOverall(player, gain);
    }

    public void addOverallExp(Player player, long amount) {
        announceOverall(player, profiles.addOverallExp(player.getUniqueId(), amount));
    }

    public Profile setLevel(Player player, int level) {
        return applied(player, profiles.setLevel(player.getUniqueId(), level));
    }

    public Profile setFieldLevel(Player player, Field field, int level) {
        return applied(player, profiles.setFieldLevel(player.getUniqueId(), field, level));
    }

    public void resetStats(Player player) {
        applied(player, profiles.resetStats(player.getUniqueId()));
    }

    public void resetTalents(Player player, Field field) {
        applied(player, profiles.resetTalents(player.getUniqueId(), field));
    }

    public void resetPoints(Player player) {
        applied(player, profiles.resetPoints(player.getUniqueId()));
    }

    /** @return 실제로 투자한 포인트 */
    public int invest(Player player, Stat stat, int points) {
        return invested(player, profiles.invest(player.getUniqueId(), stat, points));
    }

    /** @return 실제로 투자한 포인트 */
    public int invest(Player player, Talent talent, int points) {
        return invested(player, profiles.invest(player.getUniqueId(), talent, points));
    }

    private int invested(Player player, int points) {
        if (points > 0) {
            applied(player, profiles.get(player.getUniqueId()));
        }
        return points;
    }

    private Profile applied(Player player, Profile profile) {
        effects.apply(player, profile);
        statusView.refresh(player);
        return profile;
    }

    private void announceField(Player player, Profile profile, Field field) {
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.7f, 1.5f);
        int points = profiles.availableTalentPoints(profile, field);
        Text.send(player, "<" + field.color() + ">▲ %s 레벨 %s <white>달성!" + (points > 0
                ? " 특성 포인트 <" + field.color() + ">" + points + "<white>점  " + button("/특성 " + field.label(), "특성 투자")
                : ""), field.label(), profile.field(field).level());
    }

    private void announceOverall(Player player, Gain gain) {
        if (gain.overallLevelUp()) {
            Profile profile = gain.after();
            effects.apply(player, profile); // 레벨이 모자라던 장비가 적용될 수 있다
            player.showTitle(Title.title(
                    Text.of("<gradient:#FFD76A:#FF8A3D>LEVEL UP"),
                    Text.of("<white>종합 레벨 <#FFD76A>%s <white>달성", profile.overall().level()),
                    Title.Times.times(Duration.ofMillis(200), Duration.ofMillis(1600), Duration.ofMillis(500))));
            player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.6f, 1.3f);
            int points = profiles.availableStatPoints(profile);
            if (points > 0) {
                Text.send(player, "<#6BE585>▲ <white>스탯 포인트 <#6BE585>%s<white>점을 투자할 수 있습니다.  "
                        + button("/스탯", "스탯 투자"), points);
            }
        }
        statusView.refresh(player);
    }

    private static String button(String command, String label) {
        return "<click:run_command:'" + command + "'><hover:show_text:'눌러서 열기'><#FFD76A>[" + label + "]</hover></click>";
    }
}

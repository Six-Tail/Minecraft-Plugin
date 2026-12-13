package kr.kkori.rpg.ui;

import kr.kkori.rpg.RpgSettings;
import kr.kkori.rpg.Text;
import kr.kkori.rpg.profile.Field;
import kr.kkori.rpg.profile.Profile;
import kr.kkori.rpg.profile.ProfileService;
import kr.kkori.rpg.profile.Progress;
import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 활동할 때 화면 위에 잠깐 나타나는 분야 경험치 바 */
public final class ExpBar {

    private static final long VISIBLE_TICKS = 60;
    private static final Map<Field, BossBar.Color> COLORS = Map.of(
            Field.COMBAT, BossBar.Color.RED, Field.MINING, BossBar.Color.BLUE,
            Field.GATHERING, BossBar.Color.GREEN, Field.CRAFTING, BossBar.Color.YELLOW);

    private record Shown(BossBar bar, BukkitTask hideTask) {
    }

    private final Plugin plugin;
    private final ProfileService profiles;
    private final RpgSettings settings;
    private final Map<UUID, Shown> shown = new HashMap<>();

    public ExpBar(Plugin plugin, ProfileService profiles, RpgSettings settings) {
        this.plugin = plugin;
        this.profiles = profiles;
        this.settings = settings;
    }

    public void show(Player player, Profile profile, Field field, long gainedExp, String gainedMoney) {
        Progress progress = profile.field(field);
        boolean max = profiles.isMaxLevel(profile, field);
        long needed = settings.fieldExpToNext(progress.level());
        var name = Text.of("<" + field.color() + ">%s Lv.%s  <white>%s  <#FFB347>%s  <#FFD76A>%s",
                field.label(), progress.level(),
                max ? "MAX" : "%,d / %,d".formatted(progress.exp(), needed),
                gainedExp > 0 ? "+%,d".formatted(gainedExp) : "", gainedMoney);
        float ratio = max ? 1 : Math.clamp((float) progress.exp() / needed, 0, 1);

        Shown current = shown.remove(player.getUniqueId());
        BossBar bar;
        if (current == null) {
            bar = BossBar.bossBar(name, ratio, COLORS.get(field), BossBar.Overlay.NOTCHED_10);
            player.showBossBar(bar);
        } else {
            current.hideTask().cancel();
            bar = current.bar().name(name).progress(ratio).color(COLORS.get(field));
        }
        BukkitTask hideTask = plugin.getServer().getScheduler()
                .runTaskLater(plugin, () -> hide(player), VISIBLE_TICKS);
        shown.put(player.getUniqueId(), new Shown(bar, hideTask));
    }

    public void hide(Player player) {
        Shown current = shown.remove(player.getUniqueId());
        if (current != null) {
            current.hideTask().cancel();
            player.hideBossBar(current.bar());
        }
    }
}

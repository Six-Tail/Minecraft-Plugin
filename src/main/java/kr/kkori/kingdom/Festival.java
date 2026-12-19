package kr.kkori.kingdom;

import kr.kkori.kingdom.capital.Goal;
import net.kyori.adventure.title.Title;
import net.kyori.adventure.util.Ticks;
import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.plugin.Plugin;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;

/** 건물을 완공하거나 마을이 자랐을 때 하늘에 폭죽을 쏜다. */
public final class Festival implements Listener {

    private static final String TAG = "kkori_festival";
    private static final int ROUNDS = 10;
    private static final int SMALL_ROUNDS = 3;
    private static final int INTERVAL = 12;
    private static final Color[] COLORS = {Color.fromRGB(0xFFD76A), Color.fromRGB(0xFF8A5C), Color.fromRGB(0x6BC7FF),
            Color.fromRGB(0x8FE58A), Color.fromRGB(0xD79BFF), Color.WHITE};

    private final Plugin plugin;

    public Festival(Plugin plugin) {
        this.plugin = plugin;
    }

    /** @param next 다음에 지을 건물. 모두 완공했으면 null */
    public void celebrate(Goal goal, List<String> donors, Goal next) {
        Title title = Title.title(Text.of("<gradient:#FFD76A:#FF8A5C>%s 완공!</gradient>", goal.name()),
                Text.of("<white>%s명이 함께 지었습니다", donors.size()),
                Title.Times.times(Ticks.duration(10), Ticks.duration(80), Ticks.duration(20)));
        plugin.getServer().getOnlinePlayers().forEach(player -> {
            player.showTitle(title);
            player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1, 1);
        });
        Text.broadcast(Text.OK + "<#FFD76A>%s<white> 완공! 함께한 사람: <#FFD76A>%s", goal.name(), String.join(", ", donors));
        if (!goal.reward().isEmpty()) {
            Text.broadcast(Text.INFO + "새로 열림: <#FFD76A>%s", goal.reward());
        }
        if (next == null) {
            Text.broadcast(Text.INFO + "왕국의 모든 건물을 완공했습니다!");
        } else {
            Text.broadcast(Text.INFO + "다음 건물은 <#FFD76A>%s<white>입니다.  /수도", next.name());
        }
        fireworks(ROUNDS, () -> List.copyOf(plugin.getServer().getOnlinePlayers()));
    }

    /** 마을이 자란 것을 축하한다. */
    public void cheer(Supplier<List<Player>> residents) {
        fireworks(SMALL_ROUNDS, residents);
    }

    private void fireworks(int rounds, Supplier<List<Player>> players) {
        for (int round = 0; round < rounds; round++) {
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> players.get().forEach(Festival::launch), 1 + (long) round * INTERVAL);
        }
    }

    private static void launch(Player player) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        Location at = player.getLocation().add(random.nextDouble(-9, 9), 8, random.nextDouble(-9, 9));
        FireworkEffect effect = FireworkEffect.builder()
                .with(random.nextBoolean() ? FireworkEffect.Type.BALL_LARGE : FireworkEffect.Type.STAR)
                .withColor(COLORS[random.nextInt(COLORS.length)], COLORS[random.nextInt(COLORS.length)])
                .withFade(Color.WHITE).flicker(random.nextBoolean()).trail(true).build();
        at.getWorld().spawn(at, Firework.class, firework -> {
            firework.addScoreboardTag(TAG);
            firework.setPersistent(false);
            FireworkMeta meta = firework.getFireworkMeta();
            meta.setPower(1);
            meta.addEffect(effect);
            firework.setFireworkMeta(meta);
        });
    }

    /** 축제의 폭죽에는 아무도 다치지 않는다. */
    @EventHandler
    public void onDamage(EntityDamageByEntityEvent event) {
        if (event.getDamager().getScoreboardTags().contains(TAG)) {
            event.setCancelled(true);
        }
    }
}

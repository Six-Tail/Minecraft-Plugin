package kr.kkori.rpg.ui;

import kr.kkori.rpg.gear.GearItems;
import kr.kkori.rpg.gear.WeaponKind;
import kr.kkori.rpg.skill.Input;
import kr.kkori.rpg.skill.Skill;
import kr.kkori.rpg.skill.SkillBook;
import kr.kkori.rpg.ui.HudLayout.SkillIcon;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** HUD에 들고 있는 무기의 스킬과 남은 대기시간을 보여 준다. 표시가 달라질 때만 HUD를 새로 그린다. */
public final class SkillBar {

    private static final int PERIOD = 2;
    /** 이보다 짧은 대기시간(틱)은 숫자와 소리로 알리지 않는다. */
    private static final int SHORT_COOLDOWN = 40;

    private final GearItems items;
    private final SkillBook book;
    private final Map<UUID, List<SkillIcon>> shown = new HashMap<>();

    public SkillBar(GearItems items, SkillBook book) {
        this.items = items;
        this.book = book;
    }

    public void start(Plugin plugin, StatusView view) {
        plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
            for (Player player : plugin.getServer().getOnlinePlayers()) {
                List<SkillIcon> now = icons(player);
                List<SkillIcon> before = shown.put(player.getUniqueId(), now);
                if (!now.equals(before)) {
                    view.refresh(player);
                    if (before != null && becameReady(before, now)) {
                        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 0.5f, 1.8f);
                    }
                }
            }
            shown.keySet().removeIf(id -> plugin.getServer().getPlayer(id) == null);
        }, PERIOD, PERIOD);
    }

    private static boolean becameReady(List<SkillIcon> before, List<SkillIcon> now) {
        for (int i = 0; i < Math.min(before.size(), now.size()); i++) {
            SkillIcon old = before.get(i);
            SkillIcon current = now.get(i);
            if (old.icon() == current.icon() && !old.time().isEmpty() && current.waiting() == 0) {
                return true;
            }
        }
        return false;
    }

    /** 스킬이 없는 것을 들고 있으면 빈 목록 */
    List<SkillIcon> icons(Player player) {
        WeaponKind weapon = items.kind(player.getInventory().getItemInMainHand());
        if (weapon == null) {
            return List.of();
        }
        return Skill.of(weapon).stream().map(skill -> {
            boolean unlocked = book.isUnlocked(player, skill);
            if (skill.input() == Input.PASSIVE) { // 꺼져 있으면 덮개를 다 씌운다
                boolean on = book.isOn(player, skill);
                return new SkillIcon(skill.ordinal(), unlocked, on ? 0 : 1, "", unlocked && on);
            }
            int remaining = book.remaining(player, skill);
            int cooldown = book.settings().of(skill).cooldownTicks();
            return new SkillIcon(skill.ordinal(), unlocked, remaining == 0 ? 0 : (double) remaining / cooldown,
                    remaining == 0 || cooldown < SHORT_COOLDOWN ? "" : book.remainingText(player, skill), false);
        }).toList();
    }
}

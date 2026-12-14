package kr.kkori.rpg.skill;

import kr.kkori.rpg.Text;
import kr.kkori.rpg.gear.WeaponKind;
import kr.kkori.rpg.profile.Field;
import kr.kkori.rpg.profile.ProfileService;
import kr.kkori.rpg.skill.SkillSettings.Effects;
import net.kyori.adventure.text.Component;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/** 스킬의 조건과 상태. 스킬을 쓰는 쪽과 화면에 보여 주는 쪽이 함께 쓴다. */
public final class SkillBook {

    /** 크리에이티브에서는 시험하기 쉽도록 1초만 기다린다. */
    private static final int CREATIVE_COOLDOWN = 20;

    private final SkillSettings settings;
    private final Cooldowns cooldowns;
    private final ProfileService profiles;
    private final Passives passives;

    public SkillBook(SkillSettings settings, Cooldowns cooldowns, ProfileService profiles, Passives passives) {
        this.settings = settings;
        this.cooldowns = cooldowns;
        this.profiles = profiles;
        this.passives = passives;
    }

    public SkillSettings settings() {
        return settings;
    }

    public boolean isUnlocked(Player player, Skill skill) {
        return profiles.get(player.getUniqueId()).field(Field.COMBAT).level() >= settings.requiredLevel(skill);
    }

    /** 패시브가 켜져 있는지 */
    public boolean isOn(Player player, Skill passive) {
        return passives.isOn(player, passive.weapon());
    }

    /** 남은 대기시간(틱). 쓸 수 있으면 0 */
    public int remaining(Player player, Skill skill) {
        return cooldowns.remaining(player.getUniqueId(), skill);
    }

    /** 남은 대기시간을 초로. 10초 이상이면 정수로 줄인다. 예: 3.2, 42 */
    public String remainingText(Player player, Skill skill) {
        double seconds = Math.ceil(remaining(player, skill) / 2.0) / 10;
        return seconds >= 10 ? String.valueOf((int) Math.ceil(seconds)) : Text.number(seconds);
    }

    void startCooldown(Player player, Skill skill) {
        int ticks = settings.of(skill).cooldownTicks();
        cooldowns.start(player.getUniqueId(), skill,
                player.getGameMode() == GameMode.CREATIVE ? Math.min(ticks, CREATIVE_COOLDOWN) : ticks);
    }

    /** 모든 스킬을 바로 쓸 수 있게 한다. */
    public void clearCooldowns(Player player) {
        cooldowns.clear(player.getUniqueId());
    }

    /** 패시브를 켰을 때의 변화. 예: "공격력 +15%, 받는 피해 +10%" */
    public String effectText(Skill passive) {
        Effects effects = settings.effects(passive);
        List<String> parts = new ArrayList<>();
        add(parts, "공격력", effects.attack(), "%");
        add(parts, "받는 피해", effects.taken(), "%");
        add(parts, "이동 속도", effects.speed(), "%");
        add(parts, "공격 거리", effects.reach(), "칸");
        add(parts, "체력 절반 아래 대상에게", effects.wounded(), "%");
        add(parts, "받은 피해 반사", effects.reflect(), "%");
        return String.join(", ", parts);
    }

    private static void add(List<String> parts, String label, double value, String unit) {
        if (value != 0) {
            parts.add(label + (value > 0 ? " +" : " ") + Text.number(value) + unit);
        }
    }

    /** 무기 설명에 넣는 스킬 안내 */
    public List<Component> lore(WeaponKind weapon) {
        return Skill.of(weapon).stream().map(skill -> Text.item(
                (skill.input().isUltimate() ? "<#FFB347>" : "<#8FA8FF>") + "%s  <white>%s",
                skill.input().label(), skill.label())).toList();
    }
}

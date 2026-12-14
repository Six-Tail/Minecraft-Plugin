package kr.kkori.rpg.skill;

import kr.kkori.rpg.gear.WeaponKind;
import org.bukkit.configuration.ConfigurationSection;

import java.util.EnumMap;
import java.util.Map;

/** config.yml의 skills 부분 */
public final class SkillSettings {

    /**
     * @param cooldownTicks 다시 쓸 수 있을 때까지의 시간 (1초 = 20)
     * @param power         무기 공격력 대비 피해 (%)
     */
    public record Values(int cooldownTicks, double power) {
    }

    /**
     * 패시브를 켰을 때의 변화
     *
     * @param attack 주는 피해 (%)
     * @param taken  받는 피해 (%). 음수면 덜 받는다.
     * @param speed  이동 속도 (%)
     * @param reach  공격 거리 (블록)
     * @param wounded 체력이 절반 아래인 대상에게 주는 추가 피해 (%)
     * @param reflect 받은 피해 중 공격한 대상에게 돌려주는 비율 (%)
     */
    public record Effects(double attack, double taken, double speed, double reach, double wounded, double reflect) {

        static final Effects NONE = new Effects(0, 0, 0, 0, 0, 0);
    }

    private final Map<Skill, Values> values = new EnumMap<>(Skill.class);
    private final Map<Skill, Effects> effects = new EnumMap<>(Skill.class);
    private final Map<Input, Integer> levels = new EnumMap<>(Input.class);
    private final double bowAttack;
    private final double spearMultiplier;

    public SkillSettings(ConfigurationSection config) {
        for (Input input : Input.values()) {
            levels.put(input, Math.max(1, config.getInt("skills.levels." + input.key())));
        }
        for (Skill skill : Skill.values()) {
            String path = "skills." + skill.key() + ".";
            if (skill.input() == Input.PASSIVE) {
                effects.put(skill, new Effects(config.getDouble(path + "attack"), config.getDouble(path + "taken"),
                        config.getDouble(path + "speed"), config.getDouble(path + "reach"),
                        config.getDouble(path + "wounded"), config.getDouble(path + "reflect")));
            }
            values.put(skill, new Values((int) Math.round(Math.max(0, config.getDouble(path + "cooldown")) * 20),
                    Math.max(0, config.getDouble(path + "power"))));
        }
        bowAttack = Math.max(0, config.getDouble("weapons.bow.damage"));
        spearMultiplier = Math.max(0, config.getDouble("weapons.spear.skill-multiplier"));
    }

    public Values of(Skill skill) {
        return values.get(skill);
    }

    public Effects effects(Skill passive) {
        return effects.getOrDefault(passive, Effects.NONE);
    }

    /** 이 스킬을 쓸 수 있는 전투 레벨 */
    public int requiredLevel(Skill skill) {
        return levels.get(skill.input());
    }

    /**
     * 스킬 피해의 기준이 되는 공격력
     *
     * @param attack 플레이어의 공격력
     */
    double baseAttack(WeaponKind weapon, double attack) {
        return switch (weapon) {
            case BOW -> bowAttack;
            case SPEAR -> attack * spearMultiplier;
            default -> attack;
        };
    }
}

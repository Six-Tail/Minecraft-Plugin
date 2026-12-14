package kr.kkori.rpg.skill;

import kr.kkori.rpg.gear.GearItems;
import kr.kkori.rpg.gear.WeaponKind;
import kr.kkori.rpg.skill.SkillSettings.Effects;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 켜고 끄는 패시브와 궁극기가 주는 일시적인 효과. 패시브는 무기마다 따로 기억하고, 그 무기를 들고 있을 때만 적용된다. */
public final class Passives {

    /** 정해진 시간 동안 이어지는 효과 */
    enum Buff {
        /** 연막: 치명타 확률이 오르고 노려지지 않는다. */
        VEIL,
        /** 사냥의 시간: 준 피해만큼 회복한다. */
        HUNT,
        /** 환생: 한 번 죽음을 피한다. */
        REBIRTH
    }

    private static final double VEIL_CRITICAL = 50;
    private static final double HUNT_LIFESTEAL = 15;

    private final GearItems items;
    private final SkillSettings settings;
    private final Map<WeaponKind, NamespacedKey> keys = new EnumMap<>(WeaponKind.class);
    /** 효과가 끝나는 틱 */
    private final Map<Buff, Map<UUID, Integer>> buffs = new EnumMap<>(Buff.class);

    public Passives(Plugin plugin, GearItems items, SkillSettings settings) {
        this.items = items;
        this.settings = settings;
        for (WeaponKind weapon : WeaponKind.values()) {
            keys.put(weapon, new NamespacedKey(plugin, "passive_" + weapon.key()));
        }
        for (Buff buff : Buff.values()) {
            buffs.put(buff, new HashMap<>());
        }
    }

    public boolean isOn(Player player, WeaponKind weapon) {
        return player.getPersistentDataContainer().has(keys.get(weapon));
    }

    /** @return 바뀐 상태 */
    boolean toggle(Player player, WeaponKind weapon) {
        boolean on = !isOn(player, weapon);
        if (on) {
            player.getPersistentDataContainer().set(keys.get(weapon), PersistentDataType.BOOLEAN, true);
        } else {
            player.getPersistentDataContainer().remove(keys.get(weapon));
        }
        return on;
    }

    /** 이 무기를 쓸 때 적용되는 변화. 패시브가 꺼져 있으면 모두 0 */
    private Effects effects(Player player, ItemStack item) {
        WeaponKind weapon = items.kind(item);
        return weapon != null && isOn(player, weapon)
                ? settings.effects(Skill.of(weapon, Input.PASSIVE)) : Effects.NONE;
    }

    private Effects held(Player player) {
        return effects(player, player.getInventory().getItemInMainHand());
    }

    /**
     * 주는 피해 (%)
     *
     * @param weapon 공격에 쓴 무기. 알 수 없으면 null
     */
    public double attack(Player player, ItemStack weapon, Entity target) {
        Effects effects = effects(player, weapon);
        return effects.attack() + (effects.wounded() != 0 && isWounded(target) ? effects.wounded() : 0);
    }

    private static boolean isWounded(Entity target) {
        return target instanceof LivingEntity living && living.getAttribute(Attribute.MAX_HEALTH) != null
                && living.getHealth() < living.getAttribute(Attribute.MAX_HEALTH).getValue() / 2;
    }

    /** 받는 피해 (%) */
    public double taken(Player player) {
        return held(player).taken();
    }

    /** 이동 속도 (%) */
    public double speed(Player player) {
        return held(player).speed();
    }

    /** 공격 거리 (블록) */
    public double reach(Player player) {
        return held(player).reach();
    }

    /** 받은 피해 중 공격한 대상에게 돌려주는 비율 (%) */
    public double reflect(Player player) {
        return held(player).reflect();
    }

    /** 치명타 확률 (%) */
    public double critical(Player player) {
        return has(player, Buff.VEIL) ? VEIL_CRITICAL : 0;
    }

    /** 준 피해 대비 회복 (%) */
    public double lifesteal(Player player) {
        return has(player, Buff.HUNT) ? HUNT_LIFESTEAL : 0;
    }

    /** 불꽃 깃을 켠 주작의 단검을 들고 있으면 불에 다치지 않는다. */
    public boolean isFireproof(Player player) {
        return items.kind(player.getInventory().getItemInMainHand()) == WeaponKind.VERMILION_BIRD
                && isOn(player, WeaponKind.VERMILION_BIRD);
    }

    void give(Player player, Buff buff, int ticks) {
        buffs.get(buff).put(player.getUniqueId(), Bukkit.getCurrentTick() + ticks);
    }

    boolean has(Player player, Buff buff) {
        return buffs.get(buff).getOrDefault(player.getUniqueId(), 0) > Bukkit.getCurrentTick();
    }

    void end(Player player, Buff buff) {
        buffs.get(buff).remove(player.getUniqueId());
    }
}

package kr.kkori.rpg.skill;

import kr.kkori.rpg.gear.GearItems;
import kr.kkori.rpg.gear.WeaponKind;
import kr.kkori.rpg.skill.SkillSettings.Effects;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 켜고 끄는 패시브와 연막의 효과. 패시브는 무기마다 따로 기억하고, 그 무기를 들고 있을 때만 적용된다. */
public final class Passives {

    private static final double VEIL_CRITICAL = 50;

    private final GearItems items;
    private final SkillSettings settings;
    private final Map<WeaponKind, NamespacedKey> keys = new EnumMap<>(WeaponKind.class);
    /** 연막이 끝나는 틱 */
    private final Map<UUID, Integer> veiledUntil = new HashMap<>();

    public Passives(Plugin plugin, GearItems items, SkillSettings settings) {
        this.items = items;
        this.settings = settings;
        for (WeaponKind weapon : WeaponKind.values()) {
            keys.put(weapon, new NamespacedKey(plugin, "passive_" + weapon.key()));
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

    /** 주는 피해 (%) @param weapon 공격에 쓴 무기. 알 수 없으면 null */
    public double attack(Player player, ItemStack weapon) {
        return effects(player, weapon).attack();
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

    /** 치명타 확률 (%) */
    public double critical(Player player) {
        return isVeiled(player) ? VEIL_CRITICAL : 0;
    }

    void veil(Player player, int ticks) {
        veiledUntil.put(player.getUniqueId(), Bukkit.getCurrentTick() + ticks);
    }

    boolean isVeiled(Player player) {
        return veiledUntil.getOrDefault(player.getUniqueId(), 0) > Bukkit.getCurrentTick();
    }
}

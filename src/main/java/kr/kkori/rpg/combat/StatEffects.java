package kr.kkori.rpg.combat;

import kr.kkori.rpg.RpgSettings;
import kr.kkori.rpg.profile.Profile;
import kr.kkori.rpg.profile.Stat;
import kr.kkori.rpg.profile.Talent;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.attribute.AttributeModifier.Operation;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/** 바닐라 속성으로 표현할 수 있는 스탯과 특성을 적용한다. 나머지는 각 리스너가 처리한다. */
public final class StatEffects {

    private final Plugin plugin;
    private final RpgSettings settings;

    public StatEffects(Plugin plugin, RpgSettings settings) {
        this.plugin = plugin;
        this.settings = settings;
    }

    public void apply(Player player, Profile profile) {
        double health = player.getHealth();
        set(player, Attribute.ATTACK_DAMAGE, "stat_strength",
                settings.effect(profile, Stat.STRENGTH) / 100, Operation.ADD_SCALAR);
        set(player, Attribute.MAX_HEALTH, "stat_vitality",
                settings.effect(profile, Stat.VITALITY), Operation.ADD_NUMBER);
        set(player, Attribute.MOVEMENT_SPEED, "stat_agility",
                settings.effect(profile, Stat.AGILITY) / 100, Operation.ADD_SCALAR);
        set(player, Attribute.BLOCK_BREAK_SPEED, "talent_swift_mining",
                settings.effect(profile, Talent.SWIFT_MINING) / 100, Operation.ADD_SCALAR);
        if (!player.isDead()) {
            player.setHealth(Math.min(health, maxHealth(player)));
        }
    }

    public static double maxHealth(Player player) {
        AttributeInstance attribute = player.getAttribute(Attribute.MAX_HEALTH);
        return attribute == null ? 20 : attribute.getValue();
    }

    // 저장되는 modifier를 쓴다. 저장하지 않으면 재접속할 때 체력이 기본 최대치(20)로 깎인다.
    private void set(Player player, Attribute attribute, String name, double amount, Operation operation) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        NamespacedKey key = new NamespacedKey(plugin, name);
        AttributeModifier current = instance.getModifier(key);
        if (current != null && current.getAmount() == amount) {
            return;
        }
        if (current != null) {
            instance.removeModifier(key);
        }
        if (amount > 0) {
            instance.addModifier(new AttributeModifier(key, amount, operation));
        }
    }
}

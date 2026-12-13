package kr.kkori.rpg.indicator;

import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

/** 플레이어가 고른 데미지 스킨. 플레이어 데이터에 함께 저장된다. */
public final class DamageSkins {

    private final NamespacedKey key;

    public DamageSkins(Plugin plugin) {
        this.key = new NamespacedKey(plugin, "damage_skin");
    }

    public DamageSkin get(Player player) {
        String name = player.getPersistentDataContainer().getOrDefault(key, PersistentDataType.STRING, "");
        return DamageSkin.find(name).orElse(DamageSkin.BASIC);
    }

    public void set(Player player, DamageSkin skin) {
        player.getPersistentDataContainer().set(key, PersistentDataType.STRING, skin.key());
    }
}

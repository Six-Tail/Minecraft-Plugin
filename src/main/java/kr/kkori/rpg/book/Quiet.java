package kr.kkori.rpg.book;

import kr.kkori.rpg.party.Parties;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

/** 방해 금지. 켜 두면 파티원이 아닌 사람의 귓속말과 순간이동 요청을 받지 않는다. */
public final class Quiet {

    private final NamespacedKey key;
    private final Parties parties;

    public Quiet(Plugin plugin, Parties parties) {
        this.key = new NamespacedKey(plugin, "quiet");
        this.parties = parties;
    }

    public boolean isOn(Player player) {
        return player.getPersistentDataContainer().has(key);
    }

    public void toggle(Player player) {
        if (isOn(player)) {
            player.getPersistentDataContainer().remove(key);
        } else {
            player.getPersistentDataContainer().set(key, PersistentDataType.BOOLEAN, true);
        }
    }

    /** target이 from의 연락을 막아 두었는지 */
    boolean blocks(Player target, Player from) {
        return isOn(target) && !parties.mates(target).contains(from);
    }
}

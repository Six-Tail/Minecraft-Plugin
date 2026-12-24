package kr.kkori.rpg.book;

import org.bukkit.configuration.ConfigurationSection;

/**
 * 모두 초 단위
 *
 * @param request  요청을 수락할 수 있는 시간
 * @param warmup   수락한 뒤 가만히 서 있어야 하는 시간
 * @param cooldown 다시 이동할 수 있을 때까지의 시간
 * @param combat   싸운 뒤 이동할 수 없는 시간
 */
public record TeleportSettings(int request, int warmup, int cooldown, int combat) {

    public static TeleportSettings from(ConfigurationSection config) {
        String path = "magic-book.teleport.";
        return new TeleportSettings(Math.max(5, config.getInt(path + "request-seconds")),
                Math.max(0, config.getInt(path + "warmup-seconds")), Math.max(0, config.getInt(path + "cooldown-seconds")),
                Math.max(0, config.getInt(path + "combat-seconds")));
    }
}

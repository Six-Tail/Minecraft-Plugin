package kr.kkori.economy.command;

import kr.kkori.economy.EconomyService;
import kr.kkori.economy.Msg;
import kr.kkori.economy.storage.Account;
import net.kyori.adventure.audience.Audience;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

/** 명령어 대상 플레이어 찾기와 이름 자동 완성 */
record Target(UUID id, String name) {

    /** 접속 중 → 계좌 → 서버 캐시 순서로 찾고, 없으면 안내를 보낸다. */
    static Optional<Target> find(Audience sender, EconomyService economy, String name) {
        Optional<Target> target = lookup(economy, name);
        if (target.isEmpty()) {
            Msg.send(sender, Msg.FAIL + "플레이어 '%s'을(를) 찾을 수 없습니다. <#8A8A99>한 번이라도 접속한 플레이어만 조회할 수 있습니다.", name);
        }
        return target;
    }

    private static Optional<Target> lookup(EconomyService economy, String name) {
        Player online = Bukkit.getPlayerExact(name);
        if (online != null) {
            return Optional.of(new Target(online.getUniqueId(), online.getName()));
        }
        Optional<Account> account = economy.findByName(name);
        if (account.isPresent()) {
            return account.map(found -> new Target(found.id(), found.name()));
        }
        OfflinePlayer cached = Bukkit.getOfflinePlayerIfCached(name);
        return cached == null || cached.getName() == null
                ? Optional.empty() : Optional.of(new Target(cached.getUniqueId(), cached.getName()));
    }

    static List<String> completeKnown(EconomyService economy, String input) {
        return complete(economy.ranking().stream().map(Account::name), input);
    }

    static List<String> complete(Stream<String> candidates, String input) {
        String prefix = input.toLowerCase(Locale.ROOT);
        return candidates.filter(name -> name.toLowerCase(Locale.ROOT).startsWith(prefix)).distinct().sorted().toList();
    }

    Optional<Player> online() {
        return Optional.ofNullable(Bukkit.getPlayer(id));
    }
}

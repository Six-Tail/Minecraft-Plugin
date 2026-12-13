package kr.kkori.economy.api;

import java.util.UUID;

/**
 * 다른 플러그인이 사용하는 경제 API. Bukkit 서비스로 등록되며 어느 스레드에서 호출해도 안전하다.
 *
 * <pre>{@code
 * EconomyApi economy = Bukkit.getServicesManager().load(EconomyApi.class);
 * if (economy.withdraw(player.getUniqueId(), 500, "강화 비용").isSuccess()) { ... }
 * }</pre>
 */
public interface EconomyApi {

    /** 계좌가 없으면 시작 잔고를 반환한다. */
    long getBalance(UUID playerId);

    default boolean has(UUID playerId, long amount) {
        return getBalance(playerId) >= amount;
    }

    /** @param reason 거래 기록에 남길 사유 */
    EconomyResult deposit(UUID playerId, long amount, String reason);

    /** @param reason 거래 기록에 남길 사유 */
    EconomyResult withdraw(UUID playerId, long amount, String reason);

    /** 양쪽 잔고를 한 번에 바꾼다. 실패하면 어느 쪽도 바뀌지 않는다. */
    EconomyResult transfer(UUID fromId, UUID toId, long amount, String reason);

    /** 예: 1234567 → "1,234,567원" */
    String format(long amount);
}

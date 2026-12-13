package kr.kkori.rpg;

import kr.kkori.economy.api.EconomyApi;
import kr.kkori.economy.api.EconomyResult;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class FakeEconomy implements EconomyApi {

    private final Map<UUID, Long> balances = new HashMap<>();

    @Override
    public long getBalance(UUID playerId) {
        return balances.getOrDefault(playerId, 0L);
    }

    @Override
    public EconomyResult deposit(UUID playerId, long amount, String reason) {
        balances.merge(playerId, amount, Long::sum);
        return EconomyResult.SUCCESS;
    }

    @Override
    public EconomyResult withdraw(UUID playerId, long amount, String reason) {
        if (!has(playerId, amount)) {
            return EconomyResult.INSUFFICIENT_FUNDS;
        }
        balances.merge(playerId, -amount, Long::sum);
        return EconomyResult.SUCCESS;
    }

    @Override
    public EconomyResult transfer(UUID fromId, UUID toId, long amount, String reason) {
        throw new UnsupportedOperationException();
    }

    @Override
    public String format(long amount) {
        return "%,d원".formatted(amount);
    }
}

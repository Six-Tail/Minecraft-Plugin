package kr.kkori.economy.api;

import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

import java.util.UUID;

/** 잔고가 바뀐 뒤 메인 스레드에서 호출된다. 화면 갱신용이며 취소할 수 없다. */
public final class BalanceChangeEvent extends Event {

    private static final HandlerList HANDLERS = new HandlerList();

    private final UUID playerId;
    private final long balance;

    public BalanceChangeEvent(UUID playerId, long balance) {
        this.playerId = playerId;
        this.balance = balance;
    }

    public UUID getPlayerId() {
        return playerId;
    }

    public long getBalance() {
        return balance;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}

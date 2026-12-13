package kr.kkori.economy.storage;

import java.util.UUID;

public record Account(UUID id, String name, long balance) {

    public Account withBalance(long newBalance) {
        return new Account(id, name, newBalance);
    }

    public Account withName(String newName) {
        return new Account(id, newName, balance);
    }
}

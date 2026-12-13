package kr.kkori.economy.storage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AccountStoreTest {

    private static final Logger LOGGER = Logger.getLogger("test");

    @TempDir
    Path folder;

    @Test
    void keepsLatestBalancesAfterReopening() throws SQLException {
        Path file = folder.resolve("economy.db");
        Account first = new Account(UUID.randomUUID(), "꼬리", 0);
        Account second = new Account(UUID.randomUUID(), "Steve", 9_000_000_000_000_000L);
        try (AccountStore store = new AccountStore(file, LOGGER)) {
            for (int balance = 1; balance <= 500; balance++) {
                store.save(List.of(first.withBalance(balance), second));
            }
        }
        try (AccountStore store = new AccountStore(file, LOGGER)) {
            assertEquals(first.withBalance(500), store.loadAll().get(first.id()));
            assertEquals(second, store.loadAll().get(second.id()));
        }
    }

    @Test
    void refusesToOpenBrokenDatabase() throws Exception {
        Path file = folder.resolve("economy.db");
        Files.writeString(file, "this is not a database".repeat(100));
        assertThrows(SQLException.class, () -> new AccountStore(file, LOGGER));
    }
}

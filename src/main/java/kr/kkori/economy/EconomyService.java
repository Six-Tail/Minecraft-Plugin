package kr.kkori.economy;

import kr.kkori.economy.api.EconomyApi;
import kr.kkori.economy.api.EconomyResult;
import kr.kkori.economy.storage.Account;
import kr.kkori.economy.storage.AccountStore;

import java.sql.SQLException;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.logging.Logger;

/** 잔고의 기준이 되는 메모리 장부. 모든 변경은 여기서 검증한 뒤 저장소로 넘긴다. */
public final class EconomyService implements EconomyApi {

    private static final String UNKNOWN_NAME = "Unknown";

    private final Settings settings;
    private final AccountStore store;
    private final Logger logger;
    private final Consumer<UUID> balanceListener;
    private final Map<UUID, Account> accounts;

    public EconomyService(Settings settings, AccountStore store, Logger logger,
                          Consumer<UUID> balanceListener) throws SQLException {
        this.settings = settings;
        this.store = store;
        this.logger = logger;
        this.balanceListener = balanceListener;
        this.accounts = new HashMap<>(store.loadAll());
    }

    /** 계좌가 없으면 시작 잔고로 만들고, 이름이 바뀌었으면 갱신한다. */
    public synchronized void register(UUID playerId, String name) {
        Account current = accounts.get(playerId);
        if (current == null || !current.name().equals(name)) {
            commit(accountOf(playerId).withName(name));
        }
    }

    @Override
    public synchronized long getBalance(UUID playerId) {
        return accountOf(playerId).balance();
    }

    @Override
    public synchronized EconomyResult deposit(UUID playerId, long amount, String reason) {
        Account account = accountOf(playerId);
        EconomyResult result = checkDeposit(account, amount);
        if (result.isSuccess()) {
            commit(account.withBalance(account.balance() + amount));
            log("입금", playerId, amount, reason);
        }
        return result;
    }

    @Override
    public synchronized EconomyResult withdraw(UUID playerId, long amount, String reason) {
        Account account = accountOf(playerId);
        EconomyResult result = checkWithdraw(account, amount);
        if (result.isSuccess()) {
            commit(account.withBalance(account.balance() - amount));
            log("출금", playerId, amount, reason);
        }
        return result;
    }

    @Override
    public synchronized EconomyResult transfer(UUID fromId, UUID toId, long amount, String reason) {
        if (fromId.equals(toId)) {
            return EconomyResult.SAME_ACCOUNT;
        }
        Account from = accountOf(fromId);
        Account to = accountOf(toId);
        EconomyResult result = checkWithdraw(from, amount);
        if (result.isSuccess()) {
            result = checkDeposit(to, amount);
        }
        if (result.isSuccess()) {
            commit(from.withBalance(from.balance() - amount), to.withBalance(to.balance() + amount));
            log("출금", fromId, amount, reason);
            log("입금", toId, amount, reason);
        }
        return result;
    }

    /** 관리자용. 0도 허용한다. */
    public synchronized EconomyResult setBalance(UUID playerId, long balance, String reason) {
        if (balance < 0) {
            return EconomyResult.INVALID_AMOUNT;
        }
        if (balance > settings.maxBalance()) {
            return EconomyResult.MAX_BALANCE_EXCEEDED;
        }
        commit(accountOf(playerId).withBalance(balance));
        log("설정", playerId, balance, reason);
        return EconomyResult.SUCCESS;
    }

    /** 잔고가 많은 순서 */
    public synchronized List<Account> ranking() {
        return accounts.values().stream()
                .sorted(Comparator.comparingLong(Account::balance).reversed().thenComparing(Account::name))
                .toList();
    }

    public synchronized Optional<Account> findByName(String name) {
        return accounts.values().stream().filter(account -> account.name().equalsIgnoreCase(name)).findFirst();
    }

    @Override
    public String format(long amount) {
        return String.format(Locale.KOREA, "%,d%s", amount, settings.currency());
    }

    private Account accountOf(UUID playerId) {
        Account account = accounts.get(playerId);
        return account != null ? account : new Account(playerId, UNKNOWN_NAME, settings.startingBalance());
    }

    private EconomyResult checkDeposit(Account account, long amount) {
        if (amount < 1) {
            return EconomyResult.INVALID_AMOUNT;
        }
        // 더하지 않고 남은 한도와 비교해 오버플로를 피함
        return amount > settings.maxBalance() - account.balance()
                ? EconomyResult.MAX_BALANCE_EXCEEDED : EconomyResult.SUCCESS;
    }

    private EconomyResult checkWithdraw(Account account, long amount) {
        if (amount < 1) {
            return EconomyResult.INVALID_AMOUNT;
        }
        return amount > account.balance() ? EconomyResult.INSUFFICIENT_FUNDS : EconomyResult.SUCCESS;
    }

    private void commit(Account... changed) {
        for (Account account : changed) {
            accounts.put(account.id(), account);
        }
        store.save(List.of(changed));
        for (Account account : changed) {
            balanceListener.accept(account.id());
        }
    }

    private void log(String type, UUID playerId, long amount, String reason) {
        if (settings.logTransactions()) {
            Account account = accountOf(playerId);
            logger.info("[거래] " + account.name() + " | " + type + " " + format(amount)
                    + " | 잔고 " + format(account.balance()) + " | " + reason);
        }
    }
}

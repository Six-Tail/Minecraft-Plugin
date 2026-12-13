package kr.kkori.economy;

import org.bukkit.configuration.ConfigurationSection;

public record Settings(long startingBalance, String currency, long minTransaction, long maxTransaction,
                       long maxBalance, boolean logTransactions) {

    /** double로도 오차 없이 표현되는 범위 안의 절대 한도 */
    public static final long HARD_LIMIT = 9_000_000_000_000_000L;

    public static Settings from(ConfigurationSection config) {
        long maxBalance = limitOrHardLimit(config.getLong("max-balance"));
        return new Settings(
                Math.clamp(config.getLong("starting-balance"), 0, maxBalance),
                config.getString("currency-name", "원"),
                Math.max(1, config.getLong("min-transaction")),
                limitOrHardLimit(config.getLong("max-transaction")),
                maxBalance,
                config.getBoolean("log-transactions"));
    }

    private static long limitOrHardLimit(long value) {
        return value <= 0 ? HARD_LIMIT : Math.min(value, HARD_LIMIT);
    }
}

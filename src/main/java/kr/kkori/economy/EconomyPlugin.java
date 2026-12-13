package kr.kkori.economy;

import kr.kkori.economy.api.BalanceChangeEvent;
import kr.kkori.economy.api.EconomyApi;
import kr.kkori.economy.command.BalanceCommand;
import kr.kkori.economy.command.CheckCommands;
import kr.kkori.economy.command.EcoCommand;
import kr.kkori.economy.command.PayCommand;
import kr.kkori.economy.storage.AccountStore;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandExecutor;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.nio.file.Files;
import java.sql.SQLException;
import java.util.Objects;
import java.util.UUID;
import java.util.logging.Level;

public class EconomyPlugin extends JavaPlugin {

    private AccountStore store;
    private EconomyService economy;
    private Sidebar sidebar;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        Settings settings = Settings.from(getConfig());
        sidebar = new Sidebar(getConfig());
        try {
            Files.createDirectories(getDataPath());
            store = new AccountStore(getDataPath().resolve("economy.db"), getLogger());
            economy = new EconomyService(settings, store, getLogger(), this::onBalanceChanged);
        } catch (IOException | SQLException e) {
            // 빈 잔고로 켜지면 기존 데이터를 덮어쓸 수 있으므로 플러그인을 끈다
            getLogger().log(Level.SEVERE, "잔고 데이터를 열 수 없어 플러그인을 종료합니다.", e);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        Checks checks = new Checks(this, economy, new CashDesigns(getConfig()), getConfig().getBoolean("cash-models"));
        getServer().getPluginManager().registerEvents(new PlayerListener(economy, checks, sidebar), this);
        getServer().getServicesManager().register(EconomyApi.class, economy, this, ServicePriority.Normal);

        CheckCommands checkCommands = new CheckCommands(economy, checks, settings);
        register("bal", new BalanceCommand(economy));
        register("pay", new PayCommand(economy, settings));
        register("withdraw", checkCommands);
        register("deposit", checkCommands);
        register("eco", new EcoCommand(economy, settings));
    }

    @Override
    public void onDisable() {
        if (sidebar != null) {
            getServer().getOnlinePlayers().forEach(sidebar::remove);
        }
        if (store != null) {
            store.close();
        }
    }

    private void register(String name, CommandExecutor executor) {
        Objects.requireNonNull(getCommand(name), name).setExecutor(executor);
    }

    /** API는 다른 스레드에서도 호출될 수 있으므로 알림만 메인 스레드로 넘긴다. */
    private void onBalanceChanged(UUID playerId) {
        if (Bukkit.isPrimaryThread()) {
            announceBalance(playerId);
        } else if (isEnabled()) {
            getServer().getScheduler().runTask(this, () -> announceBalance(playerId));
        }
    }

    private void announceBalance(UUID playerId) {
        long balance = economy.getBalance(playerId);
        sidebar.update(playerId, economy.format(balance));
        new BalanceChangeEvent(playerId, balance).callEvent();
    }
}

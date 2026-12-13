package kr.kkori.rpg;

import kr.kkori.economy.api.EconomyApi;
import kr.kkori.rpg.combat.CombatListener;
import kr.kkori.rpg.combat.Rewards;
import kr.kkori.rpg.combat.StatEffects;
import kr.kkori.rpg.command.AdminCommand;
import kr.kkori.rpg.command.StatCommand;
import kr.kkori.rpg.profile.ProfileService;
import kr.kkori.rpg.profile.ProfileStore;
import kr.kkori.rpg.ui.ExpBar;
import kr.kkori.rpg.ui.ResourcePackHost;
import kr.kkori.rpg.ui.Sidebar;
import kr.kkori.rpg.ui.StatMenu;
import org.bukkit.command.CommandExecutor;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.sql.SQLException;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;

public class RpgPlugin extends JavaPlugin {

    private ProfileStore store;
    private Sidebar sidebar;
    private ExpBar expBar;
    private ResourcePackHost resourcePack;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        EconomyApi economy = getServer().getServicesManager().load(EconomyApi.class);
        if (economy == null) {
            getLogger().severe("Economy 플러그인의 API를 찾을 수 없어 플러그인을 종료합니다.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        RpgSettings settings = RpgSettings.from(getConfig());
        ProfileService profiles;
        try {
            Files.createDirectories(getDataPath());
            store = new ProfileStore(getDataPath().resolve("rpg.db"), getLogger());
            profiles = new ProfileService(settings, store);
        } catch (IOException | SQLException e) {
            // 빈 프로필로 켜지면 기존 데이터를 덮어쓸 수 있으므로 플러그인을 끈다
            getLogger().log(Level.SEVERE, "프로필 데이터를 열 수 없어 플러그인을 종료합니다.", e);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        StatEffects effects = new StatEffects(this, settings);
        sidebar = new Sidebar(getConfig(), profiles, settings, economy);
        expBar = new ExpBar(this, profiles, settings);
        Growth growth = new Growth(profiles, effects, sidebar, expBar);
        StatMenu menu = new StatMenu(profiles, settings, growth);

        listen(menu);
        listen(new CombatListener(profiles, settings, () -> ThreadLocalRandom.current().nextDouble()));
        listen(new PlayerListener(profiles, effects, growth, new Rewards(getConfig(), getLogger()),
                economy, sidebar, expBar));
        startResourcePack();
        register("스탯", new StatCommand(menu));
        register("rpg", new AdminCommand(growth));
    }

    @Override
    public void onDisable() {
        getServer().getOnlinePlayers().forEach(player -> {
            if (expBar != null) {
                expBar.hide(player);
            }
            if (sidebar != null) {
                sidebar.remove(player);
            }
        });
        if (resourcePack != null) {
            resourcePack.close();
        }
        if (store != null) {
            store.close();
        }
    }

    private void startResourcePack() {
        ConfigurationSection config = getConfig().getConfigurationSection("resource-pack");
        if (config == null || !config.getBoolean("enabled")) {
            return;
        }
        try (InputStream pack = getResource("resourcepack.zip")) {
            resourcePack = new ResourcePackHost(Objects.requireNonNull(pack).readAllBytes(), config);
            listen(resourcePack);
        } catch (IOException e) {
            getLogger().log(Level.SEVERE, "리소스팩 서버를 열 수 없습니다. 포트 " + config.getInt("port")
                    + "을(를) 다른 프로그램이 쓰고 있는지 확인하세요.", e);
        }
    }

    private void listen(Listener listener) {
        getServer().getPluginManager().registerEvents(listener, this);
    }

    private void register(String name, CommandExecutor executor) {
        Objects.requireNonNull(getCommand(name), name).setExecutor(executor);
    }
}

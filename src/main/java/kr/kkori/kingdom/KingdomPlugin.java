package kr.kkori.kingdom;

import kr.kkori.kingdom.capital.Capital;
import kr.kkori.kingdom.capital.CapitalService;
import kr.kkori.kingdom.capital.Goals;
import kr.kkori.kingdom.command.AdminCommand;
import kr.kkori.kingdom.command.CapitalCommand;
import kr.kkori.kingdom.command.VillageCommand;
import kr.kkori.kingdom.ui.CapitalMenu;
import kr.kkori.kingdom.ui.Menu;
import kr.kkori.kingdom.ui.VillageMenu;
import kr.kkori.kingdom.village.Stages;
import kr.kkori.kingdom.village.TownyTowns;
import kr.kkori.kingdom.village.VillageService;
import kr.kkori.kingdom.village.Villages;
import org.bukkit.command.CommandExecutor;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;
import java.util.logging.Level;

public class KingdomPlugin extends JavaPlugin {

    private final List<SaveFile> files = new ArrayList<>();
    private CapitalService service;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        Path capitalPath = getDataPath().resolve("capital.yml");
        Path villagePath = getDataPath().resolve("villages.yml");
        Capital capital;
        Villages villages;
        try {
            double scale = scale();
            capital = new Capital(Goals.read(getConfig(), scale));
            villages = new Villages(Stages.read(getConfig(), scale));
            SaveFile.read(capitalPath, capital::load);
            SaveFile.read(villagePath, villages::load);
        } catch (IllegalArgumentException e) {
            stop("config.yml이 잘못되어 플러그인을 종료합니다. " + e.getMessage(), null);
            return;
        } catch (IOException e) {
            // 빈 상태로 켜지면 모은 재료의 기록을 덮어쓰므로 플러그인을 끈다
            stop("진행 상황을 읽을 수 없어 플러그인을 종료합니다.", e);
            return;
        }
        Festival festival = new Festival(this);
        listen(festival);
        listen(new Menu.ClickListener(this));
        service = new CapitalService(this, capital, file(capitalPath, capital::saveText), festival, () -> Menu.refreshAll(CapitalMenu.class));
        VillageService villageService = startVillages(villages, villagePath, festival);
        if (getConfig().getBoolean("join-message")) {
            listen(new WelcomeListener(capital, villageService));
        }
        register("수도", new CapitalCommand(service));
        register("마을", new VillageCommand(villageService));
        register("왕국관리", new AdminCommand(service));
    }

    private double scale() {
        double scale = getConfig().getDouble("amount-scale", 1);
        if (!(scale > 0)) {
            throw new IllegalArgumentException("amount-scale은 0보다 커야 합니다.");
        }
        return scale;
    }

    /** @return Towny가 없으면 null */
    private VillageService startVillages(Villages villages, Path path, Festival festival) {
        if (!getServer().getPluginManager().isPluginEnabled("Towny")) {
            getLogger().warning("Towny 플러그인이 없어 마을 기능을 켜지 않습니다.");
            return null;
        }
        TownyTowns towns = new TownyTowns(this);
        VillageService villageService = new VillageService(villages, towns, file(path, villages::saveText), festival,
                () -> Menu.refreshAll(VillageMenu.class));
        towns.tell(villageService);
        listen(towns);
        villageService.syncClaims();
        return villageService;
    }

    private SaveFile file(Path path, Supplier<String> content) {
        SaveFile file = new SaveFile(this, path, content);
        files.add(file);
        return file;
    }

    private void stop(String reason, Exception cause) {
        getLogger().log(Level.SEVERE, reason, cause);
        getServer().getPluginManager().disablePlugin(this);
    }

    @Override
    public void onDisable() {
        files.forEach(SaveFile::close);
    }

    public CapitalService service() {
        return service;
    }

    private void listen(Listener listener) {
        getServer().getPluginManager().registerEvents(listener, this);
    }

    private void register(String name, CommandExecutor executor) {
        Objects.requireNonNull(getCommand(name), name).setExecutor(executor);
    }
}

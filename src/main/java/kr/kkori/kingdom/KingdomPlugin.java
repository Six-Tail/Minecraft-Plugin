package kr.kkori.kingdom;

import kr.kkori.kingdom.capital.Capital;
import kr.kkori.kingdom.capital.CapitalArea;
import kr.kkori.kingdom.capital.CapitalService;
import kr.kkori.kingdom.capital.Goals;
import kr.kkori.kingdom.capital.TownyCapital;
import kr.kkori.kingdom.command.AdminCommand;
import kr.kkori.kingdom.command.CapitalCommand;
import kr.kkori.kingdom.command.MarketCommand;
import kr.kkori.kingdom.command.TravelCommands;
import kr.kkori.kingdom.command.VillageCommand;
import kr.kkori.kingdom.market.Market;
import kr.kkori.kingdom.market.MarketService;
import kr.kkori.kingdom.market.Stalls;
import kr.kkori.kingdom.travel.Places;
import kr.kkori.kingdom.travel.ResourceWorld;
import kr.kkori.kingdom.travel.Travel;
import kr.kkori.kingdom.ui.CapitalMenu;
import kr.kkori.kingdom.ui.MarketMenu;
import kr.kkori.kingdom.ui.Menu;
import kr.kkori.kingdom.ui.OfferMenu;
import kr.kkori.kingdom.ui.ShopMenu;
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
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;
import java.util.logging.Level;

public class KingdomPlugin extends JavaPlugin {

    private final List<SaveFile> files = new ArrayList<>();
    private CapitalService service;
    private Stalls stalls;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        Path capitalPath = getDataPath().resolve("capital.yml");
        Path villagePath = getDataPath().resolve("villages.yml");
        Path placesPath = getDataPath().resolve("places.yml");
        Path marketPath = getDataPath().resolve("market.yml");
        Places places = new Places();
        Market market = new Market();
        Capital capital;
        Villages villages;
        LocalTime restartTime;
        try {
            restartTime = DailyRestart.parse(getConfig().getString("restart-time"));
            double scale = scale();
            capital = new Capital(Goals.read(getConfig(), scale));
            villages = new Villages(Stages.read(getConfig(), scale));
            SaveFile.read(capitalPath, capital::load);
            SaveFile.read(villagePath, villages::load);
            SaveFile.read(placesPath, places::load);
            MarketService.prices(getConfig());
            SaveFile.read(marketPath, market::load);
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
        boolean towny = getServer().getPluginManager().isPluginEnabled("Towny");
        if (!towny) {
            getLogger().warning("Towny 플러그인이 없어 마을 기능을 켜지 않고 수도의 땅도 보호하지 않습니다.");
        }
        SaveFile placesFile = file(placesPath, places::saveText);
        CapitalArea area = new CapitalArea(this, getConfig(), capital, places, placesFile, towny ? new TownyCapital() : null);
        area.sync();
        service = new CapitalService(this, capital, file(capitalPath, capital::saveText), festival, () -> {
            area.sync();
            Menu.refreshAll(CapitalMenu.class);
        });
        VillageService villageService = towny ? startVillages(villages, villagePath, places, festival) : null;
        if (getConfig().getBoolean("join-message")) {
            listen(new WelcomeListener(capital, villageService));
        }
        Travel travel = new Travel(this, getConfig(), capital, places, startResource(places, placesFile, villageService));
        TravelCommands travelCommands = new TravelCommands(travel);
        register("수도", new CapitalCommand(service, travel, area));
        register("집", travelCommands);
        register("자원", travelCommands);
        register("마을", new VillageCommand(villageService));
        MarketService marketService = towny ? new MarketService(this, getConfig(), market, villageService, area, capital,
                file(marketPath, market::saveText), KingdomPlugin::refreshShops) : null;
        if (marketService != null) {
            villageService.whenDeleted(marketService::villageDeleted);
            stalls = new Stalls(this, marketService, (player, town) -> new ShopMenu(player, marketService, town).open());
            stalls.start();
            listen(stalls);
        }
        register("시장", new MarketCommand(marketService));
        register("왕국관리", new AdminCommand(service, travel, area, stalls));
        if (restartTime != null) {
            DailyRestart.start(this, restartTime);
        }
    }

    private static void refreshShops() {
        Menu.refreshAll(MarketMenu.class);
        Menu.refreshAll(ShopMenu.class);
        Menu.refreshAll(OfferMenu.class);
    }

    private double scale() {
        double scale = getConfig().getDouble("amount-scale", 1);
        if (!(scale > 0)) {
            throw new IllegalArgumentException("amount-scale은 0보다 커야 합니다.");
        }
        return scale;
    }

    private VillageService startVillages(Villages villages, Path path, Places places, Festival festival) {
        TownyTowns towns = new TownyTowns(this, places::capitalTown);
        VillageService villageService = new VillageService(villages, towns, file(path, villages::saveText), festival,
                () -> Menu.refreshAll(VillageMenu.class));
        towns.tell(villageService);
        listen(towns);
        villageService.syncClaims();
        return villageService;
    }

    /** @return 자원 월드를 껐으면 null */
    private ResourceWorld startResource(Places places, SaveFile file, VillageService villageService) {
        if (!getConfig().getBoolean("resource-world.enabled")) {
            return null;
        }
        ResourceWorld resource = new ResourceWorld(this, getConfig(), places, file, world -> {
            if (villageService != null) {
                villageService.towns().forbidClaims(world);
            }
        });
        resource.start();
        listen(resource);
        return resource;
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
        if (stalls != null) {
            stalls.removeAll();
        }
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

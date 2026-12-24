package kr.kkori.rpg;

import kr.kkori.economy.api.EconomyApi;
import kr.kkori.rpg.activity.ActivityExp;
import kr.kkori.rpg.activity.CraftListener;
import kr.kkori.rpg.activity.GatherListener;
import kr.kkori.rpg.activity.PlacedBlocks;
import kr.kkori.rpg.book.BookCommand;
import kr.kkori.rpg.book.BookListener;
import kr.kkori.rpg.book.BookTools;
import kr.kkori.rpg.book.MagicBook;
import kr.kkori.rpg.book.Quiet;
import kr.kkori.rpg.book.TeleportSettings;
import kr.kkori.rpg.book.Teleports;
import kr.kkori.rpg.book.WhisperDialog;
import kr.kkori.rpg.book.Whispers;
import kr.kkori.rpg.book.WorldMap;
import kr.kkori.rpg.combat.CombatListener;
import kr.kkori.rpg.combat.Rewards;
import kr.kkori.rpg.combat.StatEffects;
import kr.kkori.rpg.command.AdminCommand;
import kr.kkori.rpg.command.MenuCommands;
import kr.kkori.rpg.gear.GearBonuses;
import kr.kkori.rpg.gear.GearDrops;
import kr.kkori.rpg.gear.GearItems;
import kr.kkori.rpg.gear.GearListener;
import kr.kkori.rpg.gear.GearSettings;
import kr.kkori.rpg.gear.Smith;
import kr.kkori.rpg.gear.SculptedHelmets;
import kr.kkori.rpg.gear.WeaponRecipes;
import kr.kkori.rpg.indicator.DamageNumbers;
import kr.kkori.rpg.indicator.DamageSkins;
import kr.kkori.rpg.indicator.HealthBars;
import kr.kkori.rpg.mob.MobLevelListener;
import kr.kkori.rpg.mob.MobLevels;
import kr.kkori.rpg.party.Parties;
import kr.kkori.rpg.party.PartyCommand;
import kr.kkori.rpg.party.PartyListener;
import kr.kkori.rpg.party.PartySettings;
import kr.kkori.rpg.profile.ProfileService;
import kr.kkori.rpg.profile.ProfileStore;
import kr.kkori.rpg.reset.ResetScroll;
import kr.kkori.rpg.reset.ScrollKind;
import kr.kkori.rpg.skill.Cooldowns;
import kr.kkori.rpg.skill.Passives;
import kr.kkori.rpg.skill.SkillBook;
import kr.kkori.rpg.skill.SkillCaster;
import kr.kkori.rpg.skill.SkillListener;
import kr.kkori.rpg.skill.SkillSettings;
import kr.kkori.rpg.skill.Visuals;
import kr.kkori.rpg.skill.WeaponAura;
import kr.kkori.rpg.training.TrainingBots;
import kr.kkori.rpg.ui.BookMenu;
import kr.kkori.rpg.ui.ExpBar;
import kr.kkori.rpg.ui.Glyphs;
import kr.kkori.rpg.ui.Hud;
import kr.kkori.rpg.ui.Menu;
import kr.kkori.rpg.ui.MenuContext;
import kr.kkori.rpg.ui.MenuMasks;
import kr.kkori.rpg.ui.ResourcePackHost;
import kr.kkori.rpg.ui.Sidebar;
import kr.kkori.rpg.ui.SkillBar;
import kr.kkori.rpg.ui.StatusView;
import org.bukkit.command.CommandExecutor;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.sql.SQLException;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import java.util.logging.Level;

public class RpgPlugin extends JavaPlugin {

    /** 바닐라의 하트와 배고픔을 가리는 투명한 그림들 */
    private static final String HIDDEN_VITALS = "assets/minecraft/textures/gui/sprites/hud/";

    private ProfileStore store;
    private ProfileService profiles;
    private StatusView statusView;
    private ExpBar expBar;
    private ResourcePackHost resourcePack;
    private DamageNumbers damageNumbers;
    private HealthBars healthBars;
    private Visuals visuals;
    private TrainingBots bots;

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

        startResourcePack();
        GearSettings gearSettings = new GearSettings(getConfig(), getLogger());
        GearItems gearItems = new GearItems(this, gearSettings, resourcePack != null);
        GearBonuses gear = new GearBonuses(gearItems, gearSettings, profiles);
        SkillSettings skillSettings = new SkillSettings(getConfig());
        Passives passives = new Passives(this, gearItems, skillSettings);
        StatEffects effects = new StatEffects(this, settings, gear, passives);
        Cooldowns cooldowns = new Cooldowns(getServer()::getCurrentTick);
        SkillBook skillBook = new SkillBook(skillSettings, cooldowns, profiles, passives);
        gearItems.setSkillLore(skillBook::lore);
        SkillBar skillBar = new SkillBar(gearItems, skillBook);
        Parties parties = new Parties(PartySettings.from(getConfig()), System::currentTimeMillis);
        statusView = createStatusView(profiles, settings, economy, skillBar, parties);
        skillBar.start(this, statusView);
        expBar = new ExpBar(this, profiles, settings);
        Growth growth = new Growth(profiles, effects, statusView, expBar);
        Chance chance = new Chance(() -> ThreadLocalRandom.current().nextDouble());
        ActivityExp activity = new ActivityExp(getConfig(), getLogger());
        PlacedBlocks placed = new PlacedBlocks(this, activity);
        MobLevels mobLevels = new MobLevels(this, getConfig(), chance);
        Rewards rewards = new Rewards(getConfig(), mobLevels, getLogger());
        GearDrops gearDrops = new GearDrops(gearItems, gearSettings, rewards, chance, parties);

        listen(new Menu.ClickListener(this));
        listen(placed);
        CombatListener combat = new CombatListener(profiles, settings, gear, passives, chance);
        DamageSkins skins = new DamageSkins(this);
        listen(combat);
        startIndicators(combat, skins, mobLevels);
        startMobLevels(mobLevels);
        visuals = new Visuals(this, statusView::setVisible);
        listen(visuals.cinema());
        listen(visuals.stun());
        SkillCaster caster = new SkillCaster(this, skillBook, passives, profiles, effects, combat, visuals, parties);
        SkillListener skillListener = new SkillListener(this, caster, passives, gearItems);
        listen(skillListener);
        skillListener.watchSpears();
        listen(new WeaponRecipes(this, gearItems));
        new WeaponAura(gearItems).start(this);
        listen(new GatherListener(this, profiles, settings, activity, placed, growth, chance));
        listen(new CraftListener(profiles, settings, activity, growth, chance));
        listen(new PlayerListener(profiles, effects, growth, rewards, gear, parties,
                economy, statusView, expBar));
        listen(gearDrops);
        listen(new GearListener(gearItems, gear, effects, profiles));
        listen(new SculptedHelmets(resourcePack != null));
        MenuContext menuContext = menuContext(settings, growth);
        MenuCommands menus = new MenuCommands(menuContext, skins,
                new Smith(gearItems, gearSettings, economy, chance), skillBook, visuals.cinema());
        register("스탯", menus);
        register("특성", menus);
        register("데미지스킨", menus);
        register("강화", menus);
        register("스킬", menus);
        listen(new PartyListener(parties));
        PartyCommand partyCommand = new PartyCommand(parties, profiles);
        register("파티", partyCommand);
        register("파티채팅", partyCommand);
        startMagicBook(menuContext, parties, mobLevels);
        Map<ScrollKind, ResetScroll> scrolls = new EnumMap<>(ScrollKind.class);
        for (ScrollKind kind : ScrollKind.values()) {
            ResetScroll scroll = new ResetScroll(kind, this, getConfig(), resourcePack != null, growth, profiles, rewards, chance);
            scroll.addRecipe();
            listen(scroll);
            scrolls.put(kind, scroll);
        }
        bots = new TrainingBots(this);
        bots.start();
        listen(bots);
        register("rpg", new AdminCommand(growth, gearDrops, skillBook, bots, scrolls));
    }

    @Override
    public void onDisable() {
        getServer().getOnlinePlayers().forEach(player -> {
            if (expBar != null) {
                expBar.hide(player);
            }
            if (statusView != null) {
                statusView.remove(player);
            }
        });
        if (damageNumbers != null) {
            damageNumbers.removeAll();
        }
        if (healthBars != null) {
            healthBars.removeAll();
        }
        if (visuals != null) {
            visuals.removeAll();
        }
        if (bots != null) {
            bots.removeAll();
        }
        if (resourcePack != null) {
            resourcePack.close();
        }
        if (store != null) {
            store.close();
        }
    }

    public ProfileService profiles() {
        return profiles;
    }

    /** 숫자와 체력바는 리소스팩의 그림으로 그리므로 리소스팩이 있을 때만 켠다. */
    private void startIndicators(CombatListener combat, DamageSkins skins, MobLevels mobLevels) {
        if (resourcePack == null) {
            return;
        }
        if (getConfig().getBoolean("damage-numbers.enabled")) {
            damageNumbers = new DamageNumbers(this, skins, combat, getConfig().getBoolean("damage-numbers.visible-to-all"));
            listen(damageNumbers);
        }
        if (getConfig().getBoolean("health-bars.enabled")) {
            healthBars = new HealthBars(this, mobLevels, getConfig().getInt("health-bars.seconds"),
                    getConfig().getInt("health-bars.look-distance"));
            healthBars.start();
            listen(healthBars);
        }
    }

    private void startMobLevels(MobLevels mobLevels) {
        if (mobLevels.isEnabled()) {
            MobLevelListener listener = new MobLevelListener(this, mobLevels);
            listen(listener);
            listener.applyToLoaded();
        }
    }

    private void startMagicBook(MenuContext menuContext, Parties parties, MobLevels mobLevels) {
        MagicBook book = new MagicBook(this, resourcePack != null);
        Quiet quiet = new Quiet(this, parties);
        Whispers whispers = new Whispers(quiet);
        Teleports teleports = new Teleports(this, TeleportSettings.from(getConfig()), quiet, System::currentTimeMillis);
        WorldMap map = new WorldMap(this, book, parties, mobLevels);
        BookTools tools = new BookTools(map, whispers, new WhisperDialog(this, whispers), teleports, quiet, parties);
        Consumer<Player> menu = player -> new BookMenu(player, menuContext, tools).open();
        BookListener listener = new BookListener(this, book, menu, getConfig().getBoolean("magic-book.give-on-join"));
        listener.addRecipe();
        listen(listener);
        listen(teleports);
        map.start();
        BookCommand command = new BookCommand(tools, menu);
        register("마법책", command);
        register("귓속말", command);
        register("답장", command);
        register("순간이동", command);
    }

    private MenuContext menuContext(RpgSettings settings, Growth growth) {
        if (resourcePack != null) {
            try {
                return new MenuContext(profiles, settings, growth, new MenuMasks(), new Glyphs());
            } catch (IOException e) {
                getLogger().log(Level.WARNING, "메뉴 이미지를 불러올 수 없어 기본 모양으로 표시합니다.", e);
            }
        }
        return new MenuContext(profiles, settings, growth, null, null);
    }

    private StatusView createStatusView(ProfileService profiles, RpgSettings settings, EconomyApi economy, SkillBar skillBar,
                                        Parties parties) {
        if (resourcePack != null && getConfig().getBoolean("hud.enabled")) {
            try {
                Hud hud = new Hud(this, new Glyphs(), profiles, settings, economy, skillBar, parties);
                hud.start(this);
                listen(hud);
                return hud;
            } catch (IOException e) {
                getLogger().log(Level.WARNING, "HUD를 불러올 수 없어 사이드바를 대신 씁니다.", e);
            }
        }
        return new Sidebar(getConfig(), profiles, settings, economy);
    }

    private void startResourcePack() {
        ConfigurationSection config = getConfig().getConfigurationSection("resource-pack");
        if (config == null || !config.getBoolean("enabled")) {
            return;
        }
        try (InputStream pack = getResource("resourcepack.zip")) {
            byte[] content = Objects.requireNonNull(pack).readAllBytes();
            if (!getConfig().getBoolean("hud.enabled")) { // 숫자로 보여 줄 HUD가 없으면 하트와 배고픔을 가리지 않는다
                content = ResourcePackHost.without(content, HIDDEN_VITALS);
            }
            resourcePack = new ResourcePackHost(content, config);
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

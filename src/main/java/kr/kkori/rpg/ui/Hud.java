package kr.kkori.rpg.ui;

import kr.kkori.economy.api.EconomyApi;
import kr.kkori.rpg.RpgSettings;
import kr.kkori.rpg.combat.StatEffects;
import kr.kkori.rpg.party.Parties;
import kr.kkori.rpg.profile.Field;
import kr.kkori.rpg.profile.Profile;
import kr.kkori.rpg.profile.ProfileService;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.object.ObjectContents;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.io.IOException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * 화면 왼쪽 위의 얼굴, 레벨, 경험치, 소지금. 투명한 보스바의 제목으로 보내고 리소스팩의 셰이더
 * (shaders/core/text.vsh)가 글자 색을 보고 위치를 옮긴다. 웅크린 채 손 바꾸기(F)를 누르면 오른쪽 가운데로 간다.
 * 파티원은 스킬 아이콘 아래에 표시한다. 핫바 위의 체력과 배고픔도 같은 제목에 싣는다. 바닐라의 하트와 배고픔 그림은 리소스팩에서 투명하게 바꿔 두었다.
 */
public final class Hud implements StatusView, Listener {

    /** 색 값은 셰이더와 반드시 같아야 한다. */
    private enum Place {
        LEFT(0xFEFFFE, 0xFFD769, 0xFDFFFE),
        RIGHT(0xFEFEFF, 0xFFD76B, 0xFDFEFF),
        /** 핫바 위. 얼굴은 쓰지 않는다. */
        BOTTOM(0xFFFEFE, 0xFFD76D, 0xFDFEFE);

        private final TextColor white;
        private final TextColor gold;
        private final TextColor face;

        Place(int white, int gold, int face) {
            this.white = TextColor.color(white);
            this.gold = TextColor.color(gold);
            this.face = TextColor.color(face);
        }

        private TextColor color(Glyphs.Paint paint) {
            return switch (paint) {
                case WHITE -> white;
                case GOLD -> gold;
                case FACE -> face;
            };
        }
    }

    private static final long HUNDRED_MILLION = 100_000_000L;
    private static final int PERIOD = 2;
    /** 하트가 여러 줄이면 방어력이 그만큼 위로 밀려나므로, 클라이언트에는 늘 하트 한 줄로 알린다. */
    private static final double HEALTH_SCALE = 20;

    private final NamespacedKey rightSideKey;
    private final HudLayout layout;
    private final VitalsLayout vitalsLayout;
    private final PartyLayout partyLayout;
    private final Parties parties;
    private final ProfileService profiles;
    private final RpgSettings settings;
    private final EconomyApi economy;
    private final SkillBar skillBar;
    private final Map<UUID, BossBar> bars = new HashMap<>();
    /** 지금 화면에 나온 체력과 배고픔 */
    private final Map<UUID, Vitals> shownVitals = new HashMap<>();
    /** 지금 화면에 나온 파티원 */
    private final Map<UUID, List<PartyLayout.Member>> shownParties = new HashMap<>();

    public Hud(Plugin plugin, Glyphs glyphs, ProfileService profiles, RpgSettings settings, EconomyApi economy,
               SkillBar skillBar, Parties parties) throws IOException {
        this.rightSideKey = new NamespacedKey(plugin, "hud_right");
        this.layout = new HudLayout(glyphs);
        this.vitalsLayout = new VitalsLayout();
        this.partyLayout = new PartyLayout(glyphs);
        this.parties = parties;
        this.profiles = profiles;
        this.settings = settings;
        this.economy = economy;
        this.skillBar = skillBar;
    }

    /** 체력과 배고픔, 파티원의 상태가 달라질 때마다 새로 그린다. */
    public void start(Plugin plugin) {
        plugin.getServer().getScheduler().runTaskTimer(plugin, () -> bars.keySet().forEach(id -> {
            Player player = plugin.getServer().getPlayer(id);
            if (player != null && !(Objects.equals(Vitals.of(player), shownVitals.get(id))
                    && members(player).equals(shownParties.get(id)))) {
                refresh(player);
            }
        }), PERIOD, PERIOD);
    }

    /** 리소스팩이 적용되기 전에는 깨진 글자로 보이므로 {@link #onPackLoaded}에서 표시한다. */
    @Override
    public void show(Player player) {
    }

    @EventHandler
    public void onPackLoaded(PlayerResourcePackStatusEvent event) {
        Player player = event.getPlayer();
        if (event.getStatus() == PlayerResourcePackStatusEvent.Status.SUCCESSFULLY_LOADED
                && !bars.containsKey(player.getUniqueId())) {
            // 흰색 보스바의 막대 그림은 리소스팩에서 투명하게 바꿔 두었다
            BossBar bar = BossBar.bossBar(title(player), 0, BossBar.Color.WHITE, BossBar.Overlay.PROGRESS);
            bars.put(player.getUniqueId(), bar);
            player.showBossBar(bar);
            player.setHealthScale(HEALTH_SCALE);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onSwapHands(PlayerSwapHandItemsEvent event) {
        Player player = event.getPlayer();
        if (!player.isSneaking() || !bars.containsKey(player.getUniqueId())) {
            return;
        }
        event.setCancelled(true);
        if (side(player) == Place.LEFT) {
            player.getPersistentDataContainer().set(rightSideKey, PersistentDataType.BOOLEAN, true);
        } else {
            player.getPersistentDataContainer().remove(rightSideKey);
        }
        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.3f, 1.6f);
        refresh(player);
    }

    @Override
    public void refresh(Player player) {
        BossBar bar = bars.get(player.getUniqueId());
        if (bar != null) {
            bar.name(title(player));
        }
    }

    @Override
    public void remove(Player player) {
        BossBar bar = bars.remove(player.getUniqueId());
        if (bar != null) {
            player.hideBossBar(bar);
            player.setHealthScaled(false);
            shownVitals.remove(player.getUniqueId());
            shownParties.remove(player.getUniqueId());
        }
    }

    @Override
    public void setVisible(Player player, boolean visible) {
        BossBar bar = bars.get(player.getUniqueId());
        if (bar == null) {
            return;
        }
        if (visible) {
            player.showBossBar(bar);
        } else {
            player.hideBossBar(bar);
        }
    }

    private Place side(Player player) {
        return player.getPersistentDataContainer().has(rightSideKey) ? Place.RIGHT : Place.LEFT;
    }

    private Component title(Player player) {
        Profile profile = profiles.get(player.getUniqueId());
        int level = profile.overall().level();
        double ratio = profiles.isMaxLevel(profile) ? 1 : (double) profile.overall().exp() / settings.expToNext(level);
        boolean points = profiles.availableStatPoints(profile) > 0
                || Arrays.stream(Field.values()).anyMatch(field -> profiles.availableTalentPoints(profile, field) > 0);
        long balance = economy.getBalance(player.getUniqueId());
        List<Glyphs.Piece> pieces = layout.build(player.getName(), level, ratio, economy.format(balance),
                "%,d억".formatted(balance / HUNDRED_MILLION), points, skillBar.icons(player));

        TextComponent.Builder title = Component.text().shadowColor(ShadowColor.none());
        append(title, pieces, side(player), player);
        List<PartyLayout.Member> members = members(player);
        shownParties.put(player.getUniqueId(), members);
        append(title, partyLayout.build(members), side(player), player);
        Vitals vitals = Vitals.of(player);
        shownVitals.put(player.getUniqueId(), vitals);
        if (vitals != null) {
            append(title, vitalsLayout.build(vitals), Place.BOTTOM, player);
        }
        return title.build();
    }

    private List<PartyLayout.Member> members(Player player) {
        return parties.mates(player).stream().map(mate -> new PartyLayout.Member(mate.getName(),
                profiles.get(mate.getUniqueId()).overall().level(), (long) Math.ceil(mate.getHealth()),
                (long) Math.ceil(StatEffects.maxHealth(mate)), parties.isNear(player, mate))).toList();
    }

    private static void append(TextComponent.Builder title, List<Glyphs.Piece> pieces, Place place, Player player) {
        for (Glyphs.Piece piece : pieces) {
            Component component = piece.paint() == Glyphs.Paint.FACE
                    ? Component.object(ObjectContents.playerHead(player.getPlayerProfile()))
                    : Component.text(piece.text()).font(Key.key("kkori", piece.font()));
            title.append(component.color(place.color(piece.paint())));
        }
    }
}

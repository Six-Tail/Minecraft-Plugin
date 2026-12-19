package kr.kkori.kingdom.ui;

import kr.kkori.kingdom.Text;
import kr.kkori.kingdom.market.MarketService;
import kr.kkori.kingdom.market.Offer;
import kr.kkori.kingdom.village.Towns.Town;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/** 한 마을의 가게. 손님은 물건을 바꾸고, 주민은 물건을 눌러 관리한다. */
public final class ShopMenu extends Menu {

    private static final int INFO_SLOT = 4;
    private static final int FIRST_SLOT = 9;
    private static final int BACK_SLOT = 45;
    private static final int NEW_SLOT = 49;
    private static final int MANY = 10;

    private final MarketService service;
    private final Town town;
    private List<Offer> offers = List.of();

    public ShopMenu(Player player, MarketService service, Town town) {
        super(player, Component.text(town.title() + " 가게"));
        this.service = service;
        this.town = town;
    }

    private boolean isOurs() {
        Town mine = service.villages().towns().of(player);
        return mine != null && mine.id().equals(town.id());
    }

    @Override
    protected void render() {
        boolean ours = isOurs();
        offers = service.market().offers(town.id());
        int max = service.maxOffers(town.id());
        set(INFO_SLOT, item(service.villages().villages().stage(town.id()).icon(), Text.item("<#FFD76A>%s 가게", town.title()), ours
                ? List.of(Text.item("<#8A8A99>내놓은 물건  <white>%s <#8A8A99>/ %s가지", offers.size(), max), Text.item("<#8A8A99>마을이 자라면 더 내놓을 수 있습니다."))
                : List.of(Text.item("<#8A8A99>촌장  <white>%s", town.mayor()))));
        for (int i = 0; i < offers.size(); i++) {
            Offer offer = offers.get(i);
            List<Component> lore = new ArrayList<>(Goods.terms(offer));
            lore.add(offer.left() > 0 ? Text.item("<#8A8A99>%s번 더 바꿀 수 있습니다", offer.left()) : Text.item("<#FF6B5E>다 팔렸습니다"));
            lore.add(Component.empty());
            if (ours) {
                lore.add(Text.item("<#8A8A99>재고  <white>%s개    <#8A8A99>번 것  <white>%s개", Text.number(offer.stock()), Text.number(offer.earned())));
                lore.add(Text.item("<#FFD76A>클릭 <#8A8A99>관리하기"));
            } else {
                lore.add(Text.item("<#FFD76A>클릭 <#8A8A99>바꾸기    <#FFD76A>Shift+클릭 <#8A8A99>%s번까지 한꺼번에", MANY));
            }
            set(FIRST_SLOT + i, Goods.show(offer.item(), offer.count(), lore));
        }
        set(BACK_SLOT, item(Material.ARROW, Text.item("<white>시장으로"), List.of()));
        if (ours) {
            set(NEW_SLOT, offers.size() < max ? item(Material.LIME_DYE, Text.item("<#6BE585>새 물건 내놓기"), List.of())
                    : item(Material.GRAY_DYE, Text.item("<#8A8A99>더 내놓으려면 마을을 키우세요"), List.of()));
        } else if (offers.isEmpty()) {
            set(22, item(Material.BARRIER, Text.item("<#FFC9C4>아직 내놓은 물건이 없습니다"), List.of()));
        }
    }

    @Override
    protected void click(int slot, boolean shift) {
        int index = slot - FIRST_SLOT;
        if (slot == BACK_SLOT) {
            new MarketMenu(player, service).open();
        } else if (slot == NEW_SLOT && isOurs() && offers.size() < service.maxOffers(town.id())) {
            new OfferEditor(player, service, town).open();
        } else if (index >= 0 && index < offers.size()) {
            Offer offer = offers.get(index);
            if (isOurs()) {
                new OfferMenu(player, service, town, offer).open();
            } else {
                trade(offer, shift ? MANY : 1);
            }
        }
    }

    private void trade(Offer offer, int times) {
        String problem = service.problem(player, town.id(), offer);
        if (problem != null) {
            player.sendActionBar(Text.of("<#FFC9C4>%s", problem));
            sound(Sound.BLOCK_NOTE_BLOCK_BASS);
        } else if (service.trade(player, town.id(), offer, times) > 0) {
            sound(Sound.ENTITY_VILLAGER_YES);
        }
    }
}

package kr.kkori.kingdom.ui;

import kr.kkori.kingdom.Text;
import kr.kkori.kingdom.market.MarketService;
import kr.kkori.kingdom.market.Offer;
import kr.kkori.kingdom.village.Towns.Town;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.util.List;

/** 주민이 내놓은 물건 하나를 관리한다. */
public final class OfferMenu extends Menu {

    private static final int OFFER_SLOT = 13;
    private static final int PUT_SLOT = 29;
    private static final int TAKE_SLOT = 30;
    private static final int EARNED_SLOT = 32;
    private static final int REMOVE_SLOT = 33;
    private static final int BACK_SLOT = 49;

    private final MarketService service;
    private final Town town;
    private final Offer offer;

    OfferMenu(Player player, MarketService service, Town town, Offer offer) {
        super(player, Component.text("내놓은 물건"));
        this.service = service;
        this.town = town;
        this.offer = offer;
    }

    @Override
    protected void render() {
        set(OFFER_SLOT, Goods.show(offer.item(), offer.count(), Goods.terms(offer)));
        set(PUT_SLOT, item(Material.HOPPER, Text.item("<#FFD76A>재고 넣기  <white>%s개", Text.number(offer.stock())), List.of(
                Text.item("<#FFD76A>클릭 <#8A8A99>보관함의 같은 물건을 모두 넣기"))));
        set(TAKE_SLOT, item(Material.DROPPER, Text.item("<#FFD76A>재고 빼기"), List.of(
                Text.item("<#FFD76A>클릭 <#8A8A99>한 묶음    <#FFD76A>Shift+클릭 <#8A8A99>들어가는 만큼 모두"))));
        set(EARNED_SLOT, Goods.show(offer.price(), offer.earned(), List.of(
                Text.item("<#FFD76A>번 것  <white>%s개", Text.number(offer.earned())), Text.item("<#FFD76A>클릭 <#8A8A99>꺼내기"))));
        set(REMOVE_SLOT, item(Material.BARRIER, Text.item("<#FF6B5E>그만 내놓기"), List.of(
                Text.item("<#8A8A99>재고와 번 것을 모두 꺼낸 뒤에 할 수 있습니다."))));
        set(BACK_SLOT, item(Material.ARROW, Text.item("<white>우리 가게로"), List.of()));
    }

    @Override
    protected void click(int slot, boolean shift) {
        switch (slot) {
            case PUT_SLOT -> result(service.stock(player, town.id(), offer) > 0, Sound.BLOCK_BARREL_CLOSE);
            case TAKE_SLOT -> result(service.unstock(player, town.id(), offer, shift ? Integer.MAX_VALUE : offer.item().getMaxStackSize()) > 0,
                    Sound.ENTITY_ITEM_PICKUP);
            case EARNED_SLOT -> result(service.collect(player, town.id(), offer) > 0, Sound.ENTITY_ITEM_PICKUP);
            case REMOVE_SLOT -> {
                boolean removed = service.withdraw(player, town.id(), offer);
                result(removed, Sound.UI_BUTTON_CLICK);
                if (removed) {
                    new ShopMenu(player, service, town).open();
                }
            }
            case BACK_SLOT -> new ShopMenu(player, service, town).open();
            default -> {
            }
        }
    }

    private void result(boolean done, Sound sound) {
        sound(done ? sound : Sound.BLOCK_NOTE_BLOCK_BASS);
    }
}

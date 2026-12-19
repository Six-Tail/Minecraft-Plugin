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

/** /시장 창. 물건을 내놓은 마을의 가게를 이름순으로 보여 준다. */
public final class MarketMenu extends Menu {

    private static final int MAX = 45;
    private static final int OURS_SLOT = 49;
    private static final int KEPT_SLOT = 53;
    private static final int PREVIEW = 5;

    private final MarketService service;
    private List<Town> shops = List.of();

    public MarketMenu(Player player, MarketService service) {
        super(player, Component.text("시장"));
        this.service = service;
    }

    @Override
    protected void render() {
        shops = service.villages().towns().all().stream().filter(town -> !service.market().offers(town.id()).isEmpty()).limit(MAX).toList();
        for (int i = 0; i < shops.size(); i++) {
            Town town = shops.get(i);
            List<Offer> offers = service.market().offers(town.id());
            List<Component> lore = new ArrayList<>();
            lore.add(Text.item("<#8A8A99>물건 %s가지", offers.size()));
            offers.stream().limit(PREVIEW).forEach(offer -> lore.add(Goods.name(offer.item(), offer.count())));
            if (offers.size() > PREVIEW) {
                lore.add(Text.item("<#8A8A99>그 밖에 %s가지", offers.size() - PREVIEW));
            }
            lore.add(Component.empty());
            lore.add(Text.item("<#FFD76A>클릭 <#8A8A99>가게 구경하기"));
            set(i, item(service.villages().villages().stage(town.id()).icon(), Text.item("<#FFD76A>%s 가게", town.title()), lore));
        }
        if (shops.isEmpty()) {
            set(22, item(Material.BARRIER, Text.item("<#FFC9C4>아직 물건을 내놓은 가게가 없습니다"), List.of()));
        }
        Town mine = service.villages().towns().of(player);
        if (mine != null) {
            set(OURS_SLOT, item(Material.BARREL, Text.item("<#FFD76A>우리 마을 가게"), List.of(
                    Text.item("<#8A8A99>물건을 내놓고, 채우고, 번 것을 꺼냅니다."),
                    Text.item("<#8A8A99>주민이면 누구나 할 수 있습니다."))));
        }
        int kept = service.market().keptFor(player.getUniqueId());
        if (kept > 0) {
            set(KEPT_SLOT, item(Material.CHEST, Text.item("<#FFD76A>맡아 둔 물건  <white>%s묶음", kept), List.of(
                    Text.item("<#8A8A99>없어진 마을의 가게에 남아 있던 물건입니다."), Text.item("<#FFD76A>클릭 <#8A8A99>돌려받기"))));
        }
    }

    @Override
    protected void click(int slot, boolean shift) {
        Town mine = service.villages().towns().of(player);
        if (slot < shops.size()) {
            new ShopMenu(player, service, shops.get(slot)).open();
        } else if (slot == OURS_SLOT && mine != null) {
            new ShopMenu(player, service, mine).open();
        } else if (slot == KEPT_SLOT && service.market().keptFor(player.getUniqueId()) > 0) {
            sound(service.takeKept(player) > 0 ? Sound.ENTITY_ITEM_PICKUP : Sound.BLOCK_NOTE_BLOCK_BASS);
            redraw();
        }
    }
}

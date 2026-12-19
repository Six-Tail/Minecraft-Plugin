package kr.kkori.kingdom.ui;

import kr.kkori.kingdom.Text;
import kr.kkori.kingdom.market.MarketService;
import kr.kkori.kingdom.market.Offer;
import kr.kkori.kingdom.village.Towns.Town;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/** 무엇을 몇 개 주고 무엇을 몇 개 받을지 정한다. 보관함의 물건을 누르면 견본으로만 쓰고 가져가지 않는다. */
final class OfferEditor extends Menu {

    private static final int ITEM_SLOT = 11;
    private static final int DONE_SLOT = 13;
    private static final int PRICE_SLOT = 15;
    private static final int BACK_SLOT = 27;
    private static final int HINT_SLOT = 31;
    private static final int PRESET_SLOT = 36;
    private static final int PRESETS = 18;
    /** 개수 단추는 물건의 위아래에 있다. */
    private static final int ROW = 9;
    private static final int MANY = 8;

    private final MarketService service;
    private final Town town;
    private final List<Material> presets;
    private ItemStack item;
    private int count = 1;
    private ItemStack price;
    private int cost = 1;
    /** 지금 값을 고르는 중인지. 아니면 팔 물건을 고르는 중이다. */
    private boolean pickingPrice;

    OfferEditor(Player player, MarketService service, Town town) {
        super(player, Component.text("새 물건 내놓기"));
        this.service = service;
        this.town = town;
        this.presets = service.prices().stream().limit(PRESETS).toList();
    }

    @Override
    protected void render() {
        sample(ITEM_SLOT, "줄 물건", item, count, !pickingPrice);
        sample(PRICE_SLOT, "받을 물건", price, cost, pickingPrice);
        boolean ready = item != null && price != null;
        set(DONE_SLOT, item(ready ? Material.LIME_DYE : Material.GRAY_DYE, Text.item(ready ? "<#6BE585>내놓기" : "<#8A8A99>두 물건을 모두 고르세요"), ready
                ? List.of(Goods.name(item, count), Text.item("<#8A8A99>을(를) 주고"), Goods.name(price, cost), Text.item("<#8A8A99>을(를) 받습니다.")) : List.of()));
        set(BACK_SLOT, item(Material.ARROW, Text.item("<white>취소"), List.of()));
        set(HINT_SLOT, item(Material.OAK_SIGN, Text.item(pickingPrice ? "<#FFD76A>받을 물건을 고르세요" : "<#FFD76A>줄 물건을 고르세요"), List.of(
                Text.item("<#8A8A99>내 보관함에서 물건을 누르면 견본으로 쓰입니다."),
                Text.item("<#8A8A99>물건을 가져가지 않습니다. 재고는 내놓은 뒤에 넣습니다."))));
        for (int i = 0; i < presets.size(); i++) {
            Material preset = presets.get(i);
            set(PRESET_SLOT + i, item(preset, NeedList.name(preset, NamedTextColor.WHITE),
                    List.of(Text.item("<#FFD76A>클릭 <#8A8A99>받을 물건으로"))));
        }
    }

    private void sample(int slot, String label, ItemStack one, int amount, boolean picking) {
        List<Component> lore = List.of(Text.item(picking ? "<#FFD76A>지금 고르는 중" : "<#8A8A99>클릭해서 다시 고르기"));
        set(slot, one == null ? item(picking ? Material.YELLOW_STAINED_GLASS_PANE : Material.LIGHT_GRAY_STAINED_GLASS_PANE, Text.item("<white>%s", label), lore)
                : Goods.show(one, amount, List.of(Text.item("<white>%s  <#FFD76A>%s개", label, amount), lore.getFirst())));
        if (one != null) {
            List<Component> help = List.of(Text.item("<#8A8A99>클릭 1개    Shift+클릭 %s개", MANY));
            set(slot - ROW, item(Material.LIME_STAINED_GLASS_PANE, Text.item("<#6BE585>더 많이"), help));
            set(slot + ROW, item(Material.RED_STAINED_GLASS_PANE, Text.item("<#FF8A5C>더 적게"), help));
        }
    }

    @Override
    protected void click(int slot, boolean shift) {
        int step = shift ? MANY : 1;
        int preset = slot - PRESET_SLOT;
        if (preset >= 0 && preset < presets.size()) {
            price = new ItemStack(presets.get(preset));
            pickingPrice = true;
        } else {
            switch (slot) {
                case ITEM_SLOT -> pickingPrice = false;
                case PRICE_SLOT -> pickingPrice = true;
                case ITEM_SLOT - ROW -> count = amount(count + step);
                case ITEM_SLOT + ROW -> count = amount(count - step);
                case PRICE_SLOT - ROW -> cost = amount(cost + step);
                case PRICE_SLOT + ROW -> cost = amount(cost - step);
                case BACK_SLOT -> {
                    new ShopMenu(player, service, town).open();
                    return;
                }
                case DONE_SLOT -> {
                    finish();
                    return;
                }
                default -> {
                    return;
                }
            }
        }
        sound(Sound.UI_BUTTON_CLICK);
        redraw();
    }

    private static int amount(int value) {
        return Math.clamp(value, 1, Offer.MAX_COUNT);
    }

    @Override
    protected void clickOwn(int slot) {
        ItemStack picked = player.getInventory().getItem(slot);
        if (picked == null || picked.isEmpty()) {
            return;
        }
        if (pickingPrice) {
            price = picked.asOne();
        } else {
            item = picked.asOne();
            count = amount(picked.getAmount());
            pickingPrice = price == null;
        }
        sound(Sound.UI_BUTTON_CLICK);
        redraw();
    }

    private void finish() {
        Offer offer = item == null || price == null ? null : service.open(player, item, count, price, cost);
        if (offer == null) {
            sound(Sound.BLOCK_NOTE_BLOCK_BASS);
            return;
        }
        sound(Sound.ENTITY_EXPERIENCE_ORB_PICKUP);
        new OfferMenu(player, service, town, offer).open(); // 이어서 재고를 넣는다
    }
}

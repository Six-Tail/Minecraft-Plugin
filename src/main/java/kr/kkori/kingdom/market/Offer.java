package kr.kkori.kingdom.market;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.ItemStack;

import java.util.Base64;

/** 가게에 내놓은 물건 하나. item을 count개 주고 price를 cost개 받는다. */
public final class Offer {

    /** 한 번에 주고받는 최대 개수 */
    public static final int MAX_COUNT = 64;
    /** 물건 하나의 재고와 번 것의 최대 개수. 큰 상자 하나만큼이다. */
    static final int MAX_STOCK = 54 * 64;

    private final ItemStack item;
    private final int count;
    private final ItemStack price;
    private final int cost;
    private int stock;
    private int earned;

    public Offer(ItemStack item, int count, ItemStack price, int cost) {
        if (item.isEmpty() || price.isEmpty() || count < 1 || count > MAX_COUNT || cost < 1 || cost > MAX_COUNT) {
            throw new IllegalArgumentException("내놓을 수 없는 물건입니다.");
        }
        this.item = item.asOne();
        this.count = count;
        this.price = price.asOne();
        this.cost = cost;
    }

    /** 파는 물건 한 개 */
    public ItemStack item() {
        return item.clone();
    }

    public int count() {
        return count;
    }

    /** 대신 받는 물건 한 개 */
    public ItemStack price() {
        return price.clone();
    }

    public int cost() {
        return cost;
    }

    public int stock() {
        return stock;
    }

    /** 팔고 받아 둔 개수 */
    public int earned() {
        return earned;
    }

    /** 재고와 번 것을 둘 곳을 따졌을 때 지금 더 거래할 수 있는 횟수 */
    public int left() {
        return Math.min(stock / count, (MAX_STOCK - earned) / cost);
    }

    /** @return 받은 개수. 가득 차면 amount보다 적다. */
    int addStock(int amount) {
        int added = Math.clamp(amount, 0, MAX_STOCK - stock);
        stock += added;
        return added;
    }

    void takeStock(int amount) {
        stock -= amount;
    }

    void takeEarned(int amount) {
        earned -= amount;
    }

    void traded(int times) {
        stock -= count * times;
        earned += cost * times;
    }

    void save(ConfigurationSection data) {
        data.set("item", write(item));
        data.set("count", count);
        data.set("price", write(price));
        data.set("cost", cost);
        data.set("stock", stock);
        data.set("earned", earned);
    }

    /** @throws IllegalArgumentException 저장된 내용을 이해할 수 없을 때 */
    static Offer load(ConfigurationSection data) {
        Offer offer = new Offer(read(data.getString("item", "")), data.getInt("count"), read(data.getString("price", "")), data.getInt("cost"));
        offer.stock = Math.max(0, data.getInt("stock"));
        offer.earned = Math.max(0, data.getInt("earned"));
        return offer;
    }

    static String write(ItemStack item) {
        return Base64.getEncoder().encodeToString(item.serializeAsBytes());
    }

    static ItemStack read(String text) {
        return ItemStack.deserializeBytes(Base64.getDecoder().decode(text));
    }
}

package kr.kkori.kingdom.market;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 마을마다의 가게와 시장의 자리 */
public final class Market {

    /** 마을의 가게 */
    static final class Shop {

        private final List<Offer> offers = new ArrayList<>();
        /** 마을이 사라지면 물건을 돌려받을 사람. 마지막으로 확인한 촌장 */
        private UUID keeper;

        List<Offer> offers() {
            return offers;
        }
    }

    /** 시장에 마련한 가게 자리 하나 */
    static final class Stall {

        private final String spot;
        /** 이 자리를 쓰는 마을. 비어 있으면 null */
        private UUID village;

        Stall(String spot, UUID village) {
            this.spot = spot;
            this.village = village;
        }

        String spot() {
            return spot;
        }

        UUID village() {
            return village;
        }

        void give(UUID to) {
            village = to;
        }
    }

    private final Map<UUID, Shop> shops = new HashMap<>();
    private final List<Stall> stalls = new ArrayList<>();
    /** 사라진 마을의 물건. 찾아갈 사람마다 모아 둔다. */
    private final Map<UUID, List<ItemStack>> kept = new HashMap<>();

    /** 마을이 내놓은 물건들 */
    public List<Offer> offers(UUID village) {
        Shop shop = shops.get(village);
        return shop == null ? List.of() : List.copyOf(shop.offers);
    }

    /** @param keeper 지금의 촌장. 모르면 null */
    Shop shop(UUID village, UUID keeper) {
        Shop shop = shops.computeIfAbsent(village, id -> new Shop());
        if (keeper != null) {
            shop.keeper = keeper;
        }
        return shop;
    }

    List<Stall> stalls() {
        return stalls;
    }

    /** 마을이 사라지면 자리를 비우고, 남은 물건은 촌장이 찾아가게 맡아 둔다. */
    void close(UUID village) {
        stalls.stream().filter(stall -> village.equals(stall.village)).forEach(stall -> stall.village = null);
        Shop shop = shops.remove(village);
        if (shop == null || shop.keeper == null) {
            return;
        }
        List<ItemStack> items = new ArrayList<>();
        for (Offer offer : shop.offers) {
            split(offer.item(), offer.stock(), items);
            split(offer.price(), offer.earned(), items);
        }
        if (!items.isEmpty()) {
            kept.computeIfAbsent(shop.keeper, id -> new ArrayList<>()).addAll(items);
        }
    }

    private static void split(ItemStack one, int amount, List<ItemStack> into) {
        for (int left = amount; left > 0; left -= one.getMaxStackSize()) {
            into.add(one.asQuantity(Math.min(left, one.getMaxStackSize())));
        }
    }

    /** 맡아 둔 물건의 묶음 수 */
    public int keptFor(UUID player) {
        return kept.getOrDefault(player, List.of()).size();
    }

    /** 맡아 둔 물건을 꺼낸다. 다시 맡기려면 {@link #keep} */
    List<ItemStack> takeKept(UUID player) {
        List<ItemStack> items = kept.remove(player);
        return items == null ? List.of() : items;
    }

    void keep(UUID player, List<ItemStack> items) {
        if (!items.isEmpty()) {
            kept.computeIfAbsent(player, id -> new ArrayList<>()).addAll(items);
        }
    }

    // 저장

    /** 파일에 쓸 내용 */
    public String saveText() {
        YamlConfiguration data = new YamlConfiguration();
        shops.forEach((village, shop) -> {
            String path = "shops." + village;
            data.set(path + ".keeper", shop.keeper == null ? null : shop.keeper.toString());
            for (int i = 0; i < shop.offers.size(); i++) {
                shop.offers.get(i).save(data.createSection(path + ".offers." + i));
            }
        });
        for (int i = 0; i < stalls.size(); i++) {
            data.set("stalls." + i + ".spot", stalls.get(i).spot);
            data.set("stalls." + i + ".village", stalls.get(i).village == null ? null : stalls.get(i).village.toString());
        }
        kept.forEach((player, items) -> data.set("kept." + player, items.stream().map(Offer::write).toList()));
        return data.saveToString();
    }

    /** @throws IllegalArgumentException 저장된 내용을 이해할 수 없을 때 */
    public void load(ConfigurationSection data) {
        for (ConfigurationSection saved : sections(data, "shops")) {
            Shop shop = shop(UUID.fromString(saved.getName()), id(saved.getString("keeper")));
            sections(saved, "offers").forEach(offer -> shop.offers.add(Offer.load(offer)));
        }
        for (ConfigurationSection saved : sections(data, "stalls")) {
            stalls.add(new Stall(saved.getString("spot"), id(saved.getString("village"))));
        }
        ConfigurationSection waiting = data.getConfigurationSection("kept");
        if (waiting != null) {
            for (String player : waiting.getKeys(false)) {
                kept.put(UUID.fromString(player), new ArrayList<>(waiting.getStringList(player).stream().map(Offer::read).toList()));
            }
        }
    }

    private static UUID id(String text) {
        return text == null ? null : UUID.fromString(text);
    }

    private static List<ConfigurationSection> sections(ConfigurationSection data, String path) {
        ConfigurationSection parent = data.getConfigurationSection(path);
        return parent == null ? List.of() : parent.getKeys(false).stream().map(parent::getConfigurationSection).toList();
    }
}

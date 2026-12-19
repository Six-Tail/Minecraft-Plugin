package kr.kkori.kingdom.market;

import kr.kkori.kingdom.SaveFile;
import kr.kkori.kingdom.Text;
import kr.kkori.kingdom.capital.Capital;
import kr.kkori.kingdom.capital.CapitalArea;
import kr.kkori.kingdom.capital.Goal;
import kr.kkori.kingdom.market.Market.Shop;
import kr.kkori.kingdom.need.Needs;
import kr.kkori.kingdom.village.Towns.Town;
import kr.kkori.kingdom.village.VillageService;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** 마을이 물건을 내놓고, 다른 마을 사람이 수도에서 바꿔 간다. 돈 없이 물건끼리 바꾼다. */
public final class MarketService {

    private static final int MAX_OFFERS = 27;

    private final Plugin plugin;
    private final Market market;
    private final VillageService villages;
    private final CapitalArea area;
    private final Capital capital;
    private final SaveFile file;
    private final Runnable onChange;
    /** 이 건물을 완공해야 시장이 열린다. 조건이 없으면 null */
    private final Goal gate;
    private final int offersPerStage;
    private final List<Material> prices;

    /**
     * @param onChange 가게가 바뀔 때마다 부른다
     * @throws IllegalArgumentException 설정이 잘못되었을 때
     */
    public MarketService(Plugin plugin, ConfigurationSection config, Market market, VillageService villages, CapitalArea area,
                         Capital capital, SaveFile file, Runnable onChange) {
        this.plugin = plugin;
        this.market = market;
        this.villages = villages;
        this.area = area;
        this.capital = capital;
        this.file = file;
        this.onChange = onChange;
        String after = config.getString("market.after", "");
        this.gate = capital.goals().stream().filter(goal -> goal.key().equals(after)).findFirst().orElse(null);
        this.offersPerStage = Math.clamp(config.getInt("market.offers-per-stage"), 1, MAX_OFFERS);
        this.prices = prices(config);
    }

    /** 값으로 자주 쓰는 물건. 설정이 잘못되었으면 켤 때 알 수 있게 먼저 읽는다. */
    public static List<Material> prices(ConfigurationSection config) {
        ConfigurationSection section = Needs.section(config, "market");
        return section.getStringList("prices").stream().map(name -> Needs.material(section, name)).toList();
    }

    public Market market() {
        return market;
    }

    public VillageService villages() {
        return villages;
    }

    public List<Material> prices() {
        return prices;
    }

    /** 시장이 열리려면 완공해야 하는 건물. 이미 열렸으면 null */
    public Goal gate() {
        return gate == null || capital.isCompleted(gate) ? null : gate;
    }

    /** 구경은 어디서나, 거래는 수도에서만 한다. */
    public boolean canTradeHere(Player player) {
        return area.contains(player.getLocation());
    }

    /** 내놓을 수 있는 물건의 수. 마을이 자라면 늘어난다. */
    public int maxOffers(UUID village) {
        int stage = villages.villages().stages().indexOf(villages.villages().stage(village)) + 1;
        return Math.min(MAX_OFFERS, stage * offersPerStage);
    }

    // 주민

    /** @return 플레이어가 village의 주민이면 그 마을, 아니면 null */
    private Town resident(Player player, UUID village) {
        Town town = villages.towns().of(player);
        return town != null && town.id().equals(village) ? town : null;
    }

    /** 새 물건을 내놓는다. 재고는 비어 있다. @return 내놓은 물건. 할 수 없으면 null */
    public Offer open(Player player, ItemStack item, int count, ItemStack price, int cost) {
        Town town = villages.towns().of(player);
        if (town == null || market.offers(town.id()).size() >= maxOffers(town.id())) {
            return null;
        }
        Offer offer = new Offer(item, count, price, cost);
        shop(town).offers().add(offer);
        log(player, town, "내놓음", offer, 0);
        changed();
        return offer;
    }

    private Shop shop(Town town) {
        return market.shop(town.id(), town.mayorId());
    }

    private boolean manages(Player player, UUID village, Offer offer) {
        return resident(player, village) != null && market.offers(village).contains(offer);
    }

    /** 가진 것을 재고로 넣는다. @return 넣은 개수 */
    public int stock(Player player, UUID village, Offer offer) {
        if (!manages(player, village, offer)) {
            return 0;
        }
        int added = offer.addStock(Bag.count(player, offer.item()));
        if (added > 0) {
            Bag.remove(player, offer.item(), added);
            log(player, shopOwner(player), "재고 넣음", offer, added);
            changed();
        }
        return added;
    }

    /** 재고를 뺀다. @return 뺀 개수 */
    public int unstock(Player player, UUID village, Offer offer, int limit) {
        if (!manages(player, village, offer)) {
            return 0;
        }
        int taken = Math.min(Math.min(limit, offer.stock()), Bag.room(player, offer.item()));
        if (taken > 0) {
            offer.takeStock(taken);
            Bag.add(player, offer.item(), taken);
            log(player, shopOwner(player), "재고 뺌", offer, taken);
            changed();
        }
        return taken;
    }

    /** 팔고 받은 것을 꺼낸다. @return 꺼낸 개수 */
    public int collect(Player player, UUID village, Offer offer) {
        if (!manages(player, village, offer)) {
            return 0;
        }
        int taken = Math.min(offer.earned(), Bag.room(player, offer.price()));
        if (taken > 0) {
            offer.takeEarned(taken);
            Bag.add(player, offer.price(), taken);
            log(player, shopOwner(player), "번 것 꺼냄", offer, taken);
            changed();
        }
        return taken;
    }

    /** 물건을 거둔다. 재고와 번 것이 남아 있으면 거두지 않는다. @return 거뒀으면 true */
    public boolean withdraw(Player player, UUID village, Offer offer) {
        if (!manages(player, village, offer) || offer.stock() > 0 || offer.earned() > 0) {
            return false;
        }
        shop(shopOwner(player)).offers().remove(offer);
        log(player, shopOwner(player), "거둠", offer, 0);
        changed();
        return true;
    }

    private Town shopOwner(Player player) {
        return villages.towns().of(player);
    }

    // 손님

    /** 거래할 수 없는 까닭. 할 수 있으면 null */
    public String problem(Player player, UUID village, Offer offer) {
        if (gate() != null) {
            return "%s 건축을 끝내면 시장이 열립니다.".formatted(gate.name());
        } else if (!canTradeHere(player)) {
            return "거래는 수도에서만 할 수 있습니다.  /수도 이동";
        } else if (resident(player, village) != null) {
            return "우리 마을 가게입니다.";
        } else if (!market.offers(village).contains(offer) || offer.left() == 0) {
            return "다 팔렸습니다.";
        } else if (Bag.count(player, offer.price()) < offer.cost()) {
            return "바꿀 물건이 모자랍니다.";
        }
        return Bag.room(player, offer.item()) < offer.count() ? "보관함에 자리가 없습니다." : null;
    }

    /**
     * 물건을 바꾼다.
     *
     * @param times 바꿀 횟수. 재고, 가진 것, 자리가 모자라면 되는 만큼만 바꾼다.
     * @return 바꾼 횟수
     */
    public int trade(Player player, UUID village, Offer offer, int times) {
        if (problem(player, village, offer) != null) {
            return 0;
        }
        int done = Math.min(Math.min(times, offer.left()), Math.min(Bag.count(player, offer.price()) / offer.cost(),
                Bag.room(player, offer.item()) / offer.count()));
        if (done <= 0) {
            return 0;
        }
        Bag.remove(player, offer.price(), offer.cost() * done);
        Bag.add(player, offer.item(), offer.count() * done);
        offer.traded(done);
        Town seller = villages.towns().all().stream().filter(town -> town.id().equals(village)).findFirst().orElse(null);
        if (seller != null) {
            shop(seller); // 촌장이 바뀌었을 수 있다
            log(player, seller, "바꿈", offer, offer.count() * done);
            villages.towns().online(village).forEach(resident -> resident.sendMessage(Text.of(
                    Text.INFO + "%s님이 우리 가게에서 물건을 바꿔 갔습니다.  <#FFD76A>/시장", player.getName())));
        }
        changed();
        return done;
    }

    /** 사라진 마을의 물건을 들어가는 만큼 돌려받는다. @return 돌려받은 묶음 수 */
    public int takeKept(Player player) {
        List<ItemStack> left = new ArrayList<>();
        int taken = 0;
        for (ItemStack item : market.takeKept(player.getUniqueId())) {
            if (Bag.room(player, item.asOne()) >= item.getAmount()) {
                player.getInventory().addItem(item);
                taken++;
            } else {
                left.add(item);
            }
        }
        market.keep(player.getUniqueId(), left);
        if (taken > 0) {
            changed();
        }
        return taken;
    }

    /** 마을이 사라졌다. */
    public void villageDeleted(UUID village) {
        market.close(village);
        changed();
    }

    void changed() {
        onChange.run();
        file.changed();
    }

    /** 물건이 사라졌을 때 확인할 수 있게 서버 로그에 남긴다. */
    private void log(Player player, Town town, String action, Offer offer, int amount) {
        plugin.getLogger().info("[시장] %s (%s 가게) %s: %s x%d ↔ %s x%d%s".formatted(player.getName(), town.title(), action,
                offer.item().getType(), offer.count(), offer.price().getType(), offer.cost(), amount == 0 ? "" : ", " + amount + "개"));
    }
}

package kr.kkori.kingdom.ui;

import kr.kkori.kingdom.Text;
import kr.kkori.kingdom.need.Need;
import kr.kkori.kingdom.village.Stage;
import kr.kkori.kingdom.village.Towns.Town;
import kr.kkori.kingdom.village.VillageService;
import kr.kkori.kingdom.village.Villages;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** 마을에 사는 플레이어의 /마을 창 */
public final class VillageMenu extends Menu {

    private static final int VILLAGE_SLOT = 4;
    private static final int ROAD_MIDDLE = 13;
    private static final int RESIDENTS_SLOT = 46;
    private static final int INVITE_SLOT = 47;
    private static final int LAND_SLOT = 49;
    private static final int MARKET_SLOT = 50;
    private static final int HOME_SLOT = 51;
    private static final int LIST_SLOT = 52;

    private final VillageService service;
    private List<Need> needs = List.of();

    private VillageMenu(Player player, VillageService service) {
        super(player, Component.text("우리 마을"));
        this.service = service;
    }

    /** 마을이 있으면 마을 창을, 없으면 마을을 만들거나 들어가는 창을 연다. */
    public static void open(Player player, VillageService service) {
        Town town = service.towns().of(player);
        if (town == null) {
            new StartMenu(player, service).open();
        } else {
            service.growIfReady(town);
            new VillageMenu(player, service).open();
        }
    }

    @Override
    protected void render() {
        needs = List.of();
        Town town = service.towns().of(player);
        if (town == null) { // 창을 연 사이에 마을을 떠났다
            return;
        }
        Villages villages = service.villages();
        Stage stage = villages.stage(town.id());
        Stage next = villages.next(town.id());
        set(VILLAGE_SLOT, villageItem(town, stage, next));
        List<Stage> stages = villages.stages();
        for (int i = 0; i < stages.size(); i++) {
            set(ROAD_MIDDLE - stages.size() / 2 + i, roadItem(stages.get(i), i + 1, stages.indexOf(stage)));
        }
        if (next != null) {
            needs = next.needs();
            for (int i = 0; i < needs.size(); i++) {
                Need need = needs.get(i);
                set(NeedList.slot(i, needs.size()), NeedList.item(need, villages.donated(town.id(), need, town.size()), villages.needed(need, town.size())));
            }
        }
        List<Component> residents = new ArrayList<>(nameLines(town.residents()));
        residents.addFirst(Text.item("<#8A8A99>촌장  <#FFD76A>%s", town.mayor()));
        set(RESIDENTS_SLOT, item(Material.PLAYER_HEAD, Text.item("<#FFD76A>주민 %s명", town.size()), residents));
        set(INVITE_SLOT, item(Material.PAPER, Text.item("<#FFD76A>친구 초대하기"), List.of(
                Text.item("<#8A8A99>마을이 없는 친구를 골라 초대합니다."), Text.item("<#8A8A99>촌장만 할 수 있습니다."))));
        set(LAND_SLOT, landItem(town, stage));
        set(HOME_SLOT, item(Material.RED_BED, Text.item("<#FFD76A>마을로 이동"), List.of(
                Text.item("<#FFD76A>클릭 <#8A8A99>마을 중심으로 이동"), Text.item("<#FFD76A>Shift+클릭 <#8A8A99>여기를 마을 중심으로 정하기 (촌장)"))));
        set(MARKET_SLOT, item(Material.EMERALD, Text.item("<#FFD76A>시장"), List.of(
                Text.item("<#8A8A99>우리 마을 가게에 물건을 내놓고"), Text.item("<#8A8A99>다른 마을의 물건과 바꿉니다."))));
        set(LIST_SLOT, item(Material.FILLED_MAP, Text.item("<#FFD76A>모든 마을"), List.of(Text.item("<#8A8A99>다른 마을을 구경합니다."))));
    }

    @Override
    protected void click(int slot, boolean shift) {
        int need = NeedList.index(slot, needs.size());
        if (need >= 0) {
            sound(service.donate(player, needs.get(need), NeedList.limit(shift)) > 0 ? Sound.ENTITY_ITEM_PICKUP : Sound.BLOCK_NOTE_BLOCK_BASS);
            return;
        }
        switch (slot) {
            case INVITE_SLOT -> new InviteMenu(player, service).open();
            case LAND_SLOT -> run(shift ? "town unclaim" : "town claim");
            case MARKET_SLOT -> run("시장");
            case HOME_SLOT -> run(shift ? "town set spawn" : "town spawn");
            case LIST_SLOT -> new VillageListMenu(player, service).open();
            default -> {
            }
        }
    }

    private ItemStack villageItem(Town town, Stage stage, Stage next) {
        List<Component> lore = new ArrayList<>();
        lore.add(Text.item("<#8A8A99>단계  <white>%s", stage.name()));
        lore.add(Text.item("<#8A8A99>땅  <white>%s <#8A8A99>/ %s청크", town.claimed(), stage.claims()));
        lore.add(Component.empty());
        if (next == null) {
            lore.add(Text.item("<#6BE585>다 자란 마을입니다!"));
        } else {
            double progress = service.villages().progress(town.id(), town.size());
            lore.add(Text.item("<#8A8A99>다음  <#FFD76A>%s", next.name()));
            lore.add(Text.item(Text.bar(progress, 20) + " <white>%s%%", (int) (progress * 100)));
            lore.add(Text.item("<#8A8A99>아래의 재료를 내면 마을이 자랍니다."));
            lore.add(Text.item("<#8A8A99>낸 재료는 마을을 넓히는 데 쓰여 돌려받지 못합니다."));
            lore.add(Text.item("<#8A8A99>필요한 양은 주민 수에 맞춰 정해집니다."));
        }
        return item(stage.icon(), Text.item("<#FFD76A>%s", town.title()), lore);
    }

    private static ItemStack roadItem(Stage stage, int order, int reached) {
        boolean done = order - 1 <= reached;
        Material material = order - 1 == reached ? Material.YELLOW_STAINED_GLASS_PANE
                : done ? Material.LIME_STAINED_GLASS_PANE : Material.GRAY_STAINED_GLASS_PANE;
        ItemStack item = item(material, Text.item("<white>%s. %s", order, stage.name()), List.of(
                Text.item(order - 1 == reached ? "<#FFD76A>지금 단계" : done ? "<#6BE585>지나온 단계" : "<#8A8A99>아직 이르지 못한 단계"),
                Text.item("<#8A8A99>땅  <white>%s청크", stage.claims())));
        item.setAmount(order);
        return item;
    }

    private ItemStack landItem(Town town, Stage stage) {
        Town here = service.towns().at(player.getLocation());
        String place = here == null ? "<#6BE585>주인 없는 땅" : here.id().equals(town.id()) ? "<#FFD76A>우리 마을" : "<#FF8A5C>다른 마을";
        return item(Material.GRASS_BLOCK, Text.item("<#FFD76A>땅 넓히기  <white>%s <#8A8A99>/ %s청크", town.claimed(), stage.claims()), List.of(
                Text.item("<#8A8A99>지금 선 곳  " + place),
                Component.empty(),
                Text.item("<#FFD76A>클릭 <#8A8A99>지금 선 16×16칸을 마을 땅으로"),
                Text.item("<#FFD76A>Shift+클릭 <#8A8A99>지금 선 땅 놓기. 지은 것은 남습니다"),
                Text.item("<#8A8A99>마을과 맞닿은 땅만 넓힐 수 있습니다. 촌장만 할 수 있습니다.")));
    }
}

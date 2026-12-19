package kr.kkori.kingdom.ui;

import kr.kkori.kingdom.Text;
import kr.kkori.kingdom.capital.Capital;
import kr.kkori.kingdom.capital.Capital.Phase;
import kr.kkori.kingdom.capital.CapitalArea;
import kr.kkori.kingdom.capital.CapitalService;
import kr.kkori.kingdom.capital.Goal;
import kr.kkori.kingdom.need.Need;
import kr.kkori.kingdom.travel.Travel;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** /수도 창. 재료를 모을 때는 기부하고, 지을 때는 창고에서 꺼낸다. */
public final class CapitalMenu extends Menu {

    private static final int GOAL_SLOT = 4;
    private static final int ROAD_SLOT = 10;
    private static final int PREVIOUS_SLOT = 45;
    private static final int GO_SLOT = 47;
    private static final int DONORS_SLOT = 49;
    private static final int RESOURCE_SLOT = 51;
    private static final int NEXT_SLOT = 53;
    /** Shift+클릭으로 한 번에 꺼내는 묶음의 수 */
    private static final int MANY_STACKS = 9;

    private final CapitalService service;
    private final Capital capital;
    private final Travel travel;
    private final CapitalArea area;
    private int page;
    /** 지금 보이는 재료. 순서가 칸의 순서와 같다. */
    private List<Need> needs = List.of();
    private List<Material> stock = List.of();

    public CapitalMenu(Player player, CapitalService service, Travel travel, CapitalArea area) {
        super(player, Component.text("왕국의 수도"));
        this.service = service;
        this.capital = service.capital();
        this.travel = travel;
        this.area = area;
    }

    @Override
    protected void render() {
        Goal goal = capital.current();
        List<Goal> goals = capital.goals();
        set(GOAL_SLOT, goalItem(goal));
        for (int i = 0; i < goals.size(); i++) {
            set(ROAD_SLOT + i, roadItem(goals.get(i), i + 1, goals.get(i) == goal));
        }
        needs = List.of();
        stock = List.of();
        if (capital.phase() == Phase.GATHERING) {
            needs = goal.needs();
            for (int i = 0; i < needs.size(); i++) {
                set(NeedList.slot(i, needs.size()), NeedList.item(needs.get(i), capital.donated(goal, needs.get(i)), needs.get(i).amount()));
            }
        } else {
            renderStock();
        }
        set(DONORS_SLOT, donorsItem(goal == null ? goals.getLast() : goal));
        Goal gate = travel.capitalGate();
        set(GO_SLOT, item(Material.ENDER_PEARL, Text.item("<#FFD76A>수도로 이동"), List.of(gate == null
                ? Text.item("<#FFD76A>클릭 <#8A8A99>바로 이동") : Text.item("<#8A8A99>%s 건축을 끝내면 열립니다", gate.name()))));
        if (travel.resource() != null) {
            set(RESOURCE_SLOT, item(Material.IRON_PICKAXE, Text.item("<#FFD76A>자원 월드"), List.of(
                    Text.item("<#8A8A99>마음껏 캐고 베는 곳. 주기적으로 새로 만들어집니다."),
                    Text.item("<#FFD76A>클릭 <#8A8A99>가기. 안에서 누르면 돌아오기"))));
        }
    }

    private void renderStock() {
        List<Material> all = capital.stock().keySet().stream().sorted(Comparator.comparing(Enum::name)).toList();
        page = Math.clamp(page, 0, Math.max(0, (all.size() - 1) / NeedList.SIZE));
        stock = all.stream().skip((long) page * NeedList.SIZE).limit(NeedList.SIZE).toList();
        for (int i = 0; i < stock.size(); i++) {
            set(NeedList.slot(i, stock.size()), stockItem(stock.get(i)));
        }
        if (page > 0) {
            set(PREVIOUS_SLOT, item(Material.ARROW, Text.item("<white>이전 쪽"), List.of()));
        }
        if ((page + 1) * NeedList.SIZE < all.size()) {
            set(NEXT_SLOT, item(Material.ARROW, Text.item("<white>다음 쪽"), List.of()));
        }
    }

    @Override
    protected void click(int slot, boolean shift) {
        if (slot == PREVIOUS_SLOT || slot == NEXT_SLOT) {
            turn(slot == NEXT_SLOT ? 1 : -1);
            return;
        }
        if (slot == GO_SLOT) {
            player.closeInventory();
            travel.toCapital(player);
            return;
        }
        if (slot == RESOURCE_SLOT) {
            player.closeInventory();
            travel.toResource(player);
            return;
        }
        int need = NeedList.index(slot, needs.size());
        int item = NeedList.index(slot, stock.size());
        if (need >= 0) {
            result(service.donate(player, needs.get(need), NeedList.limit(shift)) > 0, Sound.ENTITY_ITEM_PICKUP);
        } else if (item >= 0) {
            result(service.take(player, stock.get(item), shift ? MANY_STACKS : 1) > 0, Sound.ENTITY_ITEM_PICKUP);
        }
    }

    private void turn(int way) {
        int before = page;
        page += way;
        redraw();
        if (page != before) {
            sound(Sound.UI_BUTTON_CLICK);
        }
    }

    @Override
    protected void clickOwn(int slot) {
        if (capital.isStockOpen() && player.getInventory().getItem(slot) != null) {
            result(service.putBack(player, slot), Sound.BLOCK_BARREL_CLOSE);
        }
    }

    private void result(boolean done, Sound sound) {
        sound(done ? sound : Sound.BLOCK_NOTE_BLOCK_BASS);
    }

    private ItemStack goalItem(Goal goal) {
        if (goal == null) {
            return item(Material.NETHER_STAR, Text.item("<#FFD76A>왕국 완성"), List.of(
                    Text.item("<#B8B8C8>모든 건물을 함께 지었습니다."),
                    Text.item("<#8A8A99>남은 재료는 자유롭게 쓰세요.")));
        }
        List<Component> lore = new ArrayList<>();
        lore.add(Text.item("<#B8B8C8>%s", goal.description()));
        lore.add(Component.empty());
        if (capital.phase() == Phase.GATHERING) {
            lore.add(Text.item(Text.bar(capital.progress(goal), 20) + " <white>%s%%", (int) (capital.progress(goal) * 100)));
            lore.add(Text.item("<#8A8A99>아래의 재료를 눌러 기부하세요."));
        } else {
            lore.add(Text.item("<#6BE585>재료가 모두 모였습니다. 함께 짓는 중!"));
            lore.add(Text.item("<#8A8A99>아래의 재료를 눌러 꺼내고, 남으면"));
            lore.add(Text.item("<#8A8A99>내 보관함에서 눌러 돌려놓으세요."));
            lore.add(Component.empty());
            String zone = area.zoneText();
            lore.add(zone == null ? Text.item("<#FFC9C4>관리자가 공사 구역을 정하면 지을 수 있습니다.")
                    : Text.item("<#8A8A99>공사 구역  <white>%s <#8A8A99>(/수도 구역)", zone));
        }
        if (!goal.reward().isEmpty()) {
            lore.add(Component.empty());
            lore.add(Text.item("<#8A8A99>완공하면  <#FFD76A>%s", goal.reward()));
        }
        return item(goal.icon(), Text.item("<#FFD76A>%s", goal.name()), lore);
    }

    private ItemStack roadItem(Goal goal, int order, boolean current) {
        boolean completed = capital.isCompleted(goal);
        Material material = completed ? Material.LIME_STAINED_GLASS_PANE
                : current ? Material.YELLOW_STAINED_GLASS_PANE : Material.GRAY_STAINED_GLASS_PANE;
        List<Component> lore = new ArrayList<>();
        lore.add(Text.item(completed ? "<#6BE585>완공" : current ? "<#FFD76A>지금 짓는 건물" : "<#8A8A99>앞 건물을 완공하면 열립니다"));
        if (!goal.reward().isEmpty()) {
            lore.add(Text.item("<#8A8A99>완공하면  <white>%s", goal.reward()));
        }
        ItemStack item = item(material, Text.item("<white>%s. %s", order, goal.name()), lore);
        item.setAmount(order);
        return item;
    }

    private ItemStack stockItem(Material material) {
        int amount = capital.stock().get(material);
        ItemStack item = item(material, NeedList.name(material, NamedTextColor.WHITE), List.of(
                Text.item("<#8A8A99>창고에  <white>%s개", Text.number(amount)),
                Component.empty(),
                Text.item("<#FFD76A>클릭 <#8A8A99>한 묶음 꺼내기"),
                Text.item("<#FFD76A>Shift+클릭 <#8A8A99>%s묶음 꺼내기", MANY_STACKS)));
        item.setAmount(Math.clamp(amount, 1, material.getMaxStackSize()));
        return item;
    }

    private ItemStack donorsItem(Goal goal) {
        List<String> names = capital.donors(goal);
        List<Component> lore = names.isEmpty() ? List.of(Text.item("<#8A8A99>첫 번째로 기부해 보세요!")) : nameLines(names);
        return item(Material.WRITABLE_BOOK, Text.item("<#FFD76A>%s<white>에 함께한 사람 %s명", goal.name(), names.size()), lore);
    }
}

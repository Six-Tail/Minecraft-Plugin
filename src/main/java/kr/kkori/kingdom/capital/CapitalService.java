package kr.kkori.kingdom.capital;

import kr.kkori.kingdom.Festival;
import kr.kkori.kingdom.SaveFile;
import kr.kkori.kingdom.Text;
import kr.kkori.kingdom.capital.Capital.Phase;
import kr.kkori.kingdom.need.Hand;
import kr.kkori.kingdom.need.Need;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

/** 플레이어의 아이템과 수도 창고 사이를 오가며 기부, 꺼내기, 완공을 처리하고 알린다. */
public final class CapitalService {

    /** 진행을 이만큼으로 나누어, 한 칸 넘을 때마다 모두에게 알린다. */
    private static final int MILESTONES = 4;

    private final Plugin plugin;
    private final Capital capital;
    private final SaveFile file;
    private final Festival festival;
    private final Runnable onChange;

    /** @param onChange 진행 상황이 바뀔 때마다 부른다 */
    public CapitalService(Plugin plugin, Capital capital, SaveFile file, Festival festival, Runnable onChange) {
        this.plugin = plugin;
        this.capital = capital;
        this.file = file;
        this.festival = festival;
        this.onChange = onChange;
    }

    public Capital capital() {
        return capital;
    }

    /**
     * 보관함에서 재료를 꺼내 기부한다. 이름을 붙이거나 마법을 건 아이템은 건드리지 않는다.
     *
     * @param limit 한 번에 낼 최대 개수
     * @return 기부한 개수
     */
    public int donate(Player player, Need need, int limit) {
        Goal goal = capital.current();
        if (goal == null) {
            return 0;
        }
        double before = capital.progress(goal);
        int given = Hand.give(player, need, limit, (item, amount) ->
                capital.donate(need, item, amount, player.getUniqueId(), player.getName()));
        if (given > 0) {
            player.sendActionBar(Text.of("<#FFD76A>%s <white>%s개를 기부했습니다. <#8A8A99>고마워요!", need.label(), Text.number(given)));
            announce(goal, need, before);
            changed();
        }
        return given;
    }

    private void announce(Goal goal, Need need, double before) {
        if (capital.phase() == Phase.BUILDING) {
            announceGathered(goal);
            return;
        }
        if (capital.remaining(goal, need) == 0) {
            Text.broadcast(Text.INFO + "%s에 필요한 <#FFD76A>%s<white> 재료가 다 모였습니다!", goal.name(), need.label());
        }
        int reached = (int) (capital.progress(goal) * MILESTONES);
        if (reached > (int) (before * MILESTONES)) {
            Text.broadcast(Text.INFO + "%s의 재료가 <#FFD76A>%s%%<white> 모였습니다.  /수도", goal.name(),
                    reached * 100 / MILESTONES);
        }
    }

    private void announceGathered(Goal goal) {
        Text.broadcast(Text.OK + "<#FFD76A>%s<white>의 재료가 모두 모였습니다! 이제 함께 지어요. 재료는 /수도 에서 꺼낼 수 있습니다.",
                goal.name());
        plugin.getServer().getOnlinePlayers().forEach(player ->
                player.playSound(player.getLocation(), Sound.BLOCK_BELL_USE, 1, 1));
    }

    /**
     * 창고에서 꺼낸다. 보관함에 들어가는 만큼만 꺼낸다.
     *
     * @return 꺼낸 개수
     */
    public int take(Player player, Material item, int stacks) {
        int taken = 0;
        for (int i = 0; i < stacks; i++) {
            int amount = capital.take(item, item.getMaxStackSize());
            if (amount == 0) {
                break;
            }
            int left = player.getInventory().addItem(new ItemStack(item, amount)).values().stream()
                    .mapToInt(ItemStack::getAmount).sum();
            taken += amount - left;
            if (left > 0) {
                capital.restock(item, left);
                break;
            }
        }
        if (taken > 0) {
            log(player, "꺼냄", item, taken);
            changed();
        }
        return taken;
    }

    /** 보관함의 slot에 있는 남은 재료를 창고에 돌려놓는다. */
    public boolean putBack(Player player, int slot) {
        ItemStack item = player.getInventory().getItem(slot);
        if (!Hand.isPlain(item) || !capital.putBack(item.getType(), item.getAmount())) {
            return false;
        }
        log(player, "돌려놓음", item.getType(), item.getAmount());
        player.getInventory().setItem(slot, null);
        changed();
        return true;
    }

    /** 재료가 사라졌을 때 누가 가져갔는지 알 수 있게 서버 로그에 남긴다. */
    private void log(Player player, String action, Material item, int amount) {
        plugin.getLogger().info("[창고] " + player.getName() + " " + action + ": " + item.name() + " x" + amount);
    }

    /** 모자란 재료를 모두 채운다. 관리자가 시험하거나 진행을 도울 때 쓴다. @return 채울 것이 있었으면 true */
    public boolean fill(Player admin) {
        Goal goal = capital.current();
        if (capital.phase() != Phase.GATHERING) {
            return false;
        }
        for (Need need : goal.needs()) {
            capital.donate(need, need.items().getFirst(), capital.remaining(goal, need), admin.getUniqueId(), admin.getName());
        }
        announceGathered(goal);
        changed();
        return true;
    }

    /** 짓던 건물을 완공하고 축제를 연다. @return 짓는 중이었으면 true */
    public boolean complete() {
        Goal goal = capital.complete();
        if (goal == null) {
            return false;
        }
        festival.celebrate(goal, capital.donors(goal), capital.current());
        goal.commands().forEach(command -> Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command));
        changed();
        return true;
    }

    private void changed() {
        onChange.run();
        file.changed();
    }
}

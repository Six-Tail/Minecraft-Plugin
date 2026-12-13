package kr.kkori.rpg.activity;

import kr.kkori.rpg.Chance;
import kr.kkori.rpg.Growth;
import kr.kkori.rpg.RpgSettings;
import kr.kkori.rpg.profile.Field;
import kr.kkori.rpg.profile.Profile;
import kr.kkori.rpg.profile.ProfileService;
import kr.kkori.rpg.profile.Talent;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.FurnaceExtractEvent;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.view.AnvilView;

import java.util.Arrays;
import java.util.List;

/** 제작과 제련의 경험치와 특성 */
public final class CraftListener implements Listener {

    private final ProfileService profiles;
    private final RpgSettings settings;
    private final ActivityExp activity;
    private final Growth growth;
    private final Chance chance;

    public CraftListener(ProfileService profiles, RpgSettings settings, ActivityExp activity,
                         Growth growth, Chance chance) {
        this.profiles = profiles;
        this.settings = settings;
        this.activity = activity;
        this.growth = growth;
        this.chance = chance;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onCraft(CraftItemEvent event) {
        ItemStack result = event.getCurrentItem();
        if (!(event.getWhoClicked() instanceof Player player) || result == null || result.isEmpty()) {
            return;
        }
        long expPerItem = activity.crafted(result.getType());
        // 염색이나 수리처럼 같은 아이템을 다시 만드는 제작은 무한히 반복할 수 있어 제외한다
        boolean remade = Arrays.stream(event.getInventory().getMatrix())
                .anyMatch(item -> item != null && item.getType() == result.getType());
        int crafts = expPerItem > 0 && !remade ? craftCount(event, player, result) : 0;
        if (crafts == 0) {
            return;
        }
        Profile profile = profiles.get(player.getUniqueId());
        refund(event, player, profile, crafts);
        if (result.getType().getMaxDurability() > 0 && !result.containsEnchantment(Enchantment.UNBREAKING)
                && chance.roll(settings.effect(profile, Talent.MASTERWORK))) {
            ItemStack improved = result.clone();
            improved.addUnsafeEnchantment(Enchantment.UNBREAKING, 1);
            event.setCurrentItem(improved);
        }
        addExp(player, profile, expPerItem * result.getAmount() * crafts);
    }

    /** 이번 클릭으로 제작되는 횟수. Shift+클릭은 재료와 빈 공간이 허락하는 만큼 만든다. */
    private static int craftCount(CraftItemEvent event, Player player, ItemStack result) {
        if (event.getAction() == InventoryAction.NOTHING) {
            return 0;
        }
        if (!event.isShiftClick()) {
            return 1;
        }
        int byIngredients = Arrays.stream(event.getInventory().getMatrix())
                .filter(item -> item != null && !item.isEmpty()).mapToInt(ItemStack::getAmount).min().orElse(0);
        int space = 0;
        for (ItemStack slot : player.getInventory().getStorageContents()) {
            if (slot == null || slot.isEmpty()) {
                space += result.getMaxStackSize();
            } else if (slot.isSimilar(result)) {
                space += Math.max(0, result.getMaxStackSize() - slot.getAmount());
            }
        }
        return Math.min(byIngredients, space / result.getAmount());
    }

    /** 제작 한 번마다 확률을 따져 재료 중 하나를 돌려준다. 빈 통이 남는 재료(우유 양동이 등)는 복사되므로 제외한다. */
    private void refund(CraftItemEvent event, Player player, Profile profile, int crafts) {
        double percent = settings.bonus(profile, Field.CRAFTING) + settings.effect(profile, Talent.THRIFT);
        int refunds = chance.count(crafts, percent);
        if (refunds == 0) {
            return;
        }
        List<ItemStack> ingredients = Arrays.stream(event.getInventory().getMatrix())
                .filter(item -> item != null && !item.isEmpty()
                        && item.getType().getCraftingRemainingItem() == null)
                .map(ItemStack::asOne).toList();
        if (ingredients.isEmpty()) {
            return;
        }
        for (int i = 0; i < refunds; i++) {
            give(player, ingredients.get(chance.below(ingredients.size())));
        }
    }

    @EventHandler
    public void onSmelt(FurnaceExtractEvent event) {
        Player player = event.getPlayer();
        Profile profile = profiles.get(player.getUniqueId());
        long expPerItem = activity.smelted(event.getItemType());
        if (expPerItem == 0) {
            return;
        }
        int extra = chance.count(event.getItemAmount(), settings.effect(profile, Talent.SMELTER));
        if (extra > 0) {
            give(player, new ItemStack(event.getItemType(), extra));
        }
        addExp(player, profile, expPerItem * event.getItemAmount());
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onAnvil(PrepareAnvilEvent event) {
        AnvilView view = event.getView();
        double discount = settings.effect(profiles.get(view.getPlayer().getUniqueId()), Talent.REPAIRER) / 100;
        if (discount > 0 && view.getRepairCost() > 1) {
            view.setRepairCost(Math.max(1, (int) Math.round(view.getRepairCost() * (1 - discount))));
        }
    }

    private void addExp(Player player, Profile profile, long exp) {
        double bonus = settings.effect(profile, Talent.SCHOLAR) / 100;
        growth.addExp(player, Field.CRAFTING, Math.round(exp * (1 + bonus)), "");
    }

    private static void give(Player player, ItemStack item) {
        player.getInventory().addItem(item).values()
                .forEach(left -> player.getWorld().dropItemNaturally(player.getLocation(), left));
    }
}

package kr.kkori.rpg.activity;

import kr.kkori.rpg.Chance;
import kr.kkori.rpg.Growth;
import kr.kkori.rpg.RpgSettings;
import kr.kkori.rpg.Text;
import kr.kkori.rpg.profile.Field;
import kr.kkori.rpg.profile.Profile;
import kr.kkori.rpg.profile.ProfileService;
import kr.kkori.rpg.profile.Talent;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.entity.FishHook;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** 채광과 채집의 경험치와 특성 */
public final class GatherListener implements Listener {

    private static final Map<Material, Material> SMELTED = Map.of(
            Material.RAW_IRON, Material.IRON_INGOT,
            Material.RAW_GOLD, Material.GOLD_INGOT,
            Material.RAW_COPPER, Material.COPPER_INGOT);

    private static final Map<Material, Material> SEEDS = Map.of(
            Material.WHEAT, Material.WHEAT_SEEDS,
            Material.CARROTS, Material.CARROT,
            Material.POTATOES, Material.POTATO,
            Material.BEETROOTS, Material.BEETROOT_SEEDS,
            Material.NETHER_WART, Material.NETHER_WART);

    /** 보석 탐지로 나오는 광물. 많이 적힌 것일수록 자주 나온다. */
    private static final List<Material> GEMS = List.of(
            Material.COAL, Material.COAL, Material.COAL, Material.COAL, Material.COAL,
            Material.RAW_IRON, Material.RAW_IRON, Material.RAW_IRON, Material.RAW_IRON,
            Material.RAW_COPPER, Material.RAW_COPPER, Material.RAW_COPPER,
            Material.REDSTONE, Material.REDSTONE, Material.LAPIS_LAZULI, Material.LAPIS_LAZULI,
            Material.RAW_GOLD, Material.RAW_GOLD, Material.EMERALD, Material.DIAMOND);

    private final Plugin plugin;
    private final ProfileService profiles;
    private final RpgSettings settings;
    private final ActivityExp activity;
    private final PlacedBlocks placed;
    private final Growth growth;
    private final Chance chance;

    /** 방금 캔 자연 블록. 바로 이어지는 드롭 이벤트에서 확인한다. */
    private Block naturalBlock;
    /** 놓은 블록 안내를 이미 본 플레이어 */
    private final Set<UUID> hinted = new HashSet<>();

    public GatherListener(Plugin plugin, ProfileService profiles, RpgSettings settings, ActivityExp activity,
                          PlacedBlocks placed, Growth growth, Chance chance) {
        this.plugin = plugin;
        this.profiles = profiles;
        this.settings = settings;
        this.activity = activity;
        this.placed = placed;
        this.growth = growth;
        this.chance = chance;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        boolean wasPlaced = activity.mustBeNatural(event.getBlock().getType()) && placed.remove(event.getBlock());
        naturalBlock = wasPlaced ? null : event.getBlock();
        Player player = event.getPlayer();
        if (wasPlaced && player.getGameMode() == GameMode.SURVIVAL && hinted.add(player.getUniqueId())) {
            Text.send(player, "<#FFD76A>● <white>직접 놓은 블록은 경험치를 주지 않습니다. <#8A8A99>자연에서 생긴 블록을 캐 보세요.");
        }
    }

    // 맞는 도구로 캐서 실제로 아이템이 나왔을 때만 호출되므로, 경험치도 여기서 준다
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDrop(BlockDropItemEvent event) {
        boolean natural = event.getBlock().equals(naturalBlock);
        naturalBlock = null;
        if (!natural || event.getItems().isEmpty()) {
            return;
        }
        Player player = event.getPlayer();
        Profile profile = profiles.get(player.getUniqueId());
        BlockState state = event.getBlockState();
        Material type = state.getType();

        long miningExp = activity.mining(type);
        long cropExp = activity.crop(state.getBlockData());
        long plantExp = activity.plant(type);
        long logExp = activity.log(type);
        if (miningExp > 0) {
            mine(event, player, profile, type);
            growth.addExp(player, Field.MINING, miningExp, "");
        } else if (cropExp > 0) {
            if (chance.roll(settings.effect(profile, Talent.REPLANT))) {
                replant(event.getItems(), event.getBlock(), type);
            }
            doubleDrops(event.getItems(), gatheringChance(profile, Talent.HARVEST));
            growth.addExp(player, Field.GATHERING, cropExp, "");
        } else if (plantExp > 0) {
            doubleDrops(event.getItems(), gatheringChance(profile, Talent.HARVEST));
            growth.addExp(player, Field.GATHERING, plantExp, "");
        } else if (logExp > 0) {
            doubleDrops(event.getItems(), gatheringChance(profile, Talent.LUMBERJACK));
            growth.addExp(player, Field.GATHERING, logExp, "");
        }
    }

    private void mine(BlockDropItemEvent event, Player player, Profile profile, Material type) {
        for (Item item : event.getItems()) {
            ItemStack stack = item.getItemStack();
            Material ingot = SMELTED.get(stack.getType());
            if (ingot != null && chance.roll(settings.effect(profile, Talent.AUTO_SMELT))) {
                item.setItemStack(new ItemStack(ingot, stack.getAmount()));
            }
        }
        doubleDrops(event.getItems(),
                settings.bonus(profile, Field.MINING) + settings.effect(profile, Talent.RICH_VEIN));
        if (Tag.BASE_STONE_OVERWORLD.isTagged(type) && chance.roll(settings.effect(profile, Talent.GEM_FINDER))) {
            player.getWorld().dropItemNaturally(event.getBlock().getLocation().toCenterLocation(),
                    new ItemStack(GEMS.get(chance.below(GEMS.size()))));
        }
    }

    private double gatheringChance(Profile profile, Talent talent) {
        return settings.bonus(profile, Field.GATHERING) + settings.effect(profile, talent);
    }

    private void doubleDrops(List<Item> items, double percent) {
        if (!chance.roll(percent)) {
            return;
        }
        for (Item item : items) {
            ItemStack stack = item.getItemStack();
            stack.setAmount(Math.min(stack.getAmount() * 2, stack.getMaxStackSize()));
            item.setItemStack(stack);
        }
    }

    /** 수확물에서 씨앗 하나를 써서 같은 자리에 다시 심는다. */
    private void replant(List<Item> items, Block block, Material crop) {
        Material seed = SEEDS.get(crop);
        if (seed == null || !takeOne(items, seed)) {
            return;
        }
        Material soil = crop == Material.NETHER_WART ? Material.SOUL_SAND : Material.FARMLAND;
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (block.isEmpty() && block.getRelative(0, -1, 0).getType() == soil) {
                block.setType(crop);
            } else {
                block.getWorld().dropItemNaturally(block.getLocation().toCenterLocation(), new ItemStack(seed));
            }
        });
    }

    private static boolean takeOne(List<Item> items, Material type) {
        for (Iterator<Item> iterator = items.iterator(); iterator.hasNext(); ) {
            Item item = iterator.next();
            ItemStack stack = item.getItemStack();
            if (stack.getType() == type) {
                if (stack.getAmount() == 1) {
                    iterator.remove();
                } else {
                    stack.setAmount(stack.getAmount() - 1);
                    item.setItemStack(stack);
                }
                return true;
            }
        }
        return false;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFish(PlayerFishEvent event) {
        Player player = event.getPlayer();
        Profile profile = profiles.get(player.getUniqueId());
        if (event.getState() == PlayerFishEvent.State.FISHING) {
            double scale = Math.max(0.1, 1 - settings.effect(profile, Talent.ANGLER) / 100);
            FishHook hook = event.getHook();
            hook.setWaitTime((int) (hook.getMinWaitTime() * scale), (int) (hook.getMaxWaitTime() * scale));
        } else if (event.getState() == PlayerFishEvent.State.CAUGHT_FISH && event.getCaught() instanceof Item caught) {
            if (Tag.ITEMS_FISHES.isTagged(caught.getItemStack().getType())) { // 보물은 복사하지 않음
                doubleDrops(List.of(caught), settings.bonus(profile, Field.GATHERING));
            }
            growth.addExp(player, Field.GATHERING, activity.fish(), "");
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onToolDamage(PlayerItemDamageEvent event) {
        Profile profile = profiles.get(event.getPlayer().getUniqueId());
        if (Tag.ITEMS_PICKAXES.isTagged(event.getItem().getType())
                && chance.roll(settings.effect(profile, Talent.TOOL_CARE))) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onEat(FoodLevelChangeEvent event) {
        int gained = event.getFoodLevel() - event.getEntity().getFoodLevel();
        if (event.getItem() == null || gained <= 0) {
            return;
        }
        double bonus = settings.effect(profiles.get(event.getEntity().getUniqueId()), Talent.GOURMET) / 100;
        event.setFoodLevel(Math.min(20, event.getFoodLevel() + (int) Math.round(gained * bonus)));
    }
}

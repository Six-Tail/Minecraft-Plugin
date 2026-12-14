package kr.kkori.rpg.gear;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.RecipeChoice.MaterialChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** 대검, 단검, 지팡이의 제작법. 네더라이트는 대장장이 작업대에서 다이아몬드 무기를 강화해 얻는다. */
public final class WeaponRecipes implements Listener {

    private static final Map<Material, MaterialChoice> INGREDIENTS = Map.of(
            Material.STONE_SWORD, new MaterialChoice(Material.COBBLESTONE, Material.COBBLED_DEEPSLATE, Material.BLACKSTONE),
            Material.COPPER_SWORD, new MaterialChoice(Material.COPPER_INGOT),
            Material.IRON_SWORD, new MaterialChoice(Material.IRON_INGOT),
            Material.GOLDEN_SWORD, new MaterialChoice(Material.GOLD_INGOT),
            Material.DIAMOND_SWORD, new MaterialChoice(Material.DIAMOND));

    private final List<NamespacedKey> keys = new ArrayList<>();

    public WeaponRecipes(Plugin plugin, GearItems items) {
        INGREDIENTS.forEach((sword, ingredient) -> {
            for (WeaponKind kind : WeaponKind.values()) {
                if (kind.isCustom()) {
                    add(plugin, items, kind, sword, ingredient);
                }
            }
        });
    }

    private void add(Plugin plugin, GearItems items, WeaponKind kind, Material sword, MaterialChoice ingredient) {
        NamespacedKey key = new NamespacedKey(plugin, kind.model(sword));
        ShapedRecipe recipe = new ShapedRecipe(key, items.create(kind, sword));
        switch (kind) {
            case GREATSWORD -> recipe.shape(" M ", "MMM", " S ");
            case DAGGER -> recipe.shape(" M", "S ");
            case STAFF -> {
                recipe.shape(" MA", " SM", "S  ");
                recipe.setIngredient('A', Material.AMETHYST_SHARD);
            }
            default -> throw new IllegalArgumentException(kind.key());
        }
        recipe.setIngredient('M', ingredient);
        recipe.setIngredient('S', Material.STICK);
        recipe.setGroup("rpg_" + kind.key());
        plugin.getServer().addRecipe(recipe);
        keys.add(key);
    }

    /** 제작법 책에서 찾을 수 있게 한다. */
    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        player.discoverRecipes(keys);
    }
}

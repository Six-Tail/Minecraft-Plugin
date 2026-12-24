package kr.kkori.rpg.reset;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import kr.kkori.rpg.Chance;
import kr.kkori.rpg.Growth;
import kr.kkori.rpg.Text;
import kr.kkori.rpg.combat.Rewards;
import kr.kkori.rpg.profile.Field;
import kr.kkori.rpg.profile.Profile;
import kr.kkori.rpg.profile.ProfileService;
import kr.kkori.rpg.profile.Stat;
import kr.kkori.rpg.skill.SkillListener;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** 초기화 두루마리 한 종류. 들고 우클릭해 확인하면 투자한 포인트를 돌려받고 한 장이 사라진다. */
@SuppressWarnings("UnstableApiUsage") // 대화상자 API가 아직 실험 단계
public final class ResetScroll implements Listener {

    private static final int WIDTH = 260;

    private final ScrollKind kind;
    private final Plugin plugin;
    private final boolean images;
    private final Growth growth;
    private final ProfileService profiles;
    private final Rewards rewards;
    private final Chance chance;
    private final NamespacedKey key;
    private final boolean craftable;
    /** 떨어뜨리는 몬스터와 확률(%) */
    private final Map<EntityType, Double> drops = new HashMap<>();

    /** @param images 리소스팩의 두루마리 그림을 쓸지 */
    public ResetScroll(ScrollKind kind, Plugin plugin, ConfigurationSection config, boolean images, Growth growth,
                       ProfileService profiles, Rewards rewards, Chance chance) {
        this.kind = kind;
        this.plugin = plugin;
        this.images = images;
        this.growth = growth;
        this.profiles = profiles;
        this.rewards = rewards;
        this.chance = chance;
        key = new NamespacedKey(plugin, kind.key());
        craftable = config.getBoolean(kind.path() + ".craftable");
        ConfigurationSection section = config.getConfigurationSection(kind.path() + ".drops");
        for (String name : section == null ? List.<String>of() : section.getKeys(false)) {
            NamespacedKey id = NamespacedKey.fromString(name.toLowerCase(Locale.ROOT));
            EntityType type = id == null ? null : Registry.ENTITY_TYPE.get(id);
            if (type == null) {
                plugin.getLogger().warning("config.yml의 " + kind.path() + ".drops에 알 수 없는 몬스터가 있습니다: " + name);
            } else {
                drops.put(type, section.getDouble(name));
            }
        }
    }

    ScrollKind kind() {
        return kind;
    }

    public ItemStack create(int amount) {
        // 만회 나침반은 우클릭해도 아무 일이 없고, 다른 아이템의 재료로도 쓰이지 않는다
        ItemStack item = new ItemStack(Material.RECOVERY_COMPASS);
        item.editMeta(meta -> {
            meta.getPersistentDataContainer().set(key, PersistentDataType.BOOLEAN, true);
            meta.itemName(Text.of("<" + kind.color() + ">" + kind.label()));
            List<Component> lore = new ArrayList<>();
            kind.description().forEach(line -> lore.add(Text.item("<#8A8A99>" + line)));
            lore.add(Component.empty());
            lore.add(Text.item("<#6EC6FF>▶ 들고 우클릭하여 사용"));
            meta.lore(lore);
            meta.setMaxStackSize(16);
            if (images) {
                meta.setItemModel(new NamespacedKey("kkori", kind.key()));
            }
        });
        item.setAmount(amount);
        return item;
    }

    boolean isScroll(ItemStack item) {
        return item != null && item.getType() == Material.RECOVERY_COMPASS && item.getPersistentDataContainer().has(key);
    }

    public void addRecipe() {
        if (craftable) {
            plugin.getServer().addRecipe(new ShapedRecipe(key, create(1)).shape("ADA", "GPG", "ADA")
                    .setIngredient('A', Material.AMETHYST_SHARD).setIngredient('D', kind.gem())
                    .setIngredient('G', Material.GOLD_INGOT).setIngredient('P', Material.PAPER));
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        if (craftable) {
            event.getPlayer().discoverRecipe(key);
        }
    }

    // 허공을 클릭한 이벤트는 처음부터 취소된 상태로 오므로 ignoreCancelled를 쓰지 않는다
    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() == EquipmentSlot.HAND && event.getAction().isRightClick() && isScroll(event.getItem())
                && event.useItemInHand() != Event.Result.DENY && !SkillListener.opensBlock(event)) {
            event.setCancelled(true);
            ask(event.getPlayer());
        }
    }

    private void ask(Player player) {
        Profile profile = profiles.get(player.getUniqueId());
        List<Field> fields = Arrays.stream(Field.values()).filter(field -> profile.spentTalentPoints(field) > 0).toList();
        if (kind == ScrollKind.STATS ? profile.spentStatPoints() == 0 : fields.isEmpty()) {
            Text.send(player, Text.FAIL + "초기화할 " + (kind == ScrollKind.STATS ? "스탯이" : "특성이") + " 없습니다.");
            return;
        }
        player.playSound(player.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, 0.8f, 0.8f);
        ActionButton cancel = ActionButton.builder(Component.text("취소")).width(120).build();
        if (kind == ScrollKind.STATS) {
            Component body = Component.empty();
            for (Stat stat : Stat.values()) {
                body = body.append(Text.of("<" + stat.color() + ">%s <white>%s   ", stat.label(), profile.stat(stat)));
            }
            body = body.appendNewline().appendNewline()
                    .append(Text.of("모두 0으로 되돌리고 <#6BE585>%s점<white>을 돌려받습니다.", profile.spentStatPoints()));
            show(player, "스탯을 초기화할까요?", body,
                    DialogType.confirmation(button("<" + kind.color() + ">초기화", () -> use(player, null)), cancel));
        } else {
            List<ActionButton> buttons = fields.stream().map(field -> button("<" + field.color() + ">" + field.label()
                    + " <white>" + profile.spentTalentPoints(field) + "점", () -> use(player, field))).toList();
            show(player, "어느 분야의 특성을 초기화할까요?", Text.of("고른 분야의 특성만 초기화하고 적힌 만큼 돌려받습니다."),
                    DialogType.multiAction(buttons, cancel, 2));
        }
    }

    private void show(Player player, String title, Component body, DialogType type) {
        Component note = Text.of("<#8A8A99>두루마리 한 장이 사라집니다.");
        DialogBase base = DialogBase.builder(Text.of("<" + kind.color() + ">" + title)).pause(false)
                .afterAction(DialogBase.DialogAfterAction.CLOSE)
                .body(List.of(DialogBody.plainMessage(body.appendNewline().append(note), WIDTH))).build();
        player.showDialog(Dialog.create(factory -> factory.empty().base(base).type(type)));
    }

    private ActionButton button(String label, Runnable action) {
        return ActionButton.builder(Text.of(label)).width(120).action(DialogAction.customClick(
                (view, audience) -> plugin.getServer().getScheduler().runTask(plugin, action),
                ClickCallback.Options.builder().uses(1).lifetime(Duration.ofMinutes(5)).build())).build();
    }

    /**
     * 창이 떠 있는 동안 두루마리를 버렸거나 투자한 포인트가 바뀌었을 수 있으므로 다시 확인한다.
     *
     * @param field 특성을 초기화할 분야. 스탯이면 null
     */
    void use(Player player, Field field) {
        Profile profile = profiles.get(player.getUniqueId());
        int points = field == null ? profile.spentStatPoints() : profile.spentTalentPoints(field);
        if (!player.isOnline() || player.isDead() || points == 0) {
            return;
        }
        if (!takeOne(player.getInventory())) {
            Text.send(player, Text.FAIL + "%s가 없습니다.", kind.label());
            return;
        }
        if (field == null) {
            growth.resetStats(player);
        } else {
            growth.resetTalents(player, field);
        }
        Location center = player.getLocation().add(0, 1, 0);
        player.getWorld().spawnParticle(Particle.REVERSE_PORTAL, center, 60, 0.4, 0.7, 0.4, 0.08);
        player.getWorld().spawnParticle(Particle.END_ROD, center, 20, 0.4, 0.7, 0.4, 0.05);
        player.getWorld().playSound(center, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 0.7f);
        player.getWorld().playSound(center, Sound.BLOCK_ENCHANTMENT_TABLE_USE, 0.8f, 0.8f);
        String what = field == null ? "스탯을" : field.label() + " 특성을";
        String command = field == null ? "/스탯" : "/특성 " + field.label();
        Text.send(player, "<" + kind.color() + ">✦ <white>" + what + " 초기화했습니다. <#6BE585>%s점<white>을 다시 투자할 수 있습니다.  "
                + "<click:run_command:'" + command + "'><hover:show_text:'눌러서 열기'><#FFD76A>[다시 투자]</hover></click>", points);
    }

    /** 손에 든 것부터 한 장을 없앤다. */
    private boolean takeOne(PlayerInventory inventory) {
        if (takeOne(inventory, inventory.getHeldItemSlot())) {
            return true;
        }
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            if (takeOne(inventory, slot)) {
                return true;
            }
        }
        return false;
    }

    private boolean takeOne(PlayerInventory inventory, int slot) {
        ItemStack item = inventory.getItem(slot);
        if (!isScroll(item)) {
            return false;
        }
        inventory.setItem(slot, item.getAmount() > 1 ? item.asQuantity(item.getAmount() - 1) : null);
        return true;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onKill(EntityDeathEvent event) {
        Player killer = event.getEntity().getKiller();
        Double percent = drops.get(event.getEntityType());
        if (killer == null || percent == null || !chance.roll(percent * rewards.multiplier(event.getEntity()))) {
            return;
        }
        ItemStack item = create(1);
        killer.getWorld().dropItem(killer.getLocation(), item); // 엔더 드래곤처럼 공중에서 죽어도 잃지 않게 한다
        killer.sendMessage(Text.of("<" + kind.color() + ">◆ %s 발견!  ", kind.label()).append(item.displayName()));
        killer.playSound(killer.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 1.2f);
    }
}

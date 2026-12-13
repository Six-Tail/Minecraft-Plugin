package kr.kkori.rpg.ui;

import kr.kkori.rpg.Growth;
import kr.kkori.rpg.RpgSettings;
import kr.kkori.rpg.Text;
import kr.kkori.rpg.combat.StatEffects;
import kr.kkori.rpg.profile.Profile;
import kr.kkori.rpg.profile.ProfileService;
import kr.kkori.rpg.profile.Stat;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** /스탯 창. 클릭하면 1포인트, Shift+클릭하면 10포인트를 투자한다. */
public final class StatMenu implements Listener {

    private static final int SIZE = 36;
    private static final int SUMMARY_SLOT = 4;
    private static final Map<Integer, Stat> STAT_SLOTS = Map.of(
            19, Stat.STRENGTH, 21, Stat.VITALITY, 23, Stat.AGILITY, 25, Stat.LUCK);

    private static final class Holder implements InventoryHolder {

        private Inventory inventory;

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    private final ProfileService profiles;
    private final RpgSettings settings;
    private final Growth growth;

    public StatMenu(ProfileService profiles, RpgSettings settings, Growth growth) {
        this.profiles = profiles;
        this.settings = settings;
        this.growth = growth;
    }

    public void open(Player player) {
        Holder holder = new Holder();
        holder.inventory = Bukkit.createInventory(holder, SIZE, Text.of("<#3A3A46>스탯"));
        ItemStack background = named(Material.BLACK_STAINED_GLASS_PANE, Component.empty(), List.of());
        for (int slot = 0; slot < SIZE; slot++) {
            holder.inventory.setItem(slot, background);
        }
        render(player, holder.inventory);
        player.openInventory(holder.inventory);
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        Inventory menu = event.getView().getTopInventory();
        if (!(menu.getHolder(false) instanceof Holder)) {
            return;
        }
        event.setCancelled(true);
        Stat stat = event.getClickedInventory() == menu ? STAT_SLOTS.get(event.getSlot()) : null;
        if (stat == null || !(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (growth.invest(player, stat, event.isShiftClick() ? 10 : 1) > 0) {
            player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.5f, 1.4f);
            render(player, menu);
        } else {
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.6f, 0.7f);
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder(false) instanceof Holder) {
            event.setCancelled(true);
        }
    }

    private void render(Player player, Inventory menu) {
        Profile profile = profiles.get(player.getUniqueId());
        int available = profiles.availablePoints(profile);
        menu.setItem(SUMMARY_SLOT, summary(player, profile, available));
        STAT_SLOTS.forEach((slot, stat) -> menu.setItem(slot, statItem(stat, profile, available)));
    }

    private ItemStack summary(Player player, Profile profile, int available) {
        boolean max = profiles.isMaxLevel(profile);
        long needed = settings.expToNext(profile.level());
        ItemStack item = named(Material.PLAYER_HEAD,
                Text.item("<gradient:#FFD76A:#FF8A3D>%s", player.getName()),
                List.of(
                        Component.empty(),
                        Text.item("<#8A8A99>레벨      <#FFD76A>%s", profile.level()),
                        Text.item("<#8A8A99>경험치    <white>%s", max ? "MAX" : "%,d / %,d".formatted(profile.exp(), needed)),
                        Text.item(Text.bar(max ? 1 : (double) profile.exp() / needed, 20)),
                        Text.item("<#8A8A99>최대 체력 <#6BE585>%s", Text.number(StatEffects.maxHealth(player))),
                        Component.empty(),
                        Text.item("<#8A8A99>남은 포인트  <#6BE585>%s", available)));
        item.editMeta(SkullMeta.class, meta -> meta.setOwningPlayer(player));
        return item;
    }

    private ItemStack statItem(Stat stat, Profile profile, int available) {
        int points = profile.stat(stat);
        boolean full = points >= settings.maxStat();
        List<Component> lore = new ArrayList<>();
        lore.add(Component.empty());
        lore.add(Text.item("<#8A8A99>%s  <white>+%s%s", stat.effect(),
                Text.number(settings.effect(stat, points)), stat.unit()));
        if (!full) {
            lore.add(Text.item("<#8A8A99>다음 포인트  <#B8B8C8>+%s%s",
                    Text.number(settings.effect(stat, points + 1)), stat.unit()));
        }
        lore.add(Component.empty());
        if (full) {
            lore.add(Text.item("<#FFD76A>최대로 투자했습니다"));
        } else if (available > 0) {
            lore.add(Text.item("<#6EC6FF>▶ 클릭 <white>+1   <#6EC6FF>Shift+클릭 <white>+10"));
        } else {
            lore.add(Text.item("<#6E6E80>남은 포인트가 없습니다"));
        }
        return named(stat.icon(), Text.item("<" + stat.color() + ">%s <white>%s <#6E6E80>/ %s",
                stat.label(), points, settings.maxStat()), lore);
    }

    private static ItemStack named(Material material, Component name, List<Component> lore) {
        ItemStack item = new ItemStack(material);
        item.editMeta(meta -> {
            meta.displayName(name);
            meta.lore(lore);
            meta.setHideTooltip(lore.isEmpty());
        });
        return item;
    }
}

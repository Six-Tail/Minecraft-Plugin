package kr.kkori.economy;

import kr.kkori.economy.api.EconomyResult;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.List;

/** 화폐 아이템(동전, 지폐, 수표) 발행과 입금. 모양은 금액에 따라 바뀐다. 금액은 아이템의 PDC에 저장해 이름만 바꾼 종이로 위조할 수 없다. */
public final class Checks {

    private final NamespacedKey amountKey;
    private final EconomyService economy;
    private final CashDesigns designs;
    private final boolean useModels;

    public Checks(Plugin plugin, EconomyService economy, CashDesigns designs, boolean useModels) {
        this.amountKey = new NamespacedKey(plugin, "check_amount");
        this.economy = economy;
        this.designs = designs;
        this.useModels = useModels;
    }

    public boolean isCheck(ItemStack item) {
        return amountOf(item) > 0;
    }

    /** 수표가 아니면 0 */
    private long amountOf(ItemStack item) {
        if (item == null || item.getType() != Material.PAPER) {
            return 0;
        }
        long amount = item.getPersistentDataContainer().getOrDefault(amountKey, PersistentDataType.LONG, 0L);
        return amount <= Settings.HARD_LIMIT ? amount : 0;
    }

    public void issue(Player player, long amount) {
        PlayerInventory inventory = player.getInventory();
        if (inventory.firstEmpty() == -1) {
            Msg.send(player, Msg.FAIL + "인벤토리가 가득 찼습니다. 공간을 만든 후 다시 시도하세요.");
            return;
        }
        EconomyResult result = economy.withdraw(player.getUniqueId(), amount, "수표 발행");
        if (!result.isSuccess()) {
            Msg.sendFailure(player, result);
            sendBalance(player);
            return;
        }
        inventory.addItem(create(amount, player.getName()));
        Msg.send(player, Msg.OK + Msg.MONEY + " %s 발행했습니다.", economy.format(amount), designs.of(amount).asObject());
        sendBalance(player);
    }

    /** 손에 든 수표 한 장을 입금한다. */
    public void redeemHeld(Player player) {
        ItemStack held = player.getInventory().getItemInMainHand();
        long amount = amountOf(held);
        EconomyResult result = economy.deposit(player.getUniqueId(), amount, "수표 입금");
        if (!result.isSuccess()) {
            Msg.sendFailure(player, result); // 수표는 그대로 둔다
            return;
        }
        player.getInventory().setItemInMainHand(held.getAmount() > 1 ? held.asQuantity(held.getAmount() - 1) : null);
        Msg.send(player, Msg.OK + Msg.MONEY + " %s 입금했습니다.", economy.format(amount), designs.of(amount).asObject());
        sendBalance(player);
    }

    /** 인벤토리의 모든 수표를 칸 단위로 입금한다. 한도를 넘는 칸은 남겨 둔다. */
    public void redeemAll(Player player) {
        PlayerInventory inventory = player.getInventory();
        ItemStack[] contents = inventory.getContents();
        long total = 0;
        int redeemed = 0;
        int rejected = 0;
        for (int slot = 0; slot < contents.length; slot++) {
            ItemStack item = contents[slot];
            if (!isCheck(item)) {
                continue;
            }
            long amount = amountOf(item) * item.getAmount(); // 최대 9천조 × 99장이므로 long 범위 안
            if (economy.deposit(player.getUniqueId(), amount, "수표 입금").isSuccess()) {
                inventory.setItem(slot, null);
                total += amount;
                redeemed += item.getAmount();
            } else {
                rejected += item.getAmount();
            }
        }
        if (redeemed == 0 && rejected == 0) {
            Msg.send(player, Msg.FAIL + "가지고 있는 화폐가 없습니다. <#8A8A99>%s으로 발행할 수 있습니다.", "/수표 <금액>");
            return;
        }
        if (redeemed > 0) {
            Msg.send(player, Msg.OK + "화폐 %s개, 총 " + Msg.MONEY + "을 입금했습니다.", redeemed, economy.format(total));
        }
        if (rejected > 0) {
            Msg.send(player, Msg.FAIL + "화폐 %s개는 최대 보유 잔고를 넘어서 입금하지 못했습니다.", rejected);
        }
        sendBalance(player);
    }

    private void sendBalance(Player player) {
        Msg.send(player, "  <#8A8A99>잔고 <#FFD76A>%s", economy.format(economy.getBalance(player.getUniqueId())));
    }

    private ItemStack create(long amount, String issuer) {
        CashDesigns.Design design = designs.of(amount);
        ItemStack item = new ItemStack(Material.PAPER);
        item.editMeta(meta -> {
            meta.displayName(plain("<" + design.color() + ">%s <#FFD76A>%s", design.name(), economy.format(amount)));
            meta.lore(List.of(
                    Component.empty(),
                    plain("<#8A8A99>금액    <#FFD76A>%s", economy.format(amount)),
                    plain("<#8A8A99>발행인  <white>%s", issuer),
                    Component.empty(),
                    plain("<#6EC6FF>▶ 우클릭하여 입금")));
            // 리소스팩이 없는 클라이언트에서는 모델이 깨져 보이므로 RPG가 있을 때만 쓴다
            if (useModels && Bukkit.getPluginManager().isPluginEnabled("RPG")) {
                meta.setItemModel(design.model());
            } else {
                meta.setEnchantmentGlintOverride(true);
            }
            meta.getPersistentDataContainer().set(amountKey, PersistentDataType.LONG, amount);
        });
        return item;
    }

    private static Component plain(String template, Object... args) {
        return Msg.of(template, args).decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }
}

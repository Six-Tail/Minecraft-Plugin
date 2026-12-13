package kr.kkori.rpg.gear;

import kr.kkori.economy.api.EconomyApi;
import kr.kkori.rpg.Chance;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** 장비 강화. 장비는 보관함에 있는 채로 바뀌므로 도중에 사라지거나 복사되지 않는다. */
public final class Smith {

    public enum Outcome {
        SUCCESS, KEPT, DROPPED,
        /** 아래 결과는 돈을 받지 않는다. */
        NO_MONEY, UNAVAILABLE
    }

    private final GearItems items;
    private final GearSettings settings;
    private final EconomyApi economy;
    private final Chance chance;

    public Smith(GearItems items, GearSettings settings, EconomyApi economy, Chance chance) {
        this.items = items;
        this.settings = settings;
        this.economy = economy;
        this.chance = chance;
    }

    public GearItems items() {
        return items;
    }

    public boolean isMax(Gear gear) {
        return gear.level() >= settings.maxLevel();
    }

    /** 성공 확률 (%) */
    public double chance(Gear gear) {
        return settings.step(gear.level()).chance();
    }

    public long cost(Gear gear) {
        return Math.round(settings.step(gear.level()).cost() * settings.rarity(gear.rarity()).costMultiplier());
    }

    public String costText(Gear gear) {
        return economy.format(cost(gear));
    }

    public boolean canPay(Player player, Gear gear) {
        return economy.has(player.getUniqueId(), cost(gear));
    }

    /** 실패하면 단계가 떨어지는지 */
    public boolean canDrop(Gear gear) {
        return gear.level() > settings.safeLevel();
    }

    /**
     * @param slot     플레이어 보관함의 칸 번호
     * @param expected 화면에 보여 준 장비. 그 사이 다른 장비로 바뀌었으면 강화하지 않는다.
     */
    public Outcome enhance(Player player, int slot, Gear expected) {
        ItemStack item = player.getInventory().getItem(slot);
        Gear gear = items.read(item);
        if (gear == null || !gear.equals(expected) || isMax(gear)) {
            return Outcome.UNAVAILABLE;
        }
        long cost = cost(gear);
        if (cost > 0 && !economy.withdraw(player.getUniqueId(), cost, "장비 강화").isSuccess()) {
            return Outcome.NO_MONEY;
        }
        boolean success = chance.roll(chance(gear));
        if (!success && !canDrop(gear)) {
            return Outcome.KEPT;
        }
        items.write(item, gear.withLevel(gear.level() + (success ? 1 : -1)));
        player.getInventory().setItem(slot, item);
        return success ? Outcome.SUCCESS : Outcome.DROPPED;
    }
}

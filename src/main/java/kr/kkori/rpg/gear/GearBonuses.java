package kr.kkori.rpg.gear;

import kr.kkori.rpg.profile.ProfileService;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** 입고 있는 방어구와 들고 있는 무기의 능력치 합계. 레벨이 모자란 장비는 세지 않는다. */
public final class GearBonuses {

    private final GearItems items;
    private final GearSettings settings;
    private final ProfileService profiles;

    public GearBonuses(GearItems items, GearSettings settings, ProfileService profiles) {
        this.items = items;
        this.settings = settings;
        this.profiles = profiles;
    }

    public double of(Player player, GearStat stat) {
        return of(player, player.getInventory().getItemInMainHand(), stat);
    }

    /** @param weapon 공격에 쓴 무기. 화살은 맞았을 때가 아니라 쏠 때의 활을 넘긴다. 없으면 null */
    public double of(Player player, ItemStack weapon, GearStat stat) {
        int level = profiles.get(player.getUniqueId()).overall().level();
        double total = value(weapon, GearType.WEAPON, stat, level);
        for (ItemStack armor : player.getInventory().getArmorContents()) {
            total += value(armor, GearType.ARMOR, stat, level);
        }
        return total;
    }

    private double value(ItemStack item, GearType type, GearStat stat, int playerLevel) {
        if (GearType.of(item) != type || !items.isMarked(item)) {
            return 0;
        }
        Gear gear = items.read(item);
        WeaponKind kind = stat == GearStat.CRITICAL ? items.kind(item) : null;
        double base = kind != null && kind.isCustom() ? settings.weapon(kind).critical() : 0;
        return base + (playerLevel >= settings.rarity(gear.rarity()).requiredLevel() ? settings.total(gear, type, stat) : 0);
    }

    /** 이 장비의 능력치를 받으려면 필요한 종합 레벨. 이미 충분하면 0 */
    int missingLevel(Player player, ItemStack item) {
        if (!items.isMarked(item)) {
            return 0;
        }
        int required = settings.rarity(items.read(item).rarity()).requiredLevel();
        return profiles.get(player.getUniqueId()).overall().level() < required ? required : 0;
    }
}

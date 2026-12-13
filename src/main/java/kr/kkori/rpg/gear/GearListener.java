package kr.kkori.rpg.gear;

import io.papermc.paper.event.entity.EntityEquipmentChangedEvent;
import kr.kkori.rpg.Text;
import kr.kkori.rpg.combat.StatEffects;
import kr.kkori.rpg.profile.ProfileService;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.inventory.PrepareSmithingEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Arrays;

/** 장비를 바꿀 때 능력치를 다시 적용하고, 제작대와 대장장이 작업대에서 장비 정보를 지킨다. */
public final class GearListener implements Listener {

    private final GearItems items;
    private final GearBonuses bonuses;
    private final StatEffects effects;
    private final ProfileService profiles;

    public GearListener(GearItems items, GearBonuses bonuses, StatEffects effects, ProfileService profiles) {
        this.items = items;
        this.bonuses = bonuses;
        this.effects = effects;
        this.profiles = profiles;
    }

    @EventHandler
    public void onEquipmentChange(EntityEquipmentChangedEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        effects.apply(player, profiles.get(player.getUniqueId()));
        event.getEquipmentChanges().forEach((slot, change) -> {
            GearType type = GearType.of(change.newItem());
            boolean used = type == GearType.ARMOR ? slot.isArmor() : type == GearType.WEAPON && slot.isHand();
            int required = used ? bonuses.missingLevel(player, change.newItem()) : 0;
            if (required > 0) {
                player.sendActionBar(Text.of("<#FFC9C4>종합 레벨 <#FFD76A>%s<#FFC9C4>부터 이 장비의 능력치가 적용됩니다", required));
            }
        });
    }

    /** 제작대에서 같은 장비 둘을 합쳐 수리하면 등급과 강화가 사라지므로 막는다. */
    @EventHandler
    public void onPrepareCraft(PrepareItemCraftEvent event) {
        ItemStack result = event.getInventory().getResult();
        if (result != null && !result.isEmpty() && !items.isMarked(result)
                && Arrays.stream(event.getInventory().getMatrix()).anyMatch(items::isMarked)) {
            event.getInventory().setResult(null);
        }
    }

    /** 네더라이트로 바꾸면 정보는 그대로 옮겨지지만 이름은 이전 재료로 남으므로 다시 쓴다. */
    @EventHandler
    public void onPrepareSmithing(PrepareSmithingEvent event) {
        ItemStack result = event.getResult();
        if (items.isMarked(result)) {
            items.write(result, items.read(result));
            event.setResult(result);
        }
    }
}

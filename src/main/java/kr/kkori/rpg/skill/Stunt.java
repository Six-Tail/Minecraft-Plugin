package kr.kkori.rpg.skill;

import com.destroystokyo.paper.ClientOption;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.Consumable;
import io.papermc.paper.datacomponent.item.ResolvableProfile;
import io.papermc.paper.datacomponent.item.SwingAnimation;
import io.papermc.paper.datacomponent.item.consumable.ItemUseAnimation;
import org.bukkit.Location;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Vector;

/**
 * 시네마틱에서 쓴 사람 대신 연기하는 분신. 스킨, 갑옷, 무기가 같고 맞거나 밀리지 않는다.
 */
public final class Stunt {

    private static final String TAG = "kkori_stunt";
    /** 장면이 끝날 때까지 자세가 풀리지 않을 만큼 긴 시간(초) */
    private static final float FOREVER = 3600;

    private final Plugin plugin;
    private final Player player;
    private final Mannequin body;
    private final ItemStack weapon;

    /** 쓴 사람에게는 {@link #veil}을 풀 때까지 보이지 않는다. */
    Stunt(Plugin plugin, Player player, Location at) {
        this.plugin = plugin;
        this.player = player;
        this.weapon = player.getInventory().getItemInMainHand().clone();
        this.body = at.getWorld().spawn(at, Mannequin.class, spawned -> {
            spawned.setPersistent(false);
            spawned.addScoreboardTag(TAG);
            spawned.setProfile(ResolvableProfile.resolvableProfile(player.getPlayerProfile()));
            spawned.setSkinParts(player.getClientOption(ClientOption.SKIN_PARTS));
            spawned.setMainHand(player.getMainHand());
            spawned.setDescription(null);
            spawned.setImmovable(true);
            spawned.setInvulnerable(true);
            spawned.setCollidable(false);
            spawned.setGravity(false);
            spawned.setSilent(true);
            spawned.getAttribute(Attribute.SCALE).setBaseValue(player.getAttribute(Attribute.SCALE).getValue());
            spawned.getEquipment().setArmorContents(player.getInventory().getArmorContents());
            spawned.getEquipment().setItemInOffHand(player.getInventory().getItemInOffHand());
            spawned.getEquipment().setItemInMainHand(weapon);
            player.hideEntity(plugin, spawned);
        });
    }

    public static boolean isStunt(Entity entity) {
        return entity instanceof Mannequin && entity.getScoreboardTags().contains(TAG);
    }

    /** 카메라가 머리를 지나는 동안 쓴 사람에게만 감춘다. */
    void veil(boolean on) {
        if (!body.isValid()) {
            return;
        }
        if (on) {
            player.hideEntity(plugin, body);
        } else {
            player.showEntity(plugin, body);
        }
    }

    /** 제자리에서 way를 바라본다. pitch가 음수면 올려다본다. */
    void look(Vector way, double pitch) {
        if (body.isValid()) {
            float yaw = body.getLocation().setDirection(way.clone().setY(0)).getYaw();
            body.setRotation(yaw, (float) pitch);
            body.setBodyYaw(yaw);
        }
    }

    /** 무기를 쥔 자세를 이어 간다. NONE이면 팔을 내린다. */
    void hold(ItemUseAnimation pose) {
        if (!body.isValid()) {
            return;
        }
        body.clearActiveItem();
        if (pose == ItemUseAnimation.NONE) {
            body.getEquipment().setItemInMainHand(weapon);
            return;
        }
        ItemStack posed = weapon.clone(); // 아이템을 쓰는 동작은 아이템의 성분이 정한다
        posed.setData(DataComponentTypes.CONSUMABLE, Consumable.consumable().consumeSeconds(FOREVER).animation(pose)
                .hasConsumeParticles(false).sound(Registry.SOUND_EVENT.getKeyOrThrow(Sound.INTENTIONALLY_EMPTY)));
        body.getEquipment().setItemInMainHand(posed);
        body.startUsingItem(EquipmentSlot.HAND);
    }

    /** 자세를 풀고 크게 내리친다. */
    void slash(int ticks) {
        if (body.isValid()) {
            hold(ItemUseAnimation.NONE);
            body.swingHand(EquipmentSlot.HAND, SwingAnimation.swingAnimation().type(SwingAnimation.Animation.WHACK).duration(ticks).build());
        }
    }

    void remove() {
        body.remove();
    }
}

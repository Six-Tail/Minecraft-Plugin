package kr.kkori.rpg.skill;

import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import kr.kkori.rpg.gear.GearItems;
import kr.kkori.rpg.gear.WeaponKind;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.Plugin;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 클릭과 Shift를 스킬로 바꾼다. */
public final class SkillListener implements Listener {

    /** 이 시간(틱) 안에 Shift를 두 번 누르면 패시브를 켜거나 끈다. */
    private static final int DOUBLE_SNEAK_TICKS = 8;
    /** 맞은 직후 다시 맞지 않는 시간. 게임은 10보다 클 때 막으므로 15면 5틱이다. */
    private static final int RAPID_NO_DAMAGE_TICKS = 15;
    private static final float FULL_DRAW = 0.9f;

    private final Plugin plugin;
    private final SkillCaster caster;
    private final Passives passives;
    private final GearItems items;
    /** 클릭 한 번에 이벤트가 여러 번 올 수 있으므로 같은 틱의 입력은 한 번만 처리한다. */
    private final Map<UUID, Integer> lastLeft = new HashMap<>();
    private final Map<UUID, Integer> lastRight = new HashMap<>();
    private final Map<UUID, Integer> lastSneak = new HashMap<>();
    /** 창을 든 플레이어의 공격 게이지 */
    private final Map<UUID, Float> charges = new HashMap<>();

    public SkillListener(Plugin plugin, SkillCaster caster, Passives passives, GearItems items) {
        this.plugin = plugin;
        this.caster = caster;
        this.passives = passives;
        this.items = items;
    }

    /** 창으로 허공을 찌르면 아무 이벤트도 오지 않으므로, 공격 게이지가 0으로 돌아가는 것을 보고 알아낸다. */
    public void watchSpears() {
        plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
            for (Player player : plugin.getServer().getOnlinePlayers()) {
                if (held(player) != WeaponKind.SPEAR) {
                    charges.remove(player.getUniqueId());
                    continue;
                }
                float charge = player.getAttackCooldown();
                Float before = charges.put(player.getUniqueId(), charge);
                if (before != null && charge < before - 0.05f) {
                    leftClick(player, WeaponKind.SPEAR);
                }
            }
        }, 1, 1);
    }

    private WeaponKind held(Player player) {
        return player.getGameMode() == GameMode.SPECTATOR ? null : items.kind(player.getInventory().getItemInMainHand());
    }

    // 허공을 클릭한 이벤트는 처음부터 취소된 상태로 오므로 ignoreCancelled를 쓰지 않는다
    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        WeaponKind weapon = event.getHand() == EquipmentSlot.HAND ? held(player) : null;
        if (weapon == null || event.useItemInHand() == Event.Result.DENY) {
            return;
        }
        if (event.getAction().isLeftClick()) {
            leftClick(player, weapon);
        } else if (event.getAction().isRightClick() && !opensBlock(event) && rightClick(player, weapon)) {
            event.setUseItemInHand(Event.Result.DENY); // 창이 돌격 자세를 취하거나 활을 당기지 않게 한다
        }
    }

    /** 상자나 문처럼 우클릭으로 쓰는 블록을 눌렀는지 */
    @SuppressWarnings("deprecation") // 대신할 API가 없음
    private static boolean opensBlock(PlayerInteractEvent event) {
        return event.getClickedBlock() != null && !event.getPlayer().isSneaking()
                && event.getClickedBlock().getType().isInteractable();
    }

    /** 대상을 직접 좌클릭하면 PlayerInteractEvent가 오지 않는다. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onAttack(PrePlayerAttackEntityEvent event) {
        WeaponKind weapon = held(event.getPlayer());
        if (weapon == null) {
            return;
        }
        if (weapon == WeaponKind.STAFF) {
            event.setCancelled(true); // 때리는 대신 마법탄을 쏜다
        }
        leftClick(event.getPlayer(), weapon);
    }

    private static boolean isFirst(Map<UUID, Integer> last, Player player, int withinTicks) {
        int now = Bukkit.getCurrentTick();
        Integer before = last.get(player.getUniqueId());
        if (before != null && now - before <= withinTicks) {
            return false;
        }
        last.put(player.getUniqueId(), now);
        return true;
    }

    private void leftClick(Player player, WeaponKind weapon) {
        // 창은 맞힌 이벤트와 게이지 감지가 한 틱 차이로 올 수 있다
        if (!isFirst(lastLeft, player, weapon == WeaponKind.SPEAR ? 2 : 0)) {
            return;
        }
        boolean ultimate = player.isSneaking();
        Skill skill = Skill.of(weapon, ultimate ? Input.ULTIMATE_LEFT : Input.LEFT);
        // 먼저 쓰면 대상이 무적이 되어 지금 들어가는 일반 공격이 막히므로 다음 틱에 쓴다
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (player.isOnline() && !player.isDead() && held(player) == weapon) {
                boolean used = caster.cast(player, skill, !ultimate);
                if (ultimate && !used) {
                    caster.cast(player, Skill.of(weapon, Input.LEFT), true);
                }
            }
        });
    }

    /** @return 스킬을 썼으면 true */
    private boolean rightClick(Player player, WeaponKind weapon) {
        if (!isFirst(lastRight, player, 0)) {
            return false;
        }
        if (player.isSneaking()) {
            return caster.cast(player, Skill.of(weapon, Input.ULTIMATE_RIGHT), weapon == WeaponKind.BOW);
        }
        // 활의 우클릭은 시위 당기기이고, 스킬은 쏠 때 나간다
        return weapon != WeaponKind.BOW && caster.cast(player, Skill.of(weapon, Input.RIGHT), false);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onShoot(EntityShootBowEvent event) {
        if (event.getEntity() instanceof Player player && event.getForce() >= FULL_DRAW
                && event.getHand() == EquipmentSlot.HAND && held(player) == WeaponKind.BOW) {
            caster.cast(player, Skill.VOLLEY, true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onSneak(PlayerToggleSneakEvent event) {
        Player player = event.getPlayer();
        WeaponKind weapon = event.isSneaking() ? held(player) : null;
        if (weapon == null) {
            return;
        }
        int now = Bukkit.getCurrentTick();
        Integer before = lastSneak.remove(player.getUniqueId());
        if (before != null && now - before <= DOUBLE_SNEAK_TICKS) {
            caster.togglePassive(player, weapon);
        } else {
            lastSneak.put(player.getUniqueId(), now);
        }
    }

    @EventHandler
    public void onProjectileHit(ProjectileHitEvent event) {
        if (!(event.getEntity() instanceof AbstractArrow arrow) || !(arrow.getShooter() instanceof Player player)) {
            return;
        }
        Skill skill = caster.skillOf(arrow);
        if (skill == Skill.BLAST_ARROW) {
            event.setCancelled(true);
            caster.explode(arrow, player);
        } else if (skill != null && event.getHitEntity() instanceof LivingEntity target) {
            if (Targets.canHit(player, target)) {
                target.setNoDamageTicks(0); // 여러 발이 한 대상에게 모두 들어가게 한다
            } else {
                event.setCancelled(true); // 화살은 그대로 지나간다
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent event) {
        if (event.getCause() != DamageCause.ENTITY_ATTACK || !(event.getDamager() instanceof Player player)
                || !(event.getEntity() instanceof LivingEntity target)) {
            return;
        }
        WeaponKind weapon = held(player);
        caster.afflict(player, weapon, target);
        if (weapon == null || !weapon.isRapid()) {
            return;
        }
        // 대상의 무적 시간이 단검의 공격 속도보다 길어 그대로 두면 절반이 막힌다
        plugin.getServer().getScheduler().runTask(plugin, () ->
                target.setNoDamageTicks(Math.min(target.getNoDamageTicks(), RAPID_NO_DAMAGE_TICKS)));
    }

    /** 환생을 준비한 플레이어는 죽는 대신 되살아난다. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDeadlyDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player player && event.getCause() != DamageCause.VOID
                && event.getCause() != DamageCause.KILL && event.getFinalDamage() >= player.getHealth()
                && caster.rebirth(player)) {
            event.setCancelled(true);
        }
    }

    /** 연막 속의 플레이어는 새로 노릴 수 없다. */
    @EventHandler(ignoreCancelled = true)
    public void onTarget(EntityTargetLivingEntityEvent event) {
        if (event.getTarget() instanceof Player player && passives.has(player, Passives.Buff.VEIL)) {
            event.setCancelled(true);
        }
    }
}

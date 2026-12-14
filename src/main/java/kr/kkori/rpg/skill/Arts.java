package kr.kkori.rpg.skill;

import kr.kkori.rpg.combat.CombatListener;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;

/** 스킬 효과의 공통 부분. 피해는 모두 {@link CombatListener}를 거치므로 스탯, 특성, 장비, 패시브가 반영된다. */
abstract class Arts {

    /**
     * 한 번의 스킬 사용
     *
     * @param weapon 쓸 때의 무기
     * @param damage 스탯과 장비의 % 보너스를 적용하기 전의 피해
     */
    record Cast(Player player, ItemStack weapon, double damage, boolean ranged) {

        Cast withDamage(double damage) {
            return new Cast(player, weapon, damage, ranged);
        }

        boolean isOver() {
            return !player.isOnline() || player.isDead();
        }
    }

    protected final Plugin plugin;
    private final CombatListener combat;

    Arts(Plugin plugin, CombatListener combat) {
        this.plugin = plugin;
        this.combat = combat;
    }

    protected final void hit(Cast cast, LivingEntity target) {
        if (target.isValid() && !target.isDead()) {
            combat.strike(cast.player(), target, cast.damage(), cast.weapon(), cast.ranged());
        }
    }

    /** @return 맞은 대상 */
    protected final List<LivingEntity> hitAround(Cast cast, Location center, double radius) {
        List<LivingEntity> targets = Targets.around(cast.player(), center, radius);
        targets.forEach(target -> hit(cast, target));
        return targets;
    }

    /** 바라보는 방향으로 찌른다. 벽에 막힌다. */
    protected final void hitLine(Cast cast, double length, double radius, Fx.PointAction trail) {
        Location eye = cast.player().getEyeLocation().subtract(0, 0.3, 0);
        Vector direction = eye.getDirection();
        RayTraceResult wall = eye.getWorld().rayTraceBlocks(eye, direction, length, FluidCollisionMode.NEVER, true);
        double reach = wall == null ? length : wall.getHitPosition().distance(eye.toVector());
        Set<LivingEntity> targets = new HashSet<>();
        for (double at = 0.8; at <= reach; at += 0.4) {
            Location point = eye.clone().add(direction.clone().multiply(at));
            trail.at(point);
            targets.addAll(Targets.around(cast.player(), point, radius));
        }
        targets.forEach(target -> hit(cast, target));
    }

    /** 앞으로 돌진하며 지나가는 적을 한 번씩 맞힌다. */
    protected final void charge(Cast cast, double speed, double up, int ticks, double radius, Fx.PointAction trail) {
        Player player = cast.player();
        player.setVelocity(Fx.forward(player).multiply(speed).setY(up));
        Set<LivingEntity> done = new HashSet<>();
        Fx.repeat(plugin, ticks, () -> {
            if (cast.isOver()) {
                return false;
            }
            player.setFallDistance(0);
            Location center = player.getLocation().add(0, 1, 0);
            trail.at(center);
            for (LivingEntity target : Targets.around(player, center, radius)) {
                if (done.add(target)) {
                    hit(cast, target);
                }
            }
            return true;
        });
    }

    /**
     * 바라보는 방향으로 날아간다. 대상이나 벽에 닿거나 range만큼 날아가면 사라진다.
     *
     * @param speed 한 틱에 나아가는 거리
     * @param size  맞는 범위
     * @param end   닿은 위치와 맞은 대상(벽이면 null)
     */
    protected final void fly(Cast cast, double speed, double range, double size, Fx.PointAction trail,
                             BiConsumer<Location, LivingEntity> end) {
        fly(cast, cast.player().getEyeLocation().getDirection(), speed, range, size, trail, end);
    }

    protected final void fly(Cast cast, Vector direction, double speed, double range, double size, Fx.PointAction trail,
                             BiConsumer<Location, LivingEntity> end) {
        Location at = cast.player().getEyeLocation().subtract(0, 0.2, 0);
        Fx.repeat(plugin, (int) Math.ceil(range / speed), () -> {
            if (!cast.player().isOnline()) {
                return false;
            }
            for (double step = 0; step < speed; step += 0.4) {
                trail.at(at.clone().add(direction.clone().multiply(step)));
            }
            RayTraceResult hit = at.getWorld().rayTrace(at, direction, speed, FluidCollisionMode.NEVER, true, size,
                    entity -> Targets.canHit(cast.player(), entity));
            if (hit != null) {
                Location point = hit.getHitPosition().toLocation(at.getWorld()).subtract(direction.clone().multiply(0.1));
                end.accept(point, hit.getHitEntity() instanceof LivingEntity living ? living : null);
                return false;
            }
            at.add(direction.clone().multiply(speed));
            return true;
        });
    }

    /** 바라보는 땅. 허공을 보면 range 끝의 아래쪽 땅 */
    protected static Location aimedGround(Player player, double range) {
        Location eye = player.getEyeLocation();
        LivingEntity target = Targets.aimed(player, range);
        if (target != null) {
            return target.getLocation();
        }
        RayTraceResult hit = eye.getWorld().rayTraceBlocks(eye, eye.getDirection(), range, FluidCollisionMode.NEVER, true);
        Location point = hit == null ? eye.clone().add(eye.getDirection().multiply(range))
                : hit.getHitPosition().toLocation(eye.getWorld()).subtract(eye.getDirection().multiply(0.2));
        RayTraceResult ground = eye.getWorld().rayTraceBlocks(point, new Vector(0, -1, 0), 30, FluidCollisionMode.NEVER, true);
        return ground == null ? point : ground.getHitPosition().toLocation(eye.getWorld());
    }

    /** center 주위에 waves번 쏟아져 내린다. */
    protected final void rain(Cast cast, Location center, double radius, int waves, int interval, Fx.PointAction drop) {
        int[] tick = {0};
        Fx.repeat(plugin, waves * interval, () -> {
            if (!cast.player().isOnline()) {
                return false;
            }
            for (int i = 0; i < 3; i++) {
                double angle = Math.random() * Math.TAU;
                double away = Math.sqrt(Math.random()) * radius;
                drop.at(center.clone().add(Math.cos(angle) * away, 0, Math.sin(angle) * away));
            }
            if (++tick[0] % interval == 0) {
                hitAround(cast, center.clone().add(0, 0.5, 0), radius);
            }
            return true;
        });
    }
}

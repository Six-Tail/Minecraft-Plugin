package kr.kkori.rpg.skill;

import kr.kkori.rpg.training.TrainingBots;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Tameable;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;

import java.util.List;
import java.util.function.BiPredicate;

/** 스킬에 맞을 대상을 고른다. 체력이 있으면 모두 맞지만, 파티원과 내가 길들인 동물과 타고 있는 것은 맞지 않는다. */
final class Targets {

    /** 서로 다치게 할 수 없는 사이인지. 서버에 하나뿐인 파티 목록을 {@link SkillCaster}가 넣는다. */
    private static BiPredicate<Player, Player> allies = (one, other) -> false;

    private Targets() {
    }

    static void setAllies(BiPredicate<Player, Player> check) {
        allies = check;
    }

    static boolean canHit(Player player, Entity entity) {
        if (!(entity instanceof LivingEntity living) || !living.isValid() || living.isDead() || entity instanceof ArmorStand
                || Stunt.isStunt(entity) || entity.equals(player) || entity.equals(player.getVehicle())) {
            return false;
        }
        if (entity instanceof Player other) {
            return player.getWorld().getPVP() && !other.getGameMode().isInvulnerable() && !allies.test(player, other);
        }
        return !(entity instanceof Tameable pet && pet.isTamed() && player.getUniqueId().equals(pet.getOwnerUniqueId()));
    }

    /** 몬스터이거나 나를 공격 중인 대상. 훈련용 봇도 몬스터로 본다. */
    static boolean isHostile(Player player, Entity entity) {
        return canHit(player, entity) && (entity instanceof Enemy || TrainingBots.isBot(entity)
                || entity instanceof Mob mob && player.equals(mob.getTarget()));
    }

    static List<LivingEntity> around(Player player, Location center, double radius) {
        return center.getWorld().getNearbyEntities(center, radius + 2, radius + 2, radius + 2).stream()
                .filter(entity -> canHit(player, entity)).map(LivingEntity.class::cast)
                .filter(entity -> distance(entity, center) <= radius).toList();
    }

    /** 몸의 가장 가까운 곳까지의 거리. 큰 몬스터도 자연스럽게 맞는다. */
    private static double distance(LivingEntity entity, Location point) {
        BoundingBox box = entity.getBoundingBox();
        double x = Math.clamp(point.getX(), box.getMinX(), box.getMaxX()) - point.getX();
        double y = Math.clamp(point.getY(), box.getMinY(), box.getMaxY()) - point.getY();
        double z = Math.clamp(point.getZ(), box.getMinZ(), box.getMaxZ()) - point.getZ();
        return Math.sqrt(x * x + y * y + z * z);
    }

    /** 바라보는 방향의 첫 번째 대상. 벽 뒤는 보지 않는다. 없으면 null */
    static LivingEntity aimed(Player player, double range) {
        Location eye = player.getEyeLocation();
        RayTraceResult hit = player.getWorld().rayTrace(eye, eye.getDirection(), range, FluidCollisionMode.NEVER, true,
                0.4, entity -> canHit(player, entity));
        return hit != null && hit.getHitEntity() instanceof LivingEntity living ? living : null;
    }
}

package kr.kkori.rpg.skill;

import kr.kkori.rpg.combat.CombatListener;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

/** 스킬 효과의 공통 부분. 피해는 모두 {@link CombatListener}를 거치므로 스탯, 특성, 장비, 패시브가 반영된다. */
abstract class Arts {

    /**
     * 한 번의 스킬 사용
     *
     * @param weapon 쓸 때의 무기
     * @param damage 스탯과 장비의 % 보너스를 적용하기 전의 피해
     * @param strong 궁극기처럼 맞은 자리가 크게 터지는지
     */
    record Cast(Player player, ItemStack weapon, double damage, boolean ranged, Palette color, boolean strong) {

        /** 피해가 다른 같은 스킬. 마지막 일격에 쓴다. */
        Cast times(double factor) {
            return new Cast(player, weapon, damage * factor, ranged, color, strong);
        }

        Cast with(Palette other) {
            return new Cast(player, weapon, damage, ranged, other, strong);
        }

        boolean isOver() {
            return !player.isOnline() || player.isDead();
        }
    }

    /** 범위 안의 적을 다시 살피는 간격(틱) */
    private static final int SNARE_PERIOD = 3;

    protected final Plugin plugin;
    protected final Visuals visuals;
    protected final Strokes strokes;
    private final CombatListener combat;

    Arts(Plugin plugin, CombatListener combat, Visuals visuals) {
        this.plugin = plugin;
        this.combat = combat;
        this.visuals = visuals;
        this.strokes = new Strokes(plugin);
    }

    protected final void hit(Cast cast, LivingEntity target) {
        if (target.isValid() && !target.isDead()) {
            combat.strike(cast.player(), target, cast.damage(), cast.weapon(), cast.ranged());
            strokes.impact(Fx.middle(target), cast.color(), cast.strong());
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

    /** 쓴 사람이 서 있는 곳. 시네마틱 중에는 플레이어의 위치가 카메라를 따라가므로 이것을 써야 한다. */
    protected final Location feet(Player player) {
        return visuals.cinema().feet(player);
    }

    /** 찌르는 손의 위치 */
    protected static Location hand(Player player) {
        Location eye = player.getEyeLocation();
        return Frame.of(eye.getDirection()).at(eye, 0.35, -0.45, 0.6);
    }

    /**
     * ticks 동안 범위 안의 적을 기절시켜 절정까지 빠져나가지 못하게 한다. 도중에 들어온 적도 붙잡는다.
     * 쓴 사람이 쓰러지거나 나가면 곧 풀린다.
     */
    protected final void snare(Cast cast, Supplier<Location> center, double radius, int ticks) {
        snare(cast, ticks, () -> Targets.around(cast.player(), center.get(), radius));
    }

    /** from에서 way 쪽으로 length만큼 뻗은 길 위의 적을 기절시킨다. */
    protected final void snareLine(Cast cast, Location from, Vector way, double length, double radius, int ticks) {
        Location start = from.clone().add(0, 1, 0);
        snare(cast, ticks, () -> {
            Set<LivingEntity> targets = new HashSet<>();
            for (double at = 0; at <= length; at += radius) {
                targets.addAll(Targets.around(cast.player(), start.clone().add(way.clone().multiply(at)), radius));
            }
            return targets;
        });
    }

    private void snare(Cast cast, int ticks, Supplier<Collection<LivingEntity>> targets) {
        int[] time = {0};
        Fx.repeat(plugin, ticks, () -> {
            if (cast.isOver()) {
                return false;
            }
            int left = ticks - time[0];
            if (time[0]++ % SNARE_PERIOD == 0) {
                targets.get().forEach(target -> visuals.stun().hold(target, Math.min(left, SNARE_PERIOD + 2)));
            }
            return true;
        });
    }

    /** 그때까지 플레이어가 살아 있으면 ticks 뒤에 실행한다. */
    protected final void later(int ticks, Cast cast, Runnable action) {
        visuals.later(ticks, () -> {
            if (!cast.isOver()) {
                action.run();
            }
        });
    }

    /**
     * 궁극기를 끝맺는 대폭발. 빛기둥과 벼락이 내리꽂히고 충격파가 두 번 퍼진다.
     *
     * @param bolts 둘레에 떨어지는 벼락의 수
     */
    protected final void climax(Cast cast, Location ground, double radius, int bolts) {
        visuals.light(ground, 28, radius * 0.5, 7, cast.color());
        visuals.debris(ground, 16, radius * 0.45, 1.4);
        explode(cast, ground, radius, bolts);
    }

    /** 대상을 center 쪽으로 끌어당긴다. */
    protected final void drag(LivingEntity target, Location center, double strength) {
        Vector pull = center.toVector().subtract(target.getLocation().toVector()).setY(0);
        if (pull.lengthSquared() > 0.5) {
            visuals.stun().carry(target, pull.normalize().multiply(strength).setY(target.getVelocity().getY()));
        }
    }

    /** {@link #climax}와 같지만 빛기둥과 땅의 조각까지 입자로만 그린다. */
    protected final void pureClimax(Cast cast, Location ground, double radius, int bolts) {
        strokes.pillar(ground, 24, radius * 0.22, 7, cast.color());
        strokes.rubble(ground, 12, radius * 0.45);
        explode(cast, ground, radius, bolts);
    }

    private void explode(Cast cast, Location ground, double radius, int bolts) {
        Palette color = cast.color();
        Location heart = ground.clone().add(0, 1, 0);
        Fx.flash(heart, color.main());
        double turn = Math.random() * Math.TAU;
        for (int i = 0; i < bolts; i++) {
            double angle = turn + Math.TAU * i / bolts;
            Location strike = ground.clone().add(Math.cos(angle) * radius * 0.7, 0, Math.sin(angle) * radius * 0.7);
            visuals.later(i, () -> {
                visuals.lightning(strike, false);
                Fx.particle(strike.clone().add(0, 0.6, 0), Particle.EXPLOSION, 2, 0.5, 0);
                strokes.burst(strike.clone().add(0, 0.4, 0), Particle.CLOUD, 8, 0.3);
            });
        }
        // 쓴 사람이 한가운데 있으면 연기가 시야를 덮으므로 바깥쪽에서만 터뜨린다
        if (cast.player().getLocation().distanceSquared(ground) > 16) {
            Fx.particle(heart, Particle.EXPLOSION_EMITTER, 1, 0, 0);
        }
        Fx.ring(heart, Math.max(3.2, radius * 0.6), 10, point -> Fx.particle(point, Particle.EXPLOSION, 1, 0.4, 0));
        strokes.nova(heart, radius * 0.9, 5, color);
        strokes.wave(ground, radius * 1.15, 6, color);
        visuals.later(4, () -> strokes.wave(ground, radius * 1.5, 8, color));
        strokes.burst(heart, Particle.CLOUD, 36, 0.55);
        strokes.burst(heart, Particle.END_ROD, 24, 0.45);
        Score.impact(ground, color);
    }

    /**
     * 앞으로 돌진하며 지나가는 적을 한 번씩 맞힌다.
     *
     * @return 맞은 대상. 돌진하는 동안 계속 채워진다.
     */
    protected final Set<LivingEntity> charge(Cast cast, double speed, double up, int ticks, double radius, Fx.PointAction trail) {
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
        return done;
    }

    /** 여러 순간을 시간에 맞춰 이어 붙인 긴 연출 */
    protected final class Scene {

        private record Beat(int from, int until, IntConsumer action) {
        }

        private final Cast cast;
        private final List<Beat> beats = new ArrayList<>();
        private int time;

        Scene(Cast cast) {
            this.cast = cast;
        }

        /** tick에 한 번 한다. */
        Scene at(int tick, Runnable action) {
            return during(tick, tick + 1, time -> action.run());
        }

        /** from부터 until 전까지 매 틱 한다. action은 from부터 흐른 시간을 받는다. */
        Scene during(int from, int until, IntConsumer action) {
            beats.add(new Beat(from, until, action));
            return this;
        }

        /** from부터 interval마다 times번 한다. action은 몇 번째인지를 받는다. */
        Scene every(int from, int interval, int times, IntConsumer action) {
            for (int i = 0; i < times; i++) {
                int turn = i;
                at(from + i * interval, () -> action.accept(turn));
            }
            return this;
        }

        /** 쓴 사람이 쓰러지거나 나가면 멈춘다. */
        void play() {
            int length = beats.stream().mapToInt(Beat::until).max().orElse(0);
            Fx.repeat(plugin, length, () -> {
                if (cast.isOver()) {
                    return false;
                }
                int now = time++;
                for (Beat beat : beats) {
                    if (now >= beat.from && now < beat.until) {
                        beat.action.accept(now - beat.from);
                    }
                }
                return true;
            });
        }
    }

    /** 절정 뒤에 바깥으로 번져 나가는 벼락과 충격파의 고리 */
    protected final void aftershock(Cast cast, Location ground, double radius, int rounds) {
        for (int round = 0; round < rounds; round++) {
            double away = radius * (0.55 + 0.45 * (round + 1) / rounds);
            double turn = Fx.random(0, Math.TAU);
            double left = 1 - (double) round / rounds;
            visuals.later(5 + round * 6, () -> {
                strokes.wave(ground, away * 1.2, 6, cast.color());
                Fx.ring(ground, away, 4, point -> {
                    Vector out = point.toVector().subtract(ground.toVector()).rotateAroundY(turn);
                    Location strike = ground.clone().add(out);
                    visuals.lightning(strike, false);
                    strokes.rubble(strike, 3, 0.6);
                    Fx.puff(strike.clone().add(0, 0.6, 0), 1.2);
                });
                Score.echo(ground, cast.color(), left);
            });
        }
    }

    /** 돌진에 맞은 대상에게 뒤늦게 터지는 일격. 벼락은 네 번까지만 친다. */
    protected final void burstMarked(Cast cast, Set<LivingEntity> marked) {
        int count = 0;
        for (LivingEntity target : marked) {
            if (!target.isValid() || target.isDead()) {
                continue;
            }
            Location at = Fx.middle(target);
            for (int tilt : new int[] {-45, 45}) {
                strokes.slash(at, Fx.forward(cast.player()).multiply(-1), tilt, 2.6, 170, 2, cast.color());
            }
            if (count++ < 4) {
                visuals.lightning(target.getLocation(), count == 1);
                visuals.light(target.getLocation(), 22, 1.8, 5, cast.color());
            }
            Fx.particle(at, Particle.EXPLOSION, 2, 0.6, 0);
            hit(cast, target);
        }
        if (count > 0) {
            Fx.sound(cast.player().getLocation(), Sound.ITEM_TRIDENT_THUNDER, 1, 1.2);
        }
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
        Location ground = Visuals.floor(point, 30);
        return ground == null ? point : ground;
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

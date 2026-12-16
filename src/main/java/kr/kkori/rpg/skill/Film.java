package kr.kkori.rpg.skill;

import io.papermc.paper.datacomponent.item.consumable.ItemUseAnimation;
import kr.kkori.rpg.skill.Cinema.Take;
import kr.kkori.rpg.skill.Shot.View;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.function.DoubleFunction;

/**
 * 사방신 궁극기의 시네마틱에 함께 쓰는 연기와 화면. 쓴 사람은 제자리에서 무기를 하늘로 치켜들었다가,
 * 마지막 일격과 함께 내리친다. 화면은 눈에서 빠져나와 장면을 돌고 다시 눈으로 들어간다.
 */
final class Film {

    /** 무기를 치켜드는 시간. 카메라가 머리 밖으로 나온 뒤다. */
    private static final int RAISE = 10;
    /** 일격이 닿을 때 팔이 다 내려와 있도록 그보다 먼저 휘두르는 정도 */
    private static final int EARLY = 5;
    /** 일격 뒤에 여운을 보는 시간, 눈으로 돌아가는 시간, 멈추어 1인칭으로 바뀌는 시간 */
    private static final int LINGER = 22;
    private static final int RETURNING = 13;
    private static final int SETTLE = 7;

    private final Take take;
    private final Location home;
    private final int length;
    /** 쓴 사람에게서 목표로 가는 수평 방향 */
    private final Vector front;
    /** 벽이 없는 쪽 옆 */
    private final Vector side;

    private Film(Take take, int length, Vector front, Location goal) {
        this.take = take;
        this.home = take.home();
        this.length = length;
        this.front = front;
        this.side = clearSide(goal, front);
    }

    /** 마지막 일격이 strike에 있는 장면의 길이 */
    static int length(int strike) {
        return strike + LINGER + RETURNING + SETTLE;
    }

    /** {@link #cutBack}으로 끝나는 장면의 길이 */
    static int lengthTo(int cutBack) {
        return cutBack + SETTLE;
    }

    /**
     * 천장에 막혀 장면이 보이지 않는 곳에서는 찍지 않는다.
     *
     * @param goal   장면의 한가운데가 되는 땅
     * @param height goal 위로 비어 있어야 하는 높이
     * @param seen   goal에서 막힘없이 보여야 하는 곳
     * @return 1인칭으로 보여 주어야 하면 null
     */
    static Film roll(Cinema cinema, Player player, Vector front, int length, Location goal, double height, Location... seen) {
        Vector heart = goal.toVector().add(new Vector(0, 1, 0));
        if (Cinema.open(goal.getWorld(), heart, new Vector(0, height, 0)) < 1) {
            return null;
        }
        for (Location place : seen) {
            if (Cinema.open(goal.getWorld(), heart, place.toVector().subtract(heart)) < 1) {
                return null;
            }
        }
        Take take = cinema.roll(player, length);
        return take == null ? null : new Film(take, length, front, goal);
    }

    private static Vector clearSide(Location goal, Vector front) {
        Vector right = Fx.side(front);
        Vector from = goal.toVector().add(new Vector(0, 2, 0));
        double open = Cinema.open(goal.getWorld(), from, right.clone().multiply(13));
        return open < 1 && Cinema.open(goal.getWorld(), from, right.clone().multiply(-13)) > open ? right.multiply(-1) : right;
    }

    int length() {
        return length;
    }

    Location home() {
        return home.clone();
    }

    /** base에서 앞, 옆, 위로 떨어진 곳 */
    Location from(Location base, double ahead, double aside, double above) {
        return base.clone().add(front.clone().multiply(ahead)).add(side.clone().multiply(aside)).add(0, above, 0);
    }

    // 연기

    /**
     * 무기를 치켜들었다가 strike에 닿도록 내리친다.
     *
     * @param strike 마지막 일격의 시간
     */
    Film raise(int strike) {
        Stunt stunt = take.stunt();
        Location tip = home.clone().add(Fx.side(front).multiply(0.35)).add(0, 3, 0);
        int slash = strike - EARLY;
        take.act(0, slash, time -> stunt.look(front, -24 * Fx.smooth((time - RAISE) / 12.0))) // 하늘을 올려다본다
                .act(6, () -> stunt.veil(false))
                // 한 틱씩 자세를 바꾸어 팔을 앞에서 위로 들어 올린다
                .act(RAISE, () -> stunt.hold(ItemUseAnimation.BLOCK))
                .act(RAISE + 1, () -> stunt.hold(ItemUseAnimation.SPYGLASS))
                .act(RAISE + 2, () -> {
                    stunt.hold(ItemUseAnimation.TRIDENT);
                    Fx.particle(tip, Particle.END_ROD, 8, 0.08, 0.06);
                    Fx.particle(tip, Particle.ELECTRIC_SPARK, 14, 0.1, 0.5);
                    Fx.sound(home, Sound.ITEM_TRIDENT_RETURN, 1, 1.3);
                })
                .act(RAISE + 3, slash, time -> { // 무기 끝에 맺힌 빛
                    if (time % 3 == 0) {
                        Fx.particle(tip, Particle.ELECTRIC_SPARK, 3, 0.1, 0.25);
                    }
                })
                .act(slash, () -> {
                    stunt.slash(10);
                    Fx.sound(home, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.2, 0.6);
                })
                .act(slash, length, time -> stunt.look(front, -24 + 32 * Fx.smooth(time / 6.0)))
                .act(strike, () -> take.shake(16, 0.4));
        return this;
    }

    Film act(int tick, Runnable action) {
        take.act(tick, action);
        return this;
    }

    Film shake(int tick, int ticks, double power) {
        return act(tick, () -> take.shake(ticks, power));
    }

    /** tick부터 goal 쪽으로 천천히 돌아선다. goal은 그때 정해져 있으면 된다. */
    Film turn(int tick, Location[] goal) {
        take.act(tick, length, time -> {
            if (goal[0] != null) {
                Vector way = toward(goal[0]);
                double angle = front.clone().angle(way) * Math.signum(front.getCrossProduct(way).getY());
                take.stunt().look(front.clone().rotateAroundY(angle * Fx.smooth(time / 10.0)), time < 24 ? -24 : 0);
            }
        });
        return this;
    }

    private Vector toward(Location goal) {
        Vector way = goal.toVector().subtract(home.toVector()).setY(0);
        return way.lengthSquared() < 1 ? front.clone() : way.normalize();
    }

    // 화면

    Film shot(int from, DoubleFunction<View> path) {
        take.shot(new Shot(from, path));
        return this;
    }

    /** from부터 until까지 한 화면에서 다른 화면으로 천천히 옮겨 간다. */
    Film pan(int from, int until, View first, View last) {
        return shot(from, time -> first.toward(last, (time - from) / (until - from)));
    }

    /** 눈에서 등 뒤로 빠져나와, 치켜든 무기를 낮은 곳에서 올려다본다. */
    Film opening(double away) {
        View eyes = take.eyes(Math.max(6, away));
        View back = View.of(from(home, -3.6, 2.4, 2.6), from(home, 2.5, 0, 1.8));
        View low = View.of(from(home, -3, 2.6, 0.7), from(home, 1.6, 0, 2.7));
        return shot(0, time -> time < 13 ? eyes.toward(back, time / 13) : back.toward(low, (time - 13) / 20));
    }

    /**
     * center 둘레를 도는 화면
     *
     * @param turn  옆쪽을 0으로, 앞으로 갈수록 커지는 각도의 처음과 끝
     * @param away  거리의 처음과 끝
     * @param above 카메라 높이의 처음과 끝
     * @param focus 바라보는 높이의 처음과 끝
     */
    Film orbit(int from, int until, Location center, double[] turn, double[] away, double[] above, double[] focus) {
        return shot(from, time -> {
            double along = Math.clamp((time - from) / (until - from), 0, 1);
            double angle = Math.toRadians(mix(turn, along));
            Vector out = side.clone().multiply(Math.cos(angle)).add(front.clone().multiply(Math.sin(angle)));
            return View.of(center.clone().add(out.multiply(mix(away, along))).add(0, mix(above, along), 0),
                    center.clone().add(0, mix(focus, along), 0));
        });
    }

    private static double mix(double[] ends, double along) {
        return ends[0] + (ends[1] - ends[0]) * along;
    }

    /**
     * 등 뒤에서 일격과 무기가 함께 떨어지는 순간을 보고, 그대로 눈앞으로 들어간다.
     *
     * @param goal 일격이 닿는 곳. 화면이 시작할 때 정해져 있으면 된다.
     * @param high 처음에 올려다보는 높이
     */
    Film finale(int from, int strike, Location[] goal, double high) {
        int back = strike + LINGER;
        take.act(back + RETURNING - 5, () -> take.stunt().veil(true)); // 카메라가 머리로 들어가기 전에 감춘다
        return shot(from, time -> {
            Vector way = goal[0] == null ? front : toward(goal[0]);
            Vector beside = way == front ? side : Fx.side(way).multiply(Math.signum(Fx.side(front).dot(side)));
            double away = goal[0] == null ? 8 : Math.max(6, home.distance(goal[0]));
            double pull = goal[0] == null ? 0 : Math.max(0, 6 - home.distance(goal[0])) * 0.45; // 가까이서 터지면 더 물러난다
            Location look = home.clone().add(way.clone().multiply(away));
            View behind = View.of(near(way, beside, -3.2 - pull, 2, 1.5), look.clone().add(0, high, 0));
            View crash = View.of(near(way, beside, -3 - pull, 1.9, 1.5), look.clone().add(0, 1.8, 0));
            View calm = View.of(near(way, beside, -3.8 - pull, 2.2, 2.1), look.clone().add(0, 1.4, 0));
            if (time < strike + 2) {
                return behind.toward(crash, (time - from) / (strike + 2 - from));
            }
            return time < back ? crash.toward(calm, (time - strike - 2) / 20)
                    : calm.toward(take.eyes(away), (time - back) / RETURNING);
        });
    }

    /** 몸이 불길에 덮여 등 뒤로 지나갈 수 없을 때, 화면을 넘겨 바로 눈으로 돌아간다. */
    Film cutBack(int at) {
        take.act(at, () -> take.stunt().veil(true));
        return shot(at, time -> take.eyes(8));
    }

    private Location near(Vector way, Vector beside, double ahead, double aside, double above) {
        return home.clone().add(way.clone().multiply(ahead)).add(beside.clone().multiply(aside)).add(0, above, 0);
    }
}

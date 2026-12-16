package kr.kkori.rpg.skill;

import io.papermc.paper.datacomponent.item.consumable.ItemUseAnimation;
import kr.kkori.rpg.skill.Cinema.Take;
import kr.kkori.rpg.skill.Shot.View;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

/** 청룡 승천의 시네마틱. 칼을 하늘로 치켜들어 용을 부르고, 용이 내리꽂힐 때 함께 내리친다. */
final class AscensionFilm {

    /** 칼을 치켜드는 시간. 카메라가 머리 밖으로 나온 뒤다. */
    private static final int RAISE = 10;
    private static final int GLARE_AT = DragonArts.OMEN + DragonArts.RISE;
    private static final int BREATH_AT = GLARE_AT + DragonArts.GLARE;
    private static final int DIVE_AT = BREATH_AT + DragonArts.BREATH;
    private static final int IMPACT = DIVE_AT + DragonArts.DIVE;
    /** 용이 땅에 닿을 때 팔이 다 내려와 있도록 그보다 먼저 휘두른다. */
    private static final int SLASH = IMPACT - 5;
    /** 다시 눈앞으로 들어가기 시작하는 시간 */
    private static final int RETURN = IMPACT + 22;
    private static final int RETURNING = 13;
    private static final int END = RETURN + RETURNING + 7;

    private final Take take;
    private final Location home;
    private final Location center;
    private final Location perch;
    /** 쓴 사람에게서 목표로 가는 수평 방향 */
    private final Vector front;
    /** 벽이 없는 쪽 옆 */
    private final Vector side;

    private AscensionFilm(Take take, Location center, Location perch, Vector front) {
        this.take = take;
        this.home = take.home();
        this.center = center;
        this.perch = perch;
        this.front = front;
        this.side = clearSide();
    }

    /** 하늘이 막힌 곳에서는 용이 천장에 묻히므로 찍지 않는다. */
    static void roll(Cinema cinema, Player player, Location center, Location perch, Vector front) {
        Vector heart = center.toVector().add(new Vector(0, 1, 0));
        if (Cinema.open(center.getWorld(), heart, new Vector(0, 11, 0)) < 1
                || Cinema.open(center.getWorld(), heart, perch.toVector().subtract(heart).add(new Vector(0, 2, 0))) < 1) {
            return;
        }
        Take take = cinema.roll(player, END);
        if (take != null) {
            AscensionFilm film = new AscensionFilm(take, center, perch, front);
            film.act();
            film.shoot();
        }
    }

    private Vector clearSide() {
        Vector right = Fx.side(front);
        Vector from = center.toVector().add(new Vector(0, 2, 0));
        double open = Cinema.open(center.getWorld(), from, right.clone().multiply(13));
        return open < 1 && Cinema.open(center.getWorld(), from, right.clone().multiply(-13)) > open ? right.multiply(-1) : right;
    }

    /** base에서 앞, 옆, 위로 떨어진 곳 */
    private Location from(Location base, double ahead, double aside, double above) {
        return base.clone().add(front.clone().multiply(ahead)).add(side.clone().multiply(aside)).add(0, above, 0);
    }

    private void act() {
        Stunt stunt = take.stunt();
        Location tip = home.clone().add(Fx.side(front).multiply(0.35)).add(0, 3, 0);
        take.act(0, SLASH, time -> stunt.look(front, -24 * Fx.smooth((time - RAISE) / 12.0))) // 용을 올려다본다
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
                .act(RAISE + 3, SLASH, time -> { // 칼끝에 맺힌 빛
                    if (time % 3 == 0) {
                        Fx.particle(tip, Particle.ELECTRIC_SPARK, 3, 0.1, 0.25);
                    }
                })
                .act(BREATH_AT, () -> take.shake(DragonArts.BREATH, 0.12))
                .act(SLASH, () -> {
                    stunt.slash(10);
                    Fx.sound(home, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.2, 0.6);
                })
                .act(SLASH, END, time -> stunt.look(front, -24 + 32 * Fx.smooth(time / 6.0)))
                .act(IMPACT, () -> take.shake(16, 0.4))
                .act(RETURN + 8, () -> stunt.veil(true));
    }

    private void shoot() {
        double away = Math.max(6, home.distance(center));

        // 눈에서 등 뒤로 빠져나와, 치켜든 칼을 낮은 곳에서 올려다본다
        View eyes = take.eyes(away);
        View back = View.of(from(home, -3.6, 2.4, 2.6), from(home, 2.5, 0, 1.8));
        View low = View.of(from(home, -3, 2.6, 0.7), from(home, 1.6, 0, 2.7));
        take.shot(new Shot(0, time -> time < 13 ? eyes.toward(back, time / 13) : back.toward(low, (time - 13) / 20)));

        // 휘감아 오르는 용을 따라 돌며 함께 떠오른다
        int wide = DragonArts.OMEN + 11;
        take.shot(new Shot(wide, time -> {
            double along = (time - wide) / (GLARE_AT - 8 - wide);
            double turn = Math.toRadians(-38 + 55 * along);
            Vector out = side.clone().multiply(Math.cos(turn)).add(front.clone().multiply(Math.sin(turn)));
            Location eye = center.clone().add(out.multiply(11.5 - 1.5 * along)).add(0, 2.5 + 8 * along, 0);
            return View.of(eye, center.clone().add(0, 1.8 + 4.2 * along, 0));
        }));

        // 내려다보는 용의 얼굴. 흩어지는 몸통 바깥에서 본다
        int close = GLARE_AT - 8;
        View face = View.of(from(perch, -12.5, 8.5, -2.6), from(perch, -2, 0, -0.8));
        View nearer = View.of(from(perch, -9.5, 5.5, -0.8), from(perch, -2.2, 0, -0.3));
        take.shot(new Shot(close, time -> face.toward(nearer, (time - close) / (BREATH_AT - 3 - close))));

        // 칼을 든 사람과 숨결을 뿜는 용을 옆에서 함께 담는다
        int beside = BREATH_AT - 3;
        double far = away * 0.7 + 4.5;
        Location middle = from(home, away / 2, 0, 0);
        View both = View.of(from(middle, -1, far, 1.2), from(middle, 1.5, 0, 4));
        View closer = View.of(from(middle, -1.5, far * 0.85, 1.4), from(middle, 1, 0, 3.8));
        take.shot(new Shot(beside, time -> both.toward(closer, (time - beside) / (DIVE_AT - beside))));

        // 등 뒤에서 용과 칼이 함께 떨어지는 순간을 보고, 그대로 눈앞으로 들어간다
        View behind = View.of(from(home, -3.2, 2, 1.5), from(home, away, 0, 3.4));
        View crash = View.of(from(home, -3, 1.9, 1.5), from(home, away, 0, 1.8));
        View calm = View.of(from(home, -3.8, 2.2, 2.1), from(home, away, 0, 1.4));
        take.shot(new Shot(DIVE_AT, time -> {
            if (time < IMPACT + 2) {
                return behind.toward(crash, (time - DIVE_AT) / (DragonArts.DIVE + 2));
            }
            return time < RETURN ? crash.toward(calm, (time - IMPACT - 2) / 20) : calm.toward(eyes, (time - RETURN) / RETURNING);
        }));
    }
}

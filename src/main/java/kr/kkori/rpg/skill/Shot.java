package kr.kkori.rpg.skill;

import org.bukkit.Location;
import org.bukkit.util.Vector;

import java.util.function.DoubleFunction;

/**
 * 시네마틱의 한 컷. 컷이 바뀌면 화면이 바로 넘어간다.
 *
 * @param from 시작하는 시간(틱)
 * @param path 장면이 시작한 뒤로 흐른 시간에 따른 화면
 */
record Shot(int from, DoubleFunction<View> path) {

    /** @param focus 화면 한가운데에 오는 곳 */
    record View(Vector eye, Vector focus) {

        static View of(Location eye, Location focus) {
            return new View(eye.toVector(), focus.toVector());
        }

        /** 눈이 보는 그대로의 화면 */
        static View through(Location eye, double distance) {
            return new View(eye.toVector(), eye.toVector().add(eye.getDirection().multiply(distance)));
        }

        /** 이 화면에서 다른 화면으로 천천히 옮겨 간다. along은 0에서 1까지 */
        View toward(View other, double along) {
            double t = Fx.smooth(along);
            return new View(mix(eye, other.eye, t), mix(focus, other.focus, t));
        }

        private static Vector mix(Vector from, Vector to, double t) {
            return from.clone().multiply(1 - t).add(to.clone().multiply(t));
        }

        Vector direction() {
            Vector way = focus.clone().subtract(eye);
            return way.lengthSquared() < 1e-6 ? new Vector(0, 0, 1) : way.normalize();
        }
    }
}

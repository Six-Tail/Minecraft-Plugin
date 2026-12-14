package kr.kkori.rpg.skill;

import org.bukkit.Location;
import org.bukkit.util.Vector;

/** 입체 도형을 놓을 방향. 앞, 오른쪽, 위가 서로 직각이다. */
record Frame(Vector front, Vector side, Vector up) {

    static Frame of(Vector forward) {
        return of(forward, 0);
    }

    /** @param tilt 앞쪽을 축으로 기울인 각도. 90이면 오른쪽이 위를 향한다. */
    static Frame of(Vector forward, double tilt) {
        Vector front = forward.clone().normalize();
        Vector side = Fx.side(front);
        Vector up = side.getCrossProduct(front);
        double angle = Math.toRadians(tilt);
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        return new Frame(front, side.clone().multiply(cos).add(up.clone().multiply(sin)),
                up.multiply(cos).subtract(side.multiply(sin)));
    }

    /** center에서 오른쪽으로 x, 위로 y, 앞으로 z만큼 떨어진 곳 */
    Location at(Location center, double x, double y, double z) {
        return center.clone().add(side.getX() * x + up.getX() * y + front.getX() * z,
                side.getY() * x + up.getY() * y + front.getY() * z,
                side.getZ() * x + up.getZ() * y + front.getZ() * z);
    }

    Vector direction(double x, double y, double z) {
        return side.clone().multiply(x).add(up.clone().multiply(y)).add(front.clone().multiply(z));
    }
}

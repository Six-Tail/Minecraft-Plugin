package kr.kkori.rpg.skill;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.block.data.BlockData;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;
import java.util.function.Supplier;

/** 가루 입자로 허공에 그리는 검기, 마법진, 소용돌이, 용과 불새. 한 번에 나타나지 않고 붓으로 긋듯 이어서 그려진다. */
final class Strokes {

    private static final double GAP = 0.18;

    private final Plugin plugin;

    Strokes(Plugin plugin) {
        this.plugin = plugin;
    }

    private static void dot(Location at, int from, int to, double size) {
        Fx.glow(at, from, to, size, 1, 0);
    }

    private static int points(double length, double gap) {
        return Math.max(2, (int) Math.ceil(length / gap));
    }

    // 베기와 찌르기

    /**
     * 휘두른 검의 자취. 한쪽 끝에서 다른 쪽 끝으로 그어지고 가장자리에서 흰 조각이 흩날린다.
     *
     * @param tilt    0이면 수평, 90이면 세로로 내려친 모양
     * @param degrees 베는 범위
     */
    void slash(Location center, Vector forward, double tilt, double radius, double degrees, int ticks, Palette color) {
        Frame frame = Frame.of(forward, tilt);
        double reach = Math.toRadians(degrees);
        int points = points(reach * radius, GAP);
        int layers = radius < 2.4 ? 3 : 4;
        int[] done = {0, 0};
        Fx.repeat(plugin, ticks, () -> {
            int until = points * ++done[0] / ticks;
            for (; done[1] < until; done[1]++) {
                double along = (double) done[1] / points;
                crescent(center, frame, (0.5 - along) * reach, radius, Math.sin(Math.PI * along), layers, color, done[1]);
            }
            return true;
        });
    }

    /** 초승달 모양의 한 줄. 가운데로 갈수록 두껍다. */
    private static void crescent(Location center, Frame frame, double angle, double radius, double thickness, int layers,
                                 Palette color, int index) {
        double sin = Math.sin(angle);
        double cos = Math.cos(angle);
        for (int layer = 0; layer < layers; layer++) {
            double away = radius - Math.min(0.34, radius * 0.1) * layer * thickness;
            boolean inner = layer == layers - 1;
            dot(frame.at(center, sin * away, 0, cos * away), layer == 0 ? 0xFFFFFF : layer == 1 ? color.core() : color.main(),
                    layer == 0 ? color.core() : inner ? color.deep() : color.main(), (layer == 0 ? 0.9 : 1.2) + radius * 0.08);
        }
        if (index % 4 == 0) {
            Fx.drift(frame.at(center, sin * radius, 0, cos * radius), Particle.CLOUD,
                    frame.direction(sin * 0.12, Fx.random(-0.03, 0.06), cos * 0.12));
        }
    }

    /** 세 줄기로 나란히 할퀸 자국 */
    void claws(Location center, Vector forward, double tilt, double radius, double gap, int ticks, Palette color) {
        Frame frame = Frame.of(forward, tilt);
        for (int claw = -1; claw <= 1; claw++) {
            slash(frame.at(center, 0, claw * gap, claw == 0 ? radius * 0.12 : 0), forward, tilt, radius, 105, ticks, color);
        }
    }

    /** 날아가는 검기의 한순간 */
    void blade(Location center, Vector forward, double tilt, double width, Palette color) {
        Frame frame = Frame.of(forward, tilt);
        int points = points(width * 2.4, 0.2);
        for (int i = 0; i <= points; i++) {
            double side = 2.0 * i / points - 1;
            double bend = -side * side * width * 0.55;
            dot(frame.at(center, side * width, 0, bend), color.core(), color.main(), 0.9);
            dot(frame.at(center, side * width * 0.92, 0, bend - 0.3 * (1 - side * side)), color.main(), color.deep(), 1);
        }
    }

    void line(Location from, Location to, Palette color, double size) {
        Vector line = to.toVector().subtract(from.toVector());
        int points = points(line.length(), GAP);
        for (int i = 0; i <= points; i++) {
            double along = (double) i / points;
            dot(from.clone().add(line.clone().multiply(along)), along < 0.35 ? color.deep() : along < 0.75 ? color.main() : color.core(),
                    along < 0.5 ? color.deep() : color.main(), size * (0.6 + 0.6 * along));
        }
    }

    /** 나선을 그리며 뻗어 나가는 찌르기 */
    void drill(Location from, Vector direction, double length, double radius, int strands, int ticks, Palette color) {
        Frame frame = Frame.of(direction);
        int points = points(length, 0.1);
        int[] done = {0, 0};
        Fx.repeat(plugin, ticks, () -> {
            int until = points * ++done[0] / ticks;
            for (; done[1] < until; done[1]++) {
                double along = (double) done[1] / points;
                double wide = radius * (1 - along * 0.75);
                for (int strand = 0; strand < strands; strand++) {
                    double angle = along * length * 1.9 + Math.TAU * strand / strands;
                    dot(frame.at(from, Math.cos(angle) * wide, Math.sin(angle) * wide, along * length), color.main(), color.deep(), 1);
                }
                dot(frame.at(from, 0, 0, along * length), color.core(), color.main(), 1.2);
            }
            return true;
        });
    }

    /** direction을 감싸는 고리 */
    void hoop(Location center, Vector direction, double radius, Palette color) {
        Frame frame = Frame.of(direction);
        int points = points(Math.TAU * radius, 0.22);
        for (int i = 0; i < points; i++) {
            double angle = Math.TAU * i / points;
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);
            Location point = frame.at(center, cos * radius, sin * radius, 0);
            dot(point, color.core(), color.main(), 1);
            if (i % 3 == 0) {
                Fx.drift(point, Particle.CLOUD, frame.direction(cos * 0.1, sin * 0.1, 0));
            }
        }
    }

    // 터지는 모양

    /** 맞은 자리에서 튀는 빛. strong이면 폭발 고리가 함께 퍼진다. */
    void impact(Location at, Palette color, boolean strong) {
        Fx.glow(at, color.core(), color.main(), 1.3, strong ? 10 : 6, 0.35);
        Fx.glow(at, color.main(), color.deep(), 1.5, strong ? 12 : 6, 0.45);
        burst(at, Particle.CLOUD, strong ? 10 : 4, strong ? 0.22 : 0.12);
        Fx.particle(at, Particle.CRIT, strong ? 14 : 6, 0.25, 0.4);
        if (strong) {
            Fx.puff(at, 0.9);
        }
    }

    /** 사방으로 흩어지는 조각. 세게 터질수록 바깥에서 시작해, 한가운데에 선 사람의 시야를 덮지 않는다. */
    void burst(Location at, Particle particle, int count, double speed) {
        double gap = Math.min(1.6, speed * 3.2);
        for (int i = 0; i < count; i++) {
            Vector out = ball(i, count, Math.random() * Math.TAU);
            Fx.drift(at.clone().add(out.clone().multiply(gap)), particle, out.multiply(speed * Fx.random(0.6, 1.1)));
        }
    }

    /** 공 겉면에 고르게 놓인 count개 가운데 i번째 방향 */
    private static Vector ball(int i, int count, double turn) {
        double height = 1 - 2 * (i + 0.5) / count;
        double flat = Math.sqrt(1 - height * height);
        double angle = turn + i * 2.39996;
        return new Vector(Math.cos(angle) * flat, height, Math.sin(angle) * flat);
    }

    /** 커지며 퍼지는 빛의 구 */
    void nova(Location center, double radius, int ticks, Palette color) {
        int[] tick = {0};
        Fx.repeat(plugin, ticks, () -> {
            double grown = (double) ++tick[0] / ticks;
            int count = (int) (40 + 50 * grown);
            double turn = Math.random() * Math.TAU;
            for (int i = 0; i < count; i++) {
                Location at = center.clone().add(ball(i, count, turn).multiply(radius * grown));
                dot(at, grown < 0.5 ? color.core() : color.main(), grown < 0.5 ? color.main() : color.deep(), 1.6);
            }
            return true;
        });
    }

    /** 바닥을 따라 퍼지는 충격파 */
    void wave(Location ground, double radius, int ticks, Palette color) {
        Location low = ground.clone().add(0, 0.15, 0);
        Fx.ring(low, 0.6, (int) (14 + radius * 4), point ->
                Fx.drift(point, Particle.CLOUD, point.toVector().subtract(low.toVector()).normalize().multiply(radius * 0.085).setY(0.02)));
        int[] tick = {0};
        Fx.repeat(plugin, ticks, () -> {
            double away = radius * ++tick[0] / ticks;
            double gap = Math.max(0.32, away * 0.085); // 큰 충격파는 알갱이를 키우고 수를 줄인다
            Fx.ring(low, away, points(Math.TAU * away, gap), point -> dot(point, color.core(), color.main(), 1 + gap * 0.7));
            Fx.ring(low, away * 0.88, points(Math.TAU * away, gap * 1.6), point -> dot(point, color.main(), color.deep(), 1.3 + gap * 0.7));
            return true;
        });
    }

    /** 땅에서 하늘까지 치솟는 빛줄기 */
    void pillar(Location ground, double height, double radius, int ticks, Palette color) {
        int[] tick = {0};
        Fx.repeat(plugin, ticks, () -> {
            double wide = radius * (1 - (double) tick[0]++ / ticks * 0.6);
            for (double up = 0; up < height; up += 0.45) {
                double angle = Fx.random(0, Math.TAU);
                dot(spoke(ground, angle, wide).add(0, up + Fx.random(0, 0.4), 0), color.core(), color.main(), 2.4);
                dot(spoke(ground, angle + 2, wide * 0.4).add(0, up + Fx.random(0, 0.4), 0), 0xFFFFFF, color.core(), 2.8);
            }
            return true;
        });
    }

    /** 땅을 이루는 블록의 부스러기가 솟구친다. */
    void rubble(Location ground, int count, double radius) {
        BlockData block = Visuals.ground(ground);
        Fx.ring(ground.clone().add(0, 0.2, 0), radius, count, point -> {
            point.getWorld().spawnParticle(Particle.BLOCK, point, 6, 0.4, 0.3, 0.4, 0.2, block);
            point.getWorld().spawnParticle(Particle.DUST_PILLAR, point, 4, 0.3, 0, 0.3, 0.4, block);
        });
    }

    // 모이고 뿜는 빛

    /** 빛 구슬의 한순간 */
    void orb(Location center, double radius, int points, Palette color) {
        double turn = Math.random() * Math.TAU;
        for (int i = 0; i < points; i++) {
            dot(center.clone().add(ball(i, points, turn).multiply(radius)), i % 3 == 0 ? 0xFFFFFF : color.core(), color.main(),
                    0.9 + radius * 0.5);
        }
        Fx.glow(center, 0xFFFFFF, color.core(), Math.min(4, 1 + radius), 2, radius * 0.3);
    }

    /** 둘레의 조각이 center로 빨려 든다. */
    void inhale(Location center, double radius, Particle particle, int count) {
        for (int i = 0; i < count; i++) {
            Vector away = ball(i, count, Math.random() * Math.TAU).multiply(radius * Fx.random(0.7, 1.1));
            Fx.drift(center.clone().add(away), particle, away.clone().multiply(-0.065));
        }
    }

    /** 곧게 뿜어져 나가는 굵은 빛의 한순간. 매 틱 부르면 세 줄기가 감기며 뻗는다. */
    void beam(Location from, Location to, double radius, int time, Palette color) {
        Vector line = to.toVector().subtract(from.toVector());
        double length = line.length();
        Frame frame = Frame.of(line);
        for (double along = 0; along < length; along += 0.4) {
            double wide = radius * Math.min(1, 0.35 + along / length);
            Fx.glow(frame.at(from, 0, 0, along), 0xFFFFFF, color.core(), 1.6 + radius, 1, wide * 0.25);
            for (int strand = 0; strand < 3; strand++) {
                double angle = along * 0.9 - time * 0.8 + Math.TAU * strand / 3;
                dot(frame.at(from, Math.cos(angle) * wide, Math.sin(angle) * wide, along), color.main(), color.deep(), 1.7);
            }
            if (Math.random() < 0.3) {
                Fx.drift(frame.at(from, Fx.random(-wide, wide), Fx.random(-wide, wide), along), Particle.ELECTRIC_SPARK,
                        frame.direction(0, 0, 4));
            }
        }
    }

    /** 하늘에서 소용돌이치는 먹구름의 한순간 */
    void clouds(Location center, double radius, int time, int color) {
        for (int i = 0; i < 12; i++) {
            double away = radius * Math.sqrt((i + Math.random()) / 12);
            double angle = time * 0.06 + away * 0.55 + Math.TAU * (i % 3) / 3;
            Fx.glow(spoke(center, angle, away).add(0, Fx.random(-0.5, 0.5), 0), color, 0x0A0E18, 4, 1, 0.5);
            if (i % 4 == 0) {
                Fx.particle(spoke(center, angle + 0.5, away), Particle.CLOUD, 1, 0.4, 0.02);
            }
        }
    }

    /** 아래를 겨눈 거대한 빛의 검. tip이 칼끝이다. */
    void sword(Location tip, double length, double turn, Palette color) {
        Frame frame = new Frame(new Vector(Math.cos(turn), 0, Math.sin(turn)), new Vector(-Math.sin(turn), 0, Math.cos(turn)), new Vector(0, 1, 0));
        double blade = length * 0.72;
        for (double up = 0; up < blade; up += 0.3) {
            double wide = length * 0.075 * Math.min(1, up / (length * 0.16));
            for (int way : new int[] {-1, 1}) {
                Fx.drift(frame.at(tip, way * wide, up, 0), Particle.ELECTRIC_SPARK, new Vector());
                dot(frame.at(tip, way * wide * 0.6, up, 0), color.main(), color.deep(), 1.6);
            }
            dot(frame.at(tip, 0, up, 0), 0xFFFFFF, color.core(), 1.6);
        }
        for (double side = -1; side <= 1; side += 0.08) { // 양 끝이 치켜 올라간 코등이
            Location guard = frame.at(tip, side * length * 0.17, blade + side * side * length * 0.05, 0);
            dot(guard, color.core(), color.main(), 1.8);
            Fx.drift(guard, Particle.ELECTRIC_SPARK, new Vector());
        }
        for (double up = blade; up < length; up += 0.25) {
            dot(frame.at(tip, 0, up, 0), color.main(), color.deep(), 1.8);
        }
        orb(frame.at(tip, 0, length, 0), length * 0.03, 6, color);
    }

    // 진과 소용돌이

    /** 돌아가는 마법진. 두 겹의 원 안에 별이 있고 꼭짓점마다 작은 원이 붙는다. */
    void circle(Supplier<Location> ground, double radius, int ticks, Palette color) {
        int round = 5;
        double gap = Math.max(0.26, radius * 0.06);
        int[] tick = {0};
        Fx.repeat(plugin, ticks, () -> {
            int turn = tick[0]++;
            Location center = ground.get().clone().add(0, 0.12, 0);
            double angle = turn * 0.02;
            trace(points(Math.TAU * radius, gap), turn, round, along -> {
                dot(spoke(center, along * Math.TAU + angle, radius), color.core(), color.main(), 1.1);
                dot(spoke(center, along * Math.TAU - angle, radius * 0.84), color.main(), color.deep(), 1);
            });
            int corners = color.corners();
            for (int corner = 0; corner < corners; corner++) {
                Location from = spoke(center, Math.TAU * corner / corners + angle, radius * 0.84);
                Location to = spoke(center, Math.TAU * (corner + color.skip()) / corners + angle, radius * 0.84);
                Vector edge = to.toVector().subtract(from.toVector());
                trace(points(edge.length(), gap), turn, round,
                        along -> dot(from.clone().add(edge.clone().multiply(along)), color.main(), color.deep(), 0.9));
                Location knot = spoke(center, Math.TAU * corner / corners + angle, radius);
                trace(8, turn, round, along -> dot(spoke(knot, along * Math.TAU, radius * 0.11), color.core(), color.main(), 0.8));
            }
            return true;
        });
    }

    /** 점을 round번에 나누어 찍는다. 한꺼번에 깜빡이지 않고 흐르듯 이어진다. */
    private static void trace(int points, int turn, int round, DoubleConsumer draw) {
        for (int i = turn % round; i < points; i += round) {
            draw.accept((double) i / points);
        }
    }

    private static Location spoke(Location center, double angle, double radius) {
        return center.clone().add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
    }

    /** 발밑에서 휘감아 오르는 빛줄기 */
    void helix(Supplier<Location> base, double radius, double height, int strands, int ticks, Palette color) {
        int[] tick = {0};
        Fx.repeat(plugin, ticks, () -> {
            Location center = base.get();
            for (double step = 0; step < 1; step += 0.2) {
                double grown = (tick[0] + step) / ticks;
                for (int strand = 0; strand < strands; strand++) {
                    double angle = grown * Math.TAU * 1.5 + Math.TAU * strand / strands;
                    Location point = spoke(center, angle, radius * (1 - grown * 0.35)).add(0, grown * height, 0);
                    dot(point, color.core(), color.main(), 1.1);
                }
            }
            tick[0]++;
            return true;
        });
    }

    /** 위로 갈수록 넓어지는 소용돌이의 한순간 */
    void vortex(Location ground, double bottom, double top, double height, double turn, int strands, Palette color) {
        for (double up = 0; up < height; up += 0.28) {
            double grown = up / height;
            double radius = bottom + (top - bottom) * grown;
            for (int strand = 0; strand < strands; strand++) {
                Location point = spoke(ground, turn + grown * 5 + Math.TAU * strand / strands, radius).add(0, up, 0);
                dot(point, strand % 2 == 0 ? color.main() : color.core(), strand % 2 == 0 ? color.deep() : color.main(), 1.3);
            }
        }
    }

    /** 육각 무늬가 있는 등껍질 모양의 돔. rings는 가운데 육각형을 둘러싼 겹 */
    void shell(Location ground, double radius, int rings, int ticks, Palette color) {
        double flat = Math.sqrt(3);
        double far = flat * rings + 1.05;
        List<double[]> cells = new ArrayList<>();
        for (int q = -rings; q <= rings; q++) {
            for (int r = Math.max(-rings, -q - rings); r <= Math.min(rings, -q + rings); r++) {
                cells.add(new double[] {flat * (q + r / 2.0), 1.5 * r});
            }
        }
        int[] turn = {0};
        Fx.repeat(plugin, ticks, () -> {
            for (double[] cell : cells) {
                for (int corner = 0; corner < 6; corner++) {
                    double a = Math.PI / 6 + Math.PI / 3 * corner;
                    double b = a + Math.PI / 3;
                    trace(6, turn[0], 4, along -> {
                        double x = cell[0] + (Math.cos(a) * (1 - along) + Math.cos(b) * along) * 0.92;
                        double z = cell[1] + (Math.sin(a) * (1 - along) + Math.sin(b) * along) * 0.92;
                        double down = Math.min(1, Math.hypot(x, z) / far) * Math.PI / 2;
                        double angle = Math.atan2(z, x);
                        dot(spoke(ground, angle, Math.sin(down) * radius).add(0, Math.cos(down) * radius, 0),
                                color.core(), color.main(), 1);
                    });
                }
            }
            turn[0]++;
            return true;
        });
    }

    // 번개

    /** 지그재그로 꺾이며 두 곳을 잇는 번개. 곁가지가 갈라져 나온다. */
    void bolt(Location from, Location to, Palette color) {
        Vector line = to.toVector().subtract(from.toVector());
        double length = line.length();
        if (length < 0.4) {
            return;
        }
        int bends = Math.max(3, (int) (length / 0.8));
        Location last = from;
        for (int i = 1; i <= bends; i++) {
            double loose = i == bends ? 0 : Math.min(0.5, length * 0.09);
            Location next = from.clone().add(line.clone().multiply((double) i / bends)).add(Fx.random(-loose, loose),
                    Fx.random(-loose, loose), Fx.random(-loose, loose));
            streak(last, next, color, 1.2);
            if (i < bends && Math.random() < 0.4) {
                streak(next, next.clone().add(Fx.random(-0.9, 0.9), Fx.random(-0.7, 0.7), Fx.random(-0.9, 0.9)), color, 0.7);
            }
            Fx.particle(next, Particle.ELECTRIC_SPARK, 3, 0.08, 0.2);
            last = next;
        }
    }

    private static void streak(Location from, Location to, Palette color, double size) {
        Vector line = to.toVector().subtract(from.toVector());
        int points = points(line.length(), 0.12);
        for (int i = 0; i < points; i++) {
            dot(from.clone().add(line.clone().multiply((double) i / points)), color.core(), color.main(), size);
        }
    }

    // 생물

    /**
     * path를 따라 나는 용의 몸. 지나간 자리의 비늘이 천천히 흩어져 긴 몸통으로 보인다.
     *
     * @param path 시간(틱)에 따른 머리의 위치
     * @param head 매 틱 몸의 맨 앞과 나아가는 속도를 받는다
     */
    void dragon(DoubleFunction<Location> path, int ticks, double size, Palette color, HeadAction head) {
        int[] tick = {0, 0};
        Fx.repeat(plugin, ticks, () -> {
            double far = path.apply(tick[0] + 1).distance(path.apply(tick[0]));
            int rings = Math.clamp((int) Math.ceil(far / (size * 0.35)), 1, 4);
            for (double step = 0; step < 1; step += 1.0 / rings) {
                double time = tick[0] + step;
                Location at = path.apply(time);
                Vector ahead = path.apply(time + 0.3).toVector().subtract(at.toVector());
                if (ahead.lengthSquared() < 1e-6) {
                    continue;
                }
                Frame frame = Frame.of(ahead);
                scales(at, frame, size, tick[1]++ % 2 == 0, color);
            }
            Location at = path.apply(tick[0] + 1);
            Vector speed = path.apply(tick[0] + 2).toVector().subtract(at.toVector());
            if (speed.lengthSquared() > 1e-6) {
                head.at(at, speed);
            }
            tick[0]++;
            return true;
        });
    }

    interface HeadAction {

        /** @param speed 한 틱에 나아가는 거리와 방향 */
        void at(Location head, Vector speed);
    }

    private static void scales(Location at, Frame frame, double size, boolean dark, Palette color) {
        for (int i = 0; i < 6; i++) {
            double angle = Math.TAU * i / 6 + (dark ? Math.PI / 6 : 0);
            double height = Math.sin(angle);
            Location point = frame.at(at, Math.cos(angle) * 0.42 * size, height * 0.42 * size, 0);
            boolean belly = height < -0.6;
            dot(point, belly ? color.core() : dark ? color.deep() : color.main(), belly ? color.main() : color.deep(), 1.2 + size * 0.7);
        }
        for (int hair = 1; hair <= 2; hair++) { // 등줄기를 따라 날리는 갈기
            dot(frame.at(at, 0, (0.4 + hair * 0.2) * size, -0.12 * hair), color.core(), 0xFFFFFF, 0.8 + size * 0.5);
        }
        if (dark) {
            Fx.drift(frame.at(at, 0, 0.8 * size, 0), Particle.CLOUD, frame.direction(0, 0.05, -0.05));
        }
    }

    /**
     * 날개를 편 불새의 한순간
     *
     * @param flap 날개 끝의 높이. 양수면 위로 든다.
     */
    void bird(Location at, Vector forward, double flap, double size, Palette color) {
        bird(at, forward, new Vector(), flap, size, color);
    }

    /** @param speed 한 틱에 나아가는 거리와 방향. 흰 불꽃의 테두리가 함께 움직인다. */
    void bird(Location at, Vector forward, Vector speed, double flap, double size, Palette color) {
        Frame frame = Frame.of(forward);
        Vector drift = speed.clone().multiply(4);
        for (int way : new int[] {-1, 1}) { // 날개 앞자락과 깃 끝의 흰 불꽃
            for (double along = 0; along <= 1; along += 0.06 / Math.max(1, size * 0.7)) {
                double out = along * 3.3 * size;
                double up = (Math.sin(along * 2.1) * 0.7 + flap * along * along) * size;
                double back = -along * along * 1.1 * size;
                Fx.drift(frame.at(at, way * out, up + 0.08 * size, back + 0.08 * size), Particle.ELECTRIC_SPARK, drift);
                if ((int) (along * 100) % 3 == 0) {
                    double feather = (0.5 + Math.sin(along * Math.PI * 0.85) * 1.3) * size;
                    Fx.drift(frame.at(at, way * (out + feather * 0.15), up - feather * 0.45, back - feather * 0.75), Particle.FLAME,
                            frame.direction(way * 0.02, 0.01, -0.06));
                }
            }
            Fx.drift(frame.at(at, way * 0.13 * size, 0.92 * size, 1.45 * size), Particle.SOUL_FIRE_FLAME, frame.direction(0, 0.03, -0.05));
        }
        for (double beak = 0; beak < 0.5; beak += 0.08) {
            Fx.drift(frame.at(at, 0, (0.82 - beak * 0.35) * size, (1.5 + beak) * size), Particle.ELECTRIC_SPARK, drift);
        }
        for (int way : new int[] {-1, 1}) {
            for (double along = 0.06; along <= 1; along += 0.07) {
                double out = along * 3.3 * size;
                double up = (Math.sin(along * 2.1) * 0.7 + flap * along * along) * size;
                double back = -along * along * 1.1 * size;
                dot(frame.at(at, way * out, up, back), color.core(), color.main(), 1.3);
                double feather = (0.5 + Math.sin(along * Math.PI * 0.85) * 1.3) * size;
                for (int part = 1; part <= 3; part++) { // 뒤로 늘어진 깃
                    double drop = feather * part / 3;
                    dot(frame.at(at, way * (out + drop * 0.15), up - drop * 0.45, back - drop * 0.75),
                            part == 1 ? color.core() : color.main(), part == 3 ? color.deep() : color.main(), 1.4);
                }
            }
        }
        for (int tail = -1; tail <= 1; tail++) { // 세 갈래 꽁지깃
            for (double along = 0.4; along < 3.4; along += 0.25) {
                dot(frame.at(at, tail * along * 0.28 * size, (-along * 0.12 + Math.sin(along * 2 + flap) * 0.12) * size, -along * size),
                        along > 2.6 ? color.core() : color.main(), color.deep(), 1.2);
            }
        }
        for (double along = 0; along < 1.4; along += 0.14) { // 몸통에서 머리로 이어지는 목
            Fx.glow(frame.at(at, 0, along * along * 0.4 * size, along * size), color.core(), color.main(), 1.6, 2, 0.1 * size);
        }
        for (int crest = 1; crest <= 3; crest++) {
            dot(frame.at(at, 0, (0.85 + crest * 0.16) * size, (1.25 - crest * 0.16) * size), color.core(), color.core(), 1);
        }
    }
}

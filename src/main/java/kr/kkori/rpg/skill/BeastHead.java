package kr.kkori.rpg.skill;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;

/**
 * 입자만으로 그리는 사방신의 머리. 살은 색 가루로 채우고 뿔, 눈썹, 이빨, 수염은 번개 불꽃으로 긋는다.
 * 가루는 그 자리에 남아 흩어지지만 번개 불꽃은 두세 틱 만에 사라지고 속도를 따라 움직여, 날아가는 중에도 윤곽이 또렷하다.
 */
final class BeastHead {

    /** 머리의 한 점. 목이 이어지는 곳이 원점이고 앞이 z다. */
    private record Dot(double x, double y, double z, Tone tone) {
    }

    private enum Tone { CORE, MAIN, DEEP, MARK }

    /** 머리의 생김새. 한 번만 만들어 두고 쓴다. */
    static final class Shape {

        private static final double GAP = 0.12;

        private final List<Dot> skin = new ArrayList<>();
        private final List<Dot> jawSkin = new ArrayList<>();
        private final List<Dot> lines = new ArrayList<>();
        private final List<Dot> jawLines = new ArrayList<>();
        private Dot eye;
        private int eyeColor;
        private boolean mane;
        /** 입안의 색. 0이면 빛이 새어 나온다. */
        private int mouth;

        /**
         * 단면을 이은 겉면
         *
         * @param cuts 앞뒤로 자른 단면들: 위치, 반폭, 위, 아래
         * @param way  1이면 위쪽 반, -1이면 아래쪽 반만 만든다
         */
        private static void surface(List<Dot> dots, double[][] cuts, int way) {
            for (int cut = 0; cut + 1 < cuts.length; cut++) {
                double[] from = cuts[cut];
                double[] to = cuts[cut + 1];
                int rows = (int) Math.ceil((to[0] - from[0]) / GAP);
                for (int row = 0; row < rows; row++) {
                    double along = (double) row / rows;
                    double width = from[1] + (to[1] - from[1]) * along;
                    double top = from[2] + (to[2] - from[2]) * along;
                    double bottom = from[3] + (to[3] - from[3]) * along;
                    double base = way > 0 ? bottom : top;
                    double peak = way > 0 ? top : bottom;
                    int steps = (int) Math.ceil((width * 2 + Math.abs(peak - base)) / GAP);
                    for (int step = 0; step <= steps; step++) {
                        double angle = Math.PI * step / steps;
                        double lift = Math.sin(angle);
                        Tone tone = way < 0 ? Tone.DEEP : lift > 0.97 ? Tone.CORE : lift > 0.45 ? Tone.MAIN : Tone.DEEP;
                        dots.add(new Dot(Math.cos(angle) * width, base + (peak - base) * lift, from[0] + (to[0] - from[0]) * along, tone));
                    }
                }
            }
        }

        private Shape skull(double[][] cuts, double[][] jaw) {
            surface(skin, cuts, 1);
            surface(jawSkin, jaw, -1);
            return this;
        }

        /** 세 점을 지나는 굽은 선을 양쪽에 긋는다. */
        private Shape line(double... p) {
            curve(lines, 0.11, Tone.CORE, p);
            return this;
        }

        private Shape jawLine(double... p) {
            curve(jawLines, 0.11, Tone.CORE, p);
            return this;
        }

        /** 살 위의 짙은 무늬 */
        private Shape stripe(double... p) {
            curve(skin, 0.06, Tone.MARK, p);
            return this;
        }

        private static void curve(List<Dot> dots, double gap, Tone tone, double... p) {
            double length = Math.hypot(Math.hypot(p[3] - p[0], p[4] - p[1]), p[5] - p[2])
                    + Math.hypot(Math.hypot(p[6] - p[3], p[7] - p[4]), p[8] - p[5]);
            int points = (int) Math.ceil(length / gap);
            for (int i = 0; i <= points; i++) {
                double t = (double) i / points;
                double a = (1 - t) * (1 - t);
                double b = 2 * t * (1 - t);
                double c = t * t;
                for (int way : new int[] {-1, 1}) {
                    dots.add(new Dot(way * (a * p[0] + b * p[3] + c * p[6]), a * p[1] + b * p[4] + c * p[7], a * p[2] + b * p[5] + c * p[8], tone));
                }
            }
        }

        private Shape teeth(double from, double until, double gap, double wide, double top, double small, double big) {
            for (double at = from; at < until; at += gap) {
                fang(lines, wide, top, at, at + gap >= until ? -big : -small);
                fang(jawLines, wide * 0.8, top - 0.06, at - 0.13, at + gap >= until ? big * 0.85 : small * 0.8);
            }
            return this;
        }

        private static void fang(List<Dot> dots, double x, double y, double z, double length) {
            for (double part = 0; part <= 1; part += Math.abs(length) > 0.2 ? 0.25 : 0.5) {
                for (int way : new int[] {-1, 1}) {
                    dots.add(new Dot(way * x * (1 - part * 0.1), y + length * part, z, Tone.CORE));
                }
            }
        }

        private Shape eye(double x, double y, double z, int color) {
            eye = new Dot(x, y, z, Tone.CORE);
            eyeColor = color;
            return this;
        }

        private Shape mouth(int color) {
            mouth = color;
            return this;
        }

        private Shape mane() {
            mane = true;
            return this;
        }
    }

    static final Shape DRAGON = new Shape()
            .skull(new double[][] {{0, 0.42, 0.40, -0.32}, {0.35, 0.52, 0.56, -0.28}, {0.62, 0.50, 0.62, -0.20}, {0.85, 0.36, 0.42, -0.12},
                            {1.2, 0.30, 0.31, -0.08}, {1.55, 0.30, 0.29, -0.06}, {1.78, 0.35, 0.40, -0.05}, {1.98, 0.20, 0.16, -0.02}},
                    new double[][] {{0.1, 0.40, -0.14, -0.40}, {0.6, 0.32, -0.14, -0.38}, {1.1, 0.25, -0.14, -0.32}, {1.5, 0.24, -0.12, -0.32},
                            {1.7, 0.12, -0.12, -0.22}})
            .line(0.22, 0.56, 0.35, 0.40, 1.15, -0.10, 0.72, 1.50, -1.05) // 뿔
            .line(0.36, 0.98, -0.05, 0.50, 1.30, 0.10, 0.52, 1.50, 0.35)
            .line(0.52, 1.28, -0.45, 0.85, 1.35, -0.45, 1.05, 1.60, -0.55)
            .line(0.16, 0.46, 1.02, 0.40, 0.56, 0.95, 0.66, 0.80, 0.48) // 치켜뜬 눈썹
            .line(0.35, 0.10, 1.80, 1.00, 0.70, 1.90, 1.45, -0.20, 0.50) // 긴 수염
            .line(0.30, -0.05, 0.75, 0.31, -0.07, 1.30, 0.22, -0.03, 1.95) // 입가
            .line(0.45, 0.05, 0.25, 0.80, 0.05, 0.00, 1.00, 0.25, -0.40) // 볼의 가시
            .line(0.42, -0.20, 0.20, 0.70, -0.35, -0.05, 0.85, -0.30, -0.45)
            .jawLine(0.12, -0.28, 1.65, 0.22, -0.60, 1.50, 0.10, -0.85, 1.05) // 턱수염
            .jawLine(0.36, -0.15, 0.30, 0.27, -0.14, 1.00, 0.12, -0.13, 1.70)
            .teeth(0.85, 1.9, 0.2, 0.29, -0.07, 0.17, 0.34)
            .eye(0.47, 0.46, 0.86, 0xFFC83A).mane();

    static final Shape TIGER = new Shape()
            .skull(new double[][] {{0, 0.60, 0.46, -0.46}, {0.3, 0.74, 0.62, -0.46}, {0.62, 0.70, 0.58, -0.36}, {0.86, 0.48, 0.36, -0.26},
                            {1.15, 0.40, 0.25, -0.18}, {1.40, 0.36, 0.20, -0.14}, {1.54, 0.18, 0.08, -0.10}},
                    new double[][] {{0.1, 0.50, -0.26, -0.62}, {0.6, 0.42, -0.26, -0.58}, {1.1, 0.33, -0.24, -0.50}, {1.38, 0.20, -0.20, -0.40}})
            .line(0.46, 0.56, 0.22, 0.54, 0.84, 0.16, 0.70, 0.80, 0.12) // 뒤로 젖힌 작은 귀
            .line(0.70, 0.80, 0.12, 0.80, 0.66, 0.12, 0.76, 0.46, 0.18)
            .line(0.07, 0.30, 1.04, 0.34, 0.36, 0.98, 0.72, 0.70, 0.52) // 안쪽으로 내리꽂힌 눈썹
            .line(0.07, 0.30, 1.04, 0.10, 0.24, 1.28, 0.16, 0.12, 1.50) // 찡그린 콧등
            .line(0.04, 0.06, 1.56, 0.26, 0.04, 1.52, 0.42, -0.24, 1.10) // 말려 올라간 윗입술
            .line(0.42, -0.24, 1.10, 0.50, -0.30, 0.75, 0.52, -0.34, 0.40)
            .line(0.36, 0.00, 1.40, 0.62, 0.02, 1.35, 0.80, -0.16, 1.05) // 짧은 수염
            .line(0.74, 0.34, 0.25, 1.00, 0.36, 0.05, 1.22, 0.56, -0.30) // 볼에서 뻗친 갈기
            .line(0.76, 0.14, 0.28, 1.06, 0.06, 0.08, 1.34, 0.14, -0.28)
            .line(0.74, -0.08, 0.28, 1.04, -0.24, 0.10, 1.34, -0.28, -0.22)
            .line(0.68, -0.30, 0.28, 0.94, -0.56, 0.14, 1.18, -0.70, -0.14)
            .line(0.52, -0.50, 0.30, 0.66, -0.82, 0.20, 0.82, -1.02, -0.05)
            .jawLine(0.46, -0.28, 0.20, 0.37, -0.26, 0.90, 0.16, -0.22, 1.40)
            .jawLine(0.10, -0.40, 1.30, 0.20, -0.64, 1.10, 0.14, -0.86, 0.80)
            .stripe(0.00, 0.62, 0.68, 0.00, 0.50, 0.80, 0.00, 0.36, 0.95) // 이마의 왕(王) 무늬
            .stripe(0.00, 0.62, 0.68, 0.16, 0.61, 0.67, 0.32, 0.55, 0.64)
            .stripe(0.00, 0.50, 0.80, 0.12, 0.49, 0.79, 0.23, 0.45, 0.77)
            .stripe(0.00, 0.38, 0.93, 0.08, 0.38, 0.92, 0.15, 0.36, 0.90)
            .stripe(0.78, 0.30, 0.46, 0.80, 0.18, 0.34, 0.76, 0.06, 0.14) // 볼의 줄무늬
            .stripe(0.76, 0.06, 0.52, 0.80, -0.08, 0.38, 0.74, -0.22, 0.16)
            .stripe(0.70, -0.16, 0.56, 0.74, -0.30, 0.40, 0.66, -0.44, 0.20)
            .teeth(0.92, 1.44, 0.16, 0.28, -0.12, 0.16, 0.50)
            .eye(0.40, 0.34, 0.98, 0x3CC0FF).mouth(0xC01C34);

    static final Shape TORTOISE = new Shape()
            .skull(new double[][] {{0, 0.42, 0.34, -0.40}, {0.45, 0.50, 0.50, -0.36}, {0.85, 0.48, 0.48, -0.28}, {1.15, 0.36, 0.30, -0.20},
                            {1.36, 0.20, 0.12, -0.22}, {1.46, 0.08, -0.06, -0.26}},
                    new double[][] {{0.1, 0.40, -0.24, -0.46}, {0.6, 0.38, -0.22, -0.46}, {1.0, 0.28, -0.20, -0.38}, {1.28, 0.12, -0.20, -0.30}})
            .line(0.14, 0.40, 1.08, 0.38, 0.50, 1.00, 0.60, 0.62, 0.58) // 눈두덩
            .line(0.24, 0.50, 0.50, 0.34, 0.86, 0.20, 0.56, 1.02, -0.35) // 짧은 뿔
            .line(0.04, -0.28, 1.48, 0.30, -0.16, 1.25, 0.46, -0.22, 0.50) // 부리
            .line(0.48, 0.00, 0.30, 0.80, 0.02, 0.10, 0.98, 0.20, -0.25)
            .line(0.46, -0.24, 0.25, 0.72, -0.40, 0.05, 0.86, -0.38, -0.30)
            .jawLine(0.40, -0.24, 0.20, 0.34, -0.21, 0.80, 0.08, -0.20, 1.28)
            .jawLine(0.10, -0.34, 1.10, 0.16, -0.62, 0.95, 0.08, -0.90, 0.60)
            .stripe(0.00, 0.54, 0.30, 0.16, 0.52, 0.45, 0.00, 0.50, 0.62) // 머리의 육각 무늬
            .stripe(0.30, 0.44, 0.30, 0.44, 0.36, 0.45, 0.32, 0.40, 0.66)
            .eye(0.44, 0.34, 0.96, 0xFFD45A);

    static final Shape SERPENT = new Shape()
            .skull(new double[][] {{0, 0.40, 0.30, -0.24}, {0.45, 0.50, 0.36, -0.20}, {0.95, 0.36, 0.26, -0.12}, {1.35, 0.20, 0.14, -0.06}},
                    new double[][] {{0.1, 0.36, -0.12, -0.30}, {0.8, 0.28, -0.10, -0.26}, {1.2, 0.14, -0.08, -0.18}})
            .line(0.12, 0.30, 1.00, 0.30, 0.36, 0.90, 0.48, 0.44, 0.55)
            .line(0.16, -0.06, 1.30, 0.34, -0.10, 0.90, 0.42, -0.16, 0.35)
            .jawLine(0.02, -0.12, 1.20, 0.03, -0.18, 1.55, 0.12, -0.30, 1.85) // 갈라진 혀
            .teeth(1.0, 1.25, 0.2, 0.20, -0.06, 0.3, 0.3)
            .eye(0.36, 0.22, 0.86, 0xFF5A4A);

    /** 턱이 돌아가는 축과 가장 크게 벌린 각도 */
    private static final double HINGE_Y = -0.16;
    private static final double HINGE_Z = 0.2;
    private static final double WIDEST = Math.toRadians(40);
    /** 번개 불꽃은 받은 속도의 1/4로 움직인다 */
    private static final double SPARK_SPEED = 4;
    private static final int MARK_COLOR = 0x10182C;

    private final Shape shape;
    private final Palette color;
    private int drawn;

    BeastHead(Shape shape, Palette color) {
        this.shape = shape;
        this.color = color;
    }

    /**
     * 머리의 한순간. 매 틱 부른다.
     *
     * @param neck  목이 이어지는 곳
     * @param speed 한 틱에 나아가는 거리와 방향. 멈춰 있으면 0
     * @param open  입을 벌린 정도(0~1)
     */
    void draw(Location neck, Frame frame, Vector speed, double size, double open) {
        int tick = drawn++;
        double bite = open * WIDEST;
        int sparse = size < 1.6 ? 2 : 1; // 작은 머리는 점이 겹치므로 반만 찍는다
        // 멈춰 있으면 가루가 같은 자리에 쌓이므로 더 드문드문 찍는다
        int stride = (speed.lengthSquared() < 1e-4 ? 5 : 3) * sparse;
        for (int i = tick % stride; i < shape.skin.size(); i += stride) {
            dust(neck, frame, size, shape.skin.get(i));
        }
        for (int i = tick % stride; i < shape.jawSkin.size(); i += stride) {
            dust(neck, frame, size, swing(shape.jawSkin.get(i), bite));
        }
        Vector drift = speed.clone().multiply(SPARK_SPEED);
        if (tick % 2 == 0) {
            for (int i = 0; i < shape.lines.size(); i++) {
                if (i / 2 % sparse == 0) { // 좌우 한 쌍씩 이어져 있다
                    spark(neck, frame, size, shape.lines.get(i), drift);
                }
            }
            for (int i = 0; i < shape.jawLines.size(); i++) {
                if (i / 2 % sparse == 0) {
                    spark(neck, frame, size, swing(shape.jawLines.get(i), bite), drift);
                }
            }
        }
        for (int way : new int[] {-1, 1}) {
            eye(neck, frame, size, way, drift);
        }
        if (shape.mane) {
            mane(neck, frame, size, tick);
        }
        Location throat = at(neck, frame, size, new Dot(0, -0.16 - open * 0.22, 0.8, Tone.CORE));
        if (shape.mouth == 0) {
            Fx.glow(throat, 0xFFFFFF, color.core(), Math.min(4, 0.55 * size), 2, 0.08 * size);
        } else if (open > 0.3) {
            Fx.glow(throat, shape.mouth, 0x3A0810, Math.min(4, 0.55 * size), 4, 0.11 * size);
        }
    }

    /** 불꽃이 새어 나오는 눈 */
    private void eye(Location neck, Frame frame, double size, int way, Vector drift) {
        Dot eye = shape.eye;
        for (double along = -1; along <= 1; along += 0.5) {
            spark(neck, frame, size, new Dot(way * (eye.x + along * 0.08), eye.y + along * 0.06, eye.z + 0.06 - along * 0.14, Tone.CORE), drift);
        }
        Location at = at(neck, frame, size, new Dot(way * eye.x, eye.y, eye.z, Tone.CORE));
        Fx.glow(at, shape.eyeColor, shape.eyeColor, Math.min(4, 0.5 + size * 0.5), 2, 0.03 * size);
        Fx.drift(at, Particle.SOUL_FIRE_FLAME, frame.direction(way * 0.04, 0.05, -0.08));
    }

    /** 목덜미에서 뒤로 날리는 갈기 */
    private void mane(Location neck, Frame frame, double size, int tick) {
        for (int strand = 0; strand < 9; strand++) {
            double angle = Math.toRadians(-20 + strand * 27.5);
            double wave = Math.sin(tick * 0.6 + strand) * 0.12;
            double along = (tick + strand) % 4 / 4.0;
            double away = 0.45 + along * 0.55;
            dust(neck, frame, size, new Dot(Math.cos(angle) * away + wave, 0.05 + Math.sin(angle) * away, 0.05 - along,
                    along < 0.5 ? Tone.MAIN : Tone.CORE));
        }
    }

    private static Dot swing(Dot dot, double bite) {
        double y = dot.y - HINGE_Y;
        double z = dot.z - HINGE_Z;
        return new Dot(dot.x, HINGE_Y + y * Math.cos(bite) - z * Math.sin(bite), HINGE_Z + z * Math.cos(bite) + y * Math.sin(bite), dot.tone);
    }

    private static Location at(Location neck, Frame frame, double size, Dot dot) {
        return frame.at(neck, dot.x * size, dot.y * size, dot.z * size);
    }

    private void dust(Location neck, Frame frame, double size, Dot dot) {
        int from = switch (dot.tone) {
            case CORE -> color.core();
            case MAIN -> color.main();
            case DEEP -> color.deep();
            case MARK -> MARK_COLOR;
        };
        Fx.glow(at(neck, frame, size, dot), from, dot.tone == Tone.CORE ? color.main() : from, Math.min(4, 0.35 + size * 0.45), 1, 0);
    }

    private static void spark(Location neck, Frame frame, double size, Dot dot, Vector drift) {
        Fx.drift(at(neck, frame, size, dot), Particle.ELECTRIC_SPARK, drift);
    }
}

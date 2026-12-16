package kr.kkori.rpg.skill;

import kr.kkori.rpg.skill.Shot.View;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.function.DoubleFunction;

/** 사방신 궁극기마다 다른 카메라. 모두 1인칭으로 보여 주어야 하면 null을 돌려준다. */
final class GuardianFilms {

    private GuardianFilms() {
    }

    /** @param perch 용이 멈추어 내려다보는 곳 */
    static Film ascension(Cinema cinema, Player player, Location center, Location perch, Vector front, int glare, int breath, int dive, int impact) {
        Film film = Film.roll(cinema, player, front, Film.length(impact), center, 11, perch.clone().add(0, 2, 0));
        if (film == null) {
            return null;
        }
        Location home = film.home();
        double away = Math.max(6, home.distance(center));
        double far = away * 0.7 + 4.5;
        Location middle = film.from(home, away / 2, 0, 0);
        return film.raise(impact).shake(breath, dive - breath, 0.12)
                .opening(away)
                // 휘감아 오르는 용을 따라 돌며 함께 떠오른다
                .orbit(33, glare - 8, center, ends(-38, 17), ends(11.5, 10), ends(2.5, 10.5), ends(1.8, 6))
                // 내려다보는 용의 얼굴. 흩어지는 몸통 바깥에서 본다
                .pan(glare - 8, breath - 3, View.of(film.from(perch, -12.5, 8.5, -2.6), film.from(perch, -2, 0, -0.8)),
                        View.of(film.from(perch, -9.5, 5.5, -0.8), film.from(perch, -2.2, 0, -0.3)))
                // 칼을 든 사람과 숨결을 뿜는 용을 옆에서 함께 담는다
                .pan(breath - 3, dive, View.of(film.from(middle, -1, far, 1.2), film.from(middle, 1.5, 0, 4)),
                        View.of(film.from(middle, -1.5, far * 0.85, 1.4), film.from(middle, 1, 0, 3.8)))
                .finale(dive, impact, new Location[] {center}, 3.4);
    }

    /** @param mark 뇌검이 떨어질 곳. forge에 정해진다. */
    static Film judgment(Cinema cinema, Player player, Vector front, Location[] mark, int strikes, int forge, int fall, int impact) {
        Film film = Film.roll(cinema, player, front, Film.length(impact), player.getLocation(), 12);
        if (film == null) {
            return null;
        }
        Location home = film.home();
        int close = strikes + 34;
        return film.raise(impact).turn(forge + 2, mark)
                .opening(8)
                // 벼락이 쏟아지는 한복판을 돈다
                .orbit(33, close, home, ends(-70, 10), ends(13, 11), ends(5.5, 3), ends(3, 3.4))
                // 치켜든 칼 아래에서 하늘의 진을 올려다본다
                .pan(close, forge + 3, View.of(film.from(home, 3.6, 2, 0.5), film.from(home, 0, 0, 2.8)),
                        View.of(film.from(home, 2.6, -1.2, 0.4), film.from(home, 0, 0, 3)))
                // 번개가 모여 검이 되는 하늘
                .shot(forge + 3, time -> {
                    Location goal = mark[0] == null ? film.from(home, 6, 0, 0) : mark[0];
                    double along = (time - forge - 3) / (fall - forge - 3);
                    return View.of(film.from(goal, -7, 14, 2), film.from(goal, 0, 0, 7.5))
                            .toward(View.of(film.from(goal, -5, 11.5, 1.4), film.from(goal, 0, 0, 7)), along);
                })
                .finale(fall - 2, impact, mark, 7);
    }

    /**
     * @param neck   백호가 하늘에서 나타나는 곳
     * @param pounce 백호가 내리꽂히는 시간
     * @param bite   물어뜯는 시간
     */
    static Film descent(Cinema cinema, Player player, Vector front, Location goal, Location neck, int slam, int pounce, int bite) {
        Film film = Film.roll(cinema, player, front, Film.length(bite), goal, 9, neck);
        if (film == null) {
            return null;
        }
        Location home = film.home();
        double away = Math.max(6, home.distance(goal));
        double pull = Math.max(0, 6 - home.distance(goal)) * 0.45;
        View behind = View.of(film.from(home, -3.4 - pull, 2, 1.4), film.from(home, away, 0, 4.5));
        View crash = View.of(film.from(home, -3.2 - pull, 1.9, 1.5), film.from(home, away, 0, 1.8));
        return film.raise(pounce).shake(pounce + 7, 24, 0.12).shake(bite, 16, 0.4)
                .opening(away)
                // 달빛 아래에서 내려다보며 울부짖는 백호
                .pan(24, slam - 4, View.of(film.from(goal, -8.5, 5.5, 1.6), film.from(neck, -1.5, 0, 0)),
                        View.of(film.from(goal, -6, 3.2, 3), film.from(neck, -1.5, 0, 0.6)))
                // 등 뒤에서 본 도약과 도끼질
                .shot(slam - 4, time -> behind.toward(crash, (time - slam + 4) / (pounce + 2 - slam + 4)))
                // 휩쓰는 발톱
                .orbit(pounce + 8, pounce + 30, goal, ends(-40, 12), ends(9.5, 8), ends(2, 3), ends(1.6, 1.6))
                // 먹잇감 너머에서 벌어지는 입
                .finale(pounce + 30, bite, new Location[] {goal}, 2.6);
    }

    /** @param burst 백호의 혼이 몸에 깃드는 시간 */
    static Film hunt(Cinema cinema, Player player, Vector front, int rush, int burst) {
        Film film = Film.roll(cinema, player, front, Film.lengthTo(burst + 34), player.getLocation(), 8, player.getLocation().add(front.clone().multiply(10)).add(0, 5, 0));
        if (film == null) {
            return null;
        }
        Location home = film.home();
        return film.raise(burst)
                .opening(10)
                // 떠오른 달 앞에서 마주 선 백호와 사람
                .pan(26, rush, View.of(film.from(home, 3.5, 10.5, 1.4), film.from(home, 4.2, 0, 2.6)),
                        View.of(film.from(home, 3.2, 8.5, 1.6), film.from(home, 3.6, 0, 2.2)))
                // 등 뒤에서 몸으로 뛰어드는 백호를 보고, 앞으로 넘어가 혼이 깃든 모습을 담는다
                .pan(rush, burst, View.of(film.from(home, -3.6, 2, 1.5), film.from(home, 8, 0, 2.4)),
                        View.of(film.from(home, -4, 2.2, 1.6), film.from(home, 8, 0, 1.8)))
                .pan(burst + 1, burst + 34, View.of(film.from(home, 9.5, 4.5, 1.3), film.from(home, 0, 0, 3)),
                        View.of(film.from(home, 7, 2, 1.1), film.from(home, 0, 0, 2)))
                .cutBack(burst + 34);
    }

    /** @param flight 시간에 따른 주작의 위치. 알에서 깨어날 때부터 하늘에 멈출 때까지 */
    static Film phoenix(Cinema cinema, Player player, Vector front, Location center, Location egg, Location sky, DoubleFunction<Location> flight,
                        int hatch, int swoop, int rain, int dive, int impact) {
        Film film = Film.roll(cinema, player, front, Film.length(impact), center, 11, sky.clone().add(0, 1, 0), egg);
        if (film == null) {
            return null;
        }
        Location home = film.home();
        double away = home.distance(center);
        return film.raise(impact).shake(hatch, 12, 0.2)
                .opening(away)
                // 하늘에 뜬 불의 알이 깨어난다
                .pan(26, swoop, View.of(film.from(egg, -5, 7, -3.6), film.from(egg, 0, 0, -0.6)),
                        View.of(film.from(egg, -4, 8.5, -3), film.from(egg, 0, 0, 0)))
                // 적진을 가르고 솟구치는 주작을 좇는다
                .shot(swoop, time -> {
                    double along = (time - swoop) / (rain - swoop);
                    Location eye = film.from(center, -3 + 2 * along, 14, 3.5 - along);
                    Location bird = flight.apply(Math.min(time, rain));
                    Vector look = center.toVector().add(new Vector(0, 3, 0)).multiply(0.45).add(bird.toVector().multiply(0.55));
                    return new View(eye.toVector(), look);
                })
                // 불의 깃이 쏟아지는 하늘
                .pan(rain, dive, View.of(film.from(center, -10, 7, 1.4), film.from(center, 1.5, 0, 6)),
                        View.of(film.from(center, -11.5, 3.5, 1.8), film.from(center, 1.5, 0, 5.4)))
                .finale(dive, impact, new Location[] {center}, 4.5);
    }

    /** @param crack 알이 깨지는 시간 */
    static Film rebirth(Cinema cinema, Player player, Vector front, int crack) {
        Film film = Film.roll(cinema, player, front, Film.lengthTo(crack + 40), player.getLocation(), 7);
        if (film == null) {
            return null;
        }
        return film.raise(crack)
                .opening(8)
                // 몸을 감싸는 불의 알을 돈다
                .orbit(22, crack + 3, film.home(), ends(-10, 62), ends(6, 4.8), ends(1, 1.9), ends(1.5, 1.6))
                // 활짝 편 불의 날개를 앞에서 마주 본다
                .pan(crack + 3, crack + 40, View.of(film.from(film.home(), 8, 3.4, 0.8), film.from(film.home(), 0, 0, 2.2)),
                        View.of(film.from(film.home(), 6.5, 0.8, 1.1), film.from(film.home(), 0, 0, 2.5)))
                .cutBack(crack + 40);
    }

    /** 쓰러졌다가 되살아난다. @param burst 불꽃이 터지는 시간 */
    static Film revival(Cinema cinema, Player player, Vector front, int burst) {
        Film film = Film.roll(cinema, player, front, Film.lengthTo(burst + 46), player.getLocation(), 11);
        if (film == null) {
            return null;
        }
        Location home = film.home();
        return film.raise(burst + 2).shake(burst, 16, 0.35)
                .opening(8)
                // 흩어진 불씨가 모이는 알
                .orbit(16, burst + 4, home, ends(20, 60), ends(10, 11), ends(1.4, 1.2), ends(1.8, 2.8))
                // 머리 위로 솟아오르는 주작
                .pan(burst + 4, burst + 46, View.of(film.from(home, 11.5, 4, 0.8), film.from(home, 0, 0, 4)),
                        View.of(film.from(home, 12.5, 1.5, 1.4), film.from(home, 0, 0, 7.5)))
                .cutBack(burst + 46);
    }

    /** @param end 파도가 부서지는 곳 */
    static Film tidalWave(Cinema cinema, Player player, Vector front, Location end, int first, int crash, int emerge, int slam) {
        Film film = Film.roll(cinema, player, front, Film.length(slam), end, 8, player.getLocation().add(0, 3, 0));
        if (film == null) {
            return null;
        }
        Location home = film.home();
        return film.raise(slam)
                // 등 뒤에서 일어서는 바다를 앞에서 마주 본다
                .opening(16)
                .pan(14, first + 3, View.of(film.from(home, 6.5, 2.6, 0.7), film.from(home, -2, 0, 2.4)),
                        View.of(film.from(home, 7.5, 5, 1.6), film.from(home, 0, 0, 2.2)))
                // 파도를 따라 옆에서 달린다
                .pan(first + 3, crash, View.of(film.from(home, 1, 13, 5), film.from(home, 5, 0, 1.2)),
                        View.of(film.from(home, 12, 12, 4.4), film.from(home, 15, 0, 1.2)))
                .orbit(crash, emerge + 2, end, ends(-25, -50), ends(13, 11.5), ends(6.5, 4), ends(1, 1.8))
                // 소용돌이에서 고개를 드는 현무의 얼굴
                .pan(emerge + 2, slam - 9, View.of(film.from(end, -9.5, 5, 1.4), film.from(end, 3, 0, 2.6)),
                        View.of(film.from(end, -7.5, 3.2, 2), film.from(end, 3.5, 0, 3.8)))
                .finale(slam - 9, slam, new Location[] {end}, 4.5);
    }

    /** @param roar 현무가 포효하는 시간 */
    static Film sanctuary(Cinema cinema, Player player, Vector front, double radius, int roar) {
        int close = roar + 36;
        Film film = Film.roll(cinema, player, front, Film.length(close - 20), player.getLocation(), 8, player.getLocation().add(front.clone().multiply(radius + 3)).add(0, 2, 0));
        if (film == null) {
            return null;
        }
        Location home = film.home();
        return film.raise(roar)
                .opening(8)
                // 진 밖에서 마주 본 현무의 머리와 등껍질
                .pan(roar - 8, roar + 18, View.of(film.from(home, radius + 11, 5, 1), film.from(home, radius - 2, 0, 2.6)),
                        View.of(film.from(home, radius + 8.5, 3, 1.4), film.from(home, radius - 2, 0, 3)))
                // 둘레를 감아 도는 뱀을 높은 곳에서 본다
                .orbit(roar + 18, close, home, ends(-60, -85), ends(12, 11), ends(8, 6.5), ends(0.5, 1))
                .finale(close, close - 20, new Location[] {film.from(home, 9, 0, 0)}, 1.6);
    }

    private static double[] ends(double first, double last) {
        return new double[] {first, last};
    }
}

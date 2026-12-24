package kr.kkori.rpg.skill;

import kr.kkori.rpg.combat.CombatListener;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 단검과 창의 스킬 */
final class AgileArts extends Arts {

    private static final int VEIL_TICKS = 120;
    /** 대상의 뒤로 이동한 뒤 위아래로 기울일 수 있는 최대 각도 */
    private static final float MAX_TILT = 30;

    private final Passives passives;

    AgileArts(Plugin plugin, CombatListener combat, Visuals visuals, Passives passives) {
        super(plugin, combat, visuals);
        this.passives = passives;
    }

    void twinStab(Cast cast) {
        LivingEntity target = Targets.aimed(cast.player(), 4);
        if (target == null) {
            return;
        }
        for (int i = 0; i < 2; i++) {
            double tilt = i == 0 ? 40 : -40;
            later(2 + i * 3, cast, () -> {
                hit(cast, target);
                Vector forward = Fx.forward(cast.player());
                strokes.slash(Fx.middle(target).subtract(forward.clone().multiply(1.4)), forward, tilt, 1.8, 150, 2, cast.color());
                strokes.line(hand(cast.player()), Fx.middle(target), cast.color(), 0.8);
                Fx.sound(target.getLocation(), Sound.ENTITY_PLAYER_ATTACK_STRONG, 0.8, 1.6);
                Fx.sound(target.getLocation(), Sound.ITEM_TRIDENT_HIT, 0.4, 1.8);
            });
        }
    }

    /** @return 쓰지 못했으면 그 이유, 썼으면 null */
    String shadowStep(Cast cast) {
        Player player = cast.player();
        LivingEntity target = Targets.aimed(player, 14);
        if (target == null) {
            return "바라보는 곳에 대상이 없습니다";
        }
        Location start = player.getLocation().add(0, 1, 0);
        if (!stepBehind(player, target, cast.color())) {
            return "대상 주변에 설 자리가 없습니다";
        }
        strokes.line(start, player.getLocation().add(0, 1, 0), cast.color(), 1.3);
        strokes.burst(start, Particle.LARGE_SMOKE, 16, 0.12);
        for (int tilt : new int[] {-45, 45}) {
            strokes.slash(Fx.middle(target).subtract(Fx.forward(player).multiply(1.6)), Fx.forward(player), tilt, 2.3, 160, 3, cast.color());
        }
        Fx.puff(Fx.middle(target), 0.8);
        hit(cast, target);
        return null;
    }

    private static boolean stepBehind(Player player, LivingEntity target, Palette color) {
        Location destination = behind(target, player);
        if (destination == null) {
            return false;
        }
        Location start = player.getLocation().add(0, 1, 0);
        player.teleport(destination);
        player.setFallDistance(0);
        // 도착한 곳의 연기는 시야를 덮으므로 떠난 자리에만 남긴다
        Fx.particle(start, Particle.LARGE_SMOKE, 6, 0.35, 0.02);
        Fx.glow(start, color.main(), color.deep(), 1.5, 10, 0.4);
        Fx.sound(destination, Sound.ENTITY_ENDERMAN_TELEPORT, 0.5, Fx.random(1.5, 1.9));
        Fx.particle(Fx.middle(target), Particle.CRIT, 20, 0.3, 0.3);
        Fx.sound(destination, Sound.ENTITY_PLAYER_ATTACK_CRIT, 1, 1.3);
        return true;
    }

    /** 대상의 등 뒤부터 빙 돌아가며 서 있을 수 있는 곳을 찾는다. 없으면 null */
    private static Location behind(LivingEntity target, Player player) {
        double distance = target.getWidth() / 2 + 1;
        for (int turn : new int[] {180, 135, 225, 90, 270, 45, 315, 0}) {
            Vector offset = new Vector(0, 0, distance)
                    .rotateAroundY(-Math.toRadians(target.getLocation().getYaw() + turn));
            for (int up : new int[] {0, 1, -1}) {
                Location place = target.getLocation().add(offset).add(0, up, 0);
                if (canStand(place)) {
                    place.setDirection(target.getLocation().subtract(place).toVector().setY(0));
                    // 가까이에서 몸 가운데를 보면 시점이 아래로 꺾이므로 위아래는 보던 대로 둔다
                    place.setPitch(Math.clamp(player.getPitch(), -MAX_TILT, MAX_TILT));
                    return place;
                }
            }
        }
        return null;
    }

    private static boolean canStand(Location place) {
        Block feet = place.getBlock();
        return feet.isPassable() && !feet.isLiquid() && feet.getRelative(0, 1, 0).isPassable()
                && !feet.getRelative(0, -1, 0).isPassable();
    }

    /** @return 쓰지 못했으면 그 이유, 썼으면 null */
    String shadowDance(Cast cast) {
        Player player = cast.player();
        Location start = player.getLocation();
        if (Targets.around(player, start, 9).isEmpty()) {
            return "주변에 대상이 없습니다";
        }
        strokes.circle(start::clone, 8, 34, cast.color());
        snare(cast, start::clone, 9, 31);
        Fx.particle(start.clone().add(0, 1, 0), Particle.SQUID_INK, 12, 3, 0.1);
        int[] count = {0};
        Set<LivingEntity> struck = new HashSet<>();
        Fx.repeat(plugin, 8 * 3 + 7, () -> {
            if (cast.isOver()) {
                return false;
            }
            int time = count[0]++;
            if (time == 8 * 3 + 6) { // 모두 벤 뒤 한 박자 늦게 터진다
                climax(cast, start, 8, 4);
                burstMarked(cast.times(2), struck);
                return false;
            }
            if (time % 3 != 0 || time >= 8 * 3) {
                return true;
            }
            List<LivingEntity> targets = danceTargets(player, start);
            if (targets.isEmpty()) {
                return true;
            }
            LivingEntity target = targets.get(time / 3 % targets.size());
            Location from = player.getLocation().add(0, 1, 0);
            if (stepBehind(player, target, cast.color())) {
                strokes.line(from, player.getLocation().add(0, 1, 0), cast.color(), 1.6);
            }
            Vector forward = Fx.forward(player);
            strokes.slash(Fx.middle(target).subtract(forward.clone().multiply(2)), forward, Fx.random(-80, 80), 3, 180, 2, cast.color());
            struck.add(target);
            hit(cast, target);
            return true;
        });
        return null;
    }

    /** 몬스터가 있으면 몬스터만 쫓아다니고, 없으면 가까운 모두를 노린다. */
    private static List<LivingEntity> danceTargets(Player player, Location center) {
        List<LivingEntity> all = Targets.around(player, center, 9);
        List<LivingEntity> hostile = all.stream().filter(target -> Targets.isHostile(player, target)).toList();
        return hostile.isEmpty() ? all : hostile;
    }

    void smokeVeil(Cast cast) {
        Player player = cast.player();
        passives.give(player, Passives.Buff.VEIL, VEIL_TICKS);
        player.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, VEIL_TICKS, 0, false, false));
        player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, VEIL_TICKS, 1, false, false));
        for (Entity entity : player.getNearbyEntities(24, 12, 24)) {
            if (entity instanceof Mob mob && player.equals(mob.getTarget())) {
                mob.setTarget(null);
            }
        }
        Location center = player.getLocation().add(0, 1, 0);
        Location ground = player.getLocation();
        strokes.circle(ground::clone, 4, 40, cast.color());
        strokes.wave(ground, 7, 8, cast.color());
        strokes.nova(center, 4, 6, cast.color());
        visuals.lightning(ground.clone().add(Fx.forward(player).multiply(3)), true);
        Fx.ring(center, 3, 8, point -> {
            Fx.particle(point, Particle.EXPLOSION, 1, 0.3, 0);
            Fx.particle(point, Particle.CAMPFIRE_COSY_SMOKE, 6, 0.6, 0.02);
            Fx.particle(point, Particle.SQUID_INK, 6, 0.5, 0.05);
        });
        strokes.burst(center, Particle.LARGE_SMOKE, 50, 0.3);
        int[] tick = {0};
        Fx.repeat(plugin, 24, () -> { // 연막이 걷히는 동안 도는 어둠의 소용돌이
            strokes.vortex(ground, 3.4, 1.2, 3.6, tick[0]++ * 0.45, 2, cast.color());
            return true;
        });
        Fx.sound(center, Sound.ENTITY_FIREWORK_ROCKET_LARGE_BLAST, 0.6, 0.6);
        Fx.sound(center, Sound.BLOCK_FIRE_EXTINGUISH, 0.6, 0.8);
    }

    void flurry(Cast cast) {
        for (int i = 0; i < 2; i++) {
            later(3 + i * 4, cast, () -> {
                hitLine(cast, 4.5, 0.5, point -> Fx.particle(point, Particle.CRIT, 1, 0.03, 0.02));
                Location eye = cast.player().getEyeLocation();
                for (double aside : new double[] {-0.5, 0, 0.5}) {
                    Location tip = Frame.of(eye.getDirection()).at(eye, aside * 0.5, -0.3 + Fx.random(-0.25, 0.25), 5);
                    strokes.line(hand(cast.player()), tip, cast.color(), 0.9);
                    strokes.burst(tip, Particle.CLOUD, 3, 0.1);
                }
                Fx.sound(cast.player().getLocation(), Sound.ENTITY_PLAYER_ATTACK_STRONG, 0.8, 1.3);
                Fx.sound(cast.player().getLocation(), Sound.ITEM_TRIDENT_THROW, 0.5, 1.7);
            });
        }
    }

    void pierce(Cast cast) {
        Player player = cast.player();
        Fx.sound(player.getLocation(), Sound.ITEM_TRIDENT_THROW, 1, 0.9);
        Fx.sound(player.getLocation(), Sound.ENTITY_BREEZE_SHOOT, 0.8, 1.5);
        Location eye = player.getEyeLocation();
        Vector direction = eye.getDirection();
        Location from = eye.clone().subtract(0, 0.45, 0).add(direction.clone().multiply(0.8));
        strokes.drill(from, direction, 7.5, 1, 2, 3, cast.color());
        for (int ring = 0; ring < 3; ring++) { // 창이 지나가며 공기를 꿰뚫는 고리
            double away = 1.6 + ring * 2.2;
            double size = 1.5 - ring * 0.35;
            later(1 + ring, cast, () ->
                    strokes.hoop(from.clone().add(direction.clone().multiply(away)), direction, size, cast.color()));
        }
        hitLine(cast, 7, 0.7, point -> Fx.particle(point, Particle.CRIT, 2, 0.04, 0.02));
    }

    void dragonCharge(Cast cast) {
        Player player = cast.player();
        Location start = player.getLocation();
        Vector forward = Fx.forward(player);
        Fx.sound(start, Sound.ENTITY_ENDER_DRAGON_GROWL, 1, 1.3);
        Fx.sound(start, Sound.ITEM_TRIDENT_RIPTIDE_3, 0.8, 0.8);
        snareLine(cast, start, forward, 20, 2.6, 16);
        strokes.burst(start.clone().add(0, 1, 0), Particle.CLOUD, 30, 0.45);
        BeastHead dragon = new BeastHead(BeastHead.DRAGON, cast.color());
        int[] tick = {0};
        Location[] last = {start.clone().add(0, 3.9, 0)};
        Set<LivingEntity> struck = charge(cast, 2.5, 0.3, 14, 2.6, point -> {
            Location head = point.clone().add(forward.clone().multiply(2.5)).add(0, 2.9, 0); // 시야를 가리지 않게 머리 위로 난다
            Vector speed = head.toVector().subtract(last[0].toVector());
            dragon.draw(head, Frame.of(forward), speed, 1.3, 0.5 + Math.sin(tick[0] * 0.8) * 0.25);
            // 용의 몸이 물결치며 머리를 따라온다
            Location from = last[0];
            Vector moved = head.toVector().subtract(from.toVector());
            int time = tick[0]++;
            strokes.dragon(part -> {
                double turn = (time + part) * 0.9;
                return Frame.of(forward).at(from.clone().add(moved.clone().multiply(part)), Math.cos(turn) * 0.8, Math.sin(turn) * 0.5, -1.2);
            }, 1, 1, cast.color(), (at, direction) -> { });
            last[0] = head;
            if (time % 2 == 0) {
                strokes.hoop(point, forward, 2.4, cast.color());
            }
            Fx.particle(point, Particle.SOUL_FIRE_FLAME, 6, 0.6, 0.04);
            Fx.particle(point, Particle.CLOUD, 4, 0.6, 0.05);
        });
        later(15, cast, () -> {
            climax(cast, player.getLocation().add(forward.clone().multiply(2)), 5, 3);
            burstMarked(cast.times(0.4), struck);
        });
    }

    void spearRain(Cast cast) {
        Location center = aimedGround(cast.player(), 24);
        Location sky = center.clone().add(0, 9, 0);
        strokes.circle(center::clone, 4.8, 48, cast.color());
        strokes.circle(sky::clone, 4, 44, cast.color());
        snare(cast, center::clone, 6, 44);
        Fx.sound(center, Sound.ITEM_TRIDENT_THUNDER, 0.7, 1.5);
        int[] count = {0};
        rain(cast, center, 4.5, 6, 6, point -> {
            if (count[0]++ % 3 == 0) {
                visuals.plunge(cast.weapon(), point, 2.6, 9, 4, 14);
            }
            later(3, cast, () -> {
                for (double up = 0; up < 5; up += 0.35) { // 창이 떨어진 자취
                    Fx.glow(point.clone().add(0, up, 0), cast.color().core(), cast.color().main(), 1.2 - up * 0.12, 1, 0.02);
                }
            });
            later(6, cast, () -> {
                strokes.burst(point.clone().add(0, 0.2, 0), Particle.CLOUD, 4, 0.2);
                Fx.glow(point.clone().add(0, 0.2, 0), cast.color().main(), cast.color().deep(), 1.3, 5, 0.3);
                if (Math.random() < 0.4) {
                    Fx.particle(point.clone().add(0, 0.4, 0), Particle.EXPLOSION, 1, 0.1, 0);
                }
                if (Math.random() < 0.2) { // 모두 울리면 한 덩어리로 뭉개진다
                    Fx.sound(point, Sound.ITEM_TRIDENT_HIT_GROUND, 0.8, Fx.random(0.9, 1.3));
                }
            });
        });
        later(37, cast, () -> { // 마지막에 거대한 창 하나가 한가운데에 내리꽂힌다
            visuals.plunge(cast.weapon(), center, 8, 20, 5, 22);
            Fx.sound(center, Sound.ITEM_TRIDENT_RIPTIDE_3, 1.2, 0.6);
        });
        later(43, cast, () -> {
            climax(cast, center, 6, 6);
            for (LivingEntity target : hitAround(cast.times(3), center.clone().add(0, 0.5, 0), 5.5)) {
                Fx.push(target, center, 0.5, 0.8);
            }
        });
    }
}

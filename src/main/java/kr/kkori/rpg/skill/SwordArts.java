package kr.kkori.rpg.skill;

import kr.kkori.rpg.combat.CombatListener;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.HashSet;
import java.util.Set;

/** 검과 대검의 스킬 */
final class SwordArts extends Arts {

    SwordArts(Plugin plugin, CombatListener combat, Visuals visuals) {
        super(plugin, combat, visuals);
    }

    void bladeWave(Cast cast) {
        Player player = cast.player();
        Vector direction = player.getEyeLocation().getDirection();
        Location at = player.getEyeLocation().subtract(0, 0.6, 0).add(direction);
        double tilt = Math.random() < 0.5 ? 25 : -25;
        strokes.slash(at.clone().subtract(direction), direction, tilt, 2.6, 150, 3, cast.color());
        Fx.sound(at, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 0.8, 1.4);
        Fx.sound(at, Sound.ENTITY_BREEZE_SHOOT, 0.4, 1.8);
        Set<LivingEntity> done = new HashSet<>();
        Fx.repeat(plugin, 8, () -> {
            if (cast.isOver() || !at.getBlock().isPassable()) {
                return false;
            }
            strokes.blade(at, direction, tilt, 1.7, cast.color());
            Fx.particle(at, Particle.CLOUD, 2, 0.5, 0.03);
            for (LivingEntity target : Targets.around(player, at, 1.3)) {
                if (done.add(target)) {
                    hit(cast, target);
                }
            }
            at.add(direction);
            return true;
        });
    }

    void whirlwind(Cast cast) {
        Player player = cast.player();
        Location center = player.getLocation().add(0, 0.9, 0);
        Vector forward = Fx.forward(player);
        strokes.slash(center, forward, 10, 3.4, 200, 4, cast.color());
        strokes.slash(center, forward.clone().multiply(-1), 10, 3.4, 200, 4, cast.color());
        strokes.slash(center.clone().add(0, 0.5, 0), forward, -14, 2.3, 350, 5, cast.color());
        strokes.wave(player.getLocation(), 4, 5, cast.color());
        Fx.sound(center, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1, 0.8);
        Fx.sound(center, Sound.ENTITY_BREEZE_SHOOT, 0.7, 1.3);
        for (LivingEntity target : hitAround(cast, center, 3.5)) {
            Fx.push(target, center, 0.5, 0.25);
        }
    }

    void dashSlash(Cast cast) {
        Player player = cast.player();
        Vector forward = Fx.forward(player);
        Location start = player.getLocation().add(0, 1, 0);
        Fx.sound(start, Sound.ITEM_TRIDENT_RIPTIDE_3, 0.8, 1.3);
        snareLine(cast, player.getLocation(), forward, 18, 2.4, 14);
        Fx.sound(start, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1, 0.6);
        strokes.hoop(start, forward, 2, cast.color());
        strokes.burst(start, Particle.CLOUD, 24, 0.4);
        int[] tick = {0};
        Set<LivingEntity> struck = charge(cast, 2.3, 0.25, 12, 2.4, point -> {
            if (tick[0] % 2 == 0) {
                strokes.slash(point, forward, tick[0] % 4 == 0 ? 35 : -35, 3, 170, 3, cast.color());
            }
            Frame frame = Frame.of(forward, tick[0]++ * 40);
            for (int way : new int[] {-1, 1}) { // 몸을 감는 두 줄기
                for (double back = 0; back < 2; back += 0.25) {
                    Fx.glow(frame.at(point, way * 1.1, 0, -back), cast.color().core(), cast.color().main(), 1.3, 1, 0.04);
                }
            }
            Fx.particle(point, Particle.CLOUD, 5, 0.5, 0.05);
        });
        // 칼을 거둔 뒤에야 베인 자리가 한꺼번에 터진다
        later(13, cast, () -> {
            Location end = player.getLocation().add(0, 1, 0);
            for (int tilt : new int[] {-50, 50}) {
                strokes.slash(end.clone().subtract(forward.clone().multiply(2)), forward, tilt, 5.5, 180, 4, cast.color());
            }
            strokes.line(start, end, cast.color(), 1.6);
            Fx.flash(end.clone().subtract(forward.clone().multiply(3)), cast.color().main());
            Fx.sound(end, Sound.ENTITY_PLAYER_ATTACK_CRIT, 1.2, 0.6);
            Fx.sound(end, Sound.ITEM_ARMOR_EQUIP_NETHERITE, 1.4, 0.7); // 칼을 거두는 소리
        });
        later(19, cast, () -> burstMarked(cast.times(0.4), struck));
    }

    void bladeStorm(Cast cast) {
        Player player = cast.player();
        Visuals.Halo halo = visuals.new Halo(cast.weapon(), player.getLocation().add(0, 1, 0), 6, 2.2);
        strokes.circle(player::getLocation, 5, 60, cast.color());
        snare(cast, player::getLocation, 6, 66);
        int[] tick = {0};
        Fx.repeat(plugin, 66, () -> {
            if (cast.isOver()) {
                halo.end();
                return false;
            }
            int time = tick[0]++;
            Location center = player.getLocation().add(0, 1, 0);
            double angle = time * 0.42;
            if (time == 65) {
                halo.end();
                climax(cast, player.getLocation(), 6, 5);
                for (LivingEntity target : hitAround(cast.times(3), center, 6)) {
                    Fx.push(target, center, 0.9, 0.6);
                }
                return false;
            }
            if (time % 2 == 0) { // 마지막에는 검이 안으로 모였다가 터진다
                halo.turn(center, -angle, time < 56 ? 3 : Math.max(0.4, 3 - (time - 56) * 0.35));
            }
            strokes.vortex(player.getLocation(), 1.6, 4.6, 3.6, -angle * 1.4, 2, cast.color());
            if (time % 3 == 0 && time < 60) {
                Vector forward = new Vector(Math.cos(angle * 1.7), 0, Math.sin(angle * 1.7));
                strokes.slash(center.clone().add(0, Fx.random(-0.5, 0.8), 0), forward, Fx.random(-22, 22), 4.4, 150, 3, cast.color());
            }
            if (time % 6 == 0 && time < 60) {
                Fx.ring(player.getLocation().add(0, 0.2, 0), 2.2, 10, point ->
                        Fx.drift(point, Particle.CLOUD, point.toVector().subtract(player.getLocation().toVector()).setY(0.15).multiply(0.14)));
                Fx.sound(center, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1, 0.8 + time * 0.008); // 점점 빨라지듯 높아진다
                Fx.sound(center, Sound.ENTITY_BREEZE_SHOOT, 0.5, 0.9 + time * 0.01);
                hitAround(cast, center, 4.5);
            }
            return true;
        });
    }

    void heavyBlow(Cast cast) {
        Player player = cast.player();
        LivingEntity target = Targets.aimed(player, 4.5);
        if (target != null) {
            hit(cast, target);
            target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 30, 4));
            Location middle = Fx.middle(target);
            Vector forward = Fx.forward(player);
            strokes.slash(middle.clone().subtract(forward.clone().multiply(2)), forward, 70, 2.8, 150, 3, cast.color());
            Fx.puff(middle, 1.1);
            strokes.wave(target.getLocation(), 2, 4, cast.color());
            visuals.debris(target.getLocation(), 4, 0.6, 0.8);
            Fx.sound(target.getLocation(), Sound.ITEM_MACE_SMASH_AIR, 0.9, 0.8);
            Fx.sound(target.getLocation(), Sound.BLOCK_HEAVY_CORE_BREAK, 1, 0.7);
        }
    }

    void smash(Cast cast) {
        Player player = cast.player();
        Vector forward = Fx.forward(player);
        Location center = player.getLocation().add(forward.clone().multiply(2.5));
        strokes.slash(player.getLocation().add(0, 1.4, 0), forward, 80, 3.2, 190, 3, cast.color());
        visuals.later(2, () -> {
            fissures(center, 6, 3.4, cast.color());
            strokes.wave(center, 4.2, 5, cast.color());
            Fx.ring(center.clone().add(0, 0.5, 0), 1.8, 6, point -> Fx.puff(point, 0.9));
            strokes.burst(center.clone().add(0, 0.3, 0), Particle.CLOUD, 20, 0.35);
        });
        visuals.debris(center, 14, 2, 1);
        Fx.ring(center.clone().add(0, 0.2, 0), 2.4, 24, dust(center));
        Fx.sound(center, Sound.ITEM_MACE_SMASH_GROUND, 1.2, 0.8);
        Fx.sound(center, Sound.BLOCK_DEEPSLATE_BREAK, 1.2, 0.5);
        for (LivingEntity target : hitAround(cast, center, 3.2)) {
            Fx.push(target, player.getLocation(), 0.3, 0.65);
        }
    }

    /** 한가운데에서 사방으로 갈라지는 빛 금 */
    private void fissures(Location center, int count, double length, Palette color) {
        double turn = Math.random() * Math.TAU;
        for (int i = 0; i < count; i++) {
            double angle = turn + Math.TAU * i / count;
            Location last = center.clone().add(0, 0.12, 0);
            for (double away = length / 4; away <= length; away += length / 4) {
                angle += Fx.random(-0.35, 0.35);
                Location next = center.clone().add(Math.cos(angle) * away, 0.12, Math.sin(angle) * away);
                strokes.line(next, last, color, 1.1);
                last = next;
            }
        }
    }

    /** 발밑 블록의 조각이 튀는 효과 */
    private static Fx.PointAction dust(Location ground) {
        BlockData block = Visuals.ground(ground);
        return point -> {
            point.getWorld().spawnParticle(Particle.BLOCK, point, 8, 0.3, 0.3, 0.3, 0, block);
            point.getWorld().spawnParticle(Particle.DUST_PILLAR, point, 3, 0.2, 0, 0.2, 0.3, block);
        };
    }

    void earthSplitter(Cast cast) {
        Player player = cast.player();
        Vector direction = Fx.forward(player);
        Vector side = Fx.side(direction);
        Location at = player.getLocation().add(direction);
        Set<LivingEntity> done = new HashSet<>();
        strokes.slash(player.getLocation().add(0, 1.6, 0), direction, 82, 4.4, 200, 3, cast.color());
        visuals.plunge(cast.weapon(), at.clone().add(direction.clone().multiply(2)), 5, 7, 4, 26);
        Fx.sound(at, Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 1.2, 0.6);
        snareLine(cast, player.getLocation(), direction, 15, 2.5, 15);
        int[] step = {0};
        Fx.repeat(plugin, 15, () -> {
            if (!player.isOnline()) {
                return false;
            }
            if (step[0] == 14) { // 금이 닿은 끝에서 땅이 폭발한다
                climax(cast, at, 5.5, 4);
                for (LivingEntity target : hitAround(cast.times(0.5), at.clone().add(0, 0.8, 0), 5)) {
                    Fx.push(target, at, 0.5, 0.9);
                }
                return false;
            }
            BlockData ground = Visuals.ground(at);
            double sway = Math.sin(step[0] * 1.9) * 0.45;
            double next = Math.sin((step[0] + 1) * 1.9) * 0.45;
            strokes.line(at.clone().add(side.clone().multiply(sway)).add(0, 0.15, 0),
                    at.clone().add(direction).add(side.clone().multiply(next)).add(0, 0.15, 0), cast.color(), 1.9);
            for (double up = 0; up < 2.6; up += 0.3) { // 금에서 치솟는 빛
                Fx.glow(at.clone().add(side.clone().multiply(sway)).add(0, up, 0), cast.color().core(), cast.color().main(),
                        1.7 - up * 0.4, 1, 0.12);
            }
            if (step[0] % 3 == 1) {
                visuals.light(at, 20, 1.5, 4, cast.color());
                visuals.lightning(at, false);
            }
            if (step[0] % 2 == 0) {
                visuals.debris(at, 4, 1, 1.1);
            }
            for (int way : new int[] {-1, 1}) { // 양옆으로 벌어지며 솟는 바위
                Location edge = at.clone().add(side.clone().multiply(way * Fx.random(0.6, 1.4)));
                visuals.spike(edge, ground, Fx.random(0.45, 0.8), Fx.random(1.2, 2.6),
                        side.clone().multiply(way * 0.45).add(direction.clone().multiply(0.25)), 0, 16);
                Fx.drift(edge.add(0, 0.4, 0), Particle.CLOUD, side.clone().multiply(way * 0.3).setY(0.15));
            }
            dust(at).at(at.clone().add(0, 0.5, 0));
            Fx.particle(at.clone().add(0, 0.4, 0), Particle.LAVA, 4, 0.4, 0);
            Fx.particle(at.clone().add(0, 0.8, 0), Particle.EXPLOSION, 1, 0.5, 0);
            if (step[0] % 2 == 0) {
                Fx.sound(at, Sound.BLOCK_DEEPSLATE_BREAK, 1.2, 0.5 + step[0] * 0.02);
            }
            if (step[0] % 4 == 1) {
                Fx.sound(at, Sound.ENTITY_GENERIC_EXPLODE, 0.5, 0.8 + step[0] * 0.03);
            }
            for (LivingEntity target : Targets.around(player, at.clone().add(0, 0.8, 0), 2.2)) {
                if (done.add(target)) {
                    hit(cast, target);
                    Fx.push(target, at, 0.1, 0.9);
                }
            }
            at.add(direction);
            step[0]++;
            return true;
        });
    }

    void endure(Cast cast) {
        Player player = cast.player();
        player.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 160, 2, false, true));
        Location ground = player.getLocation();
        Location center = ground.clone().add(0, 1, 0);
        for (LivingEntity target : Targets.around(player, center, 10)) {
            if (target instanceof Mob mob && Targets.isHostile(player, mob)) {
                mob.setTarget(player);
                strokes.line(Fx.middle(mob), center, cast.color(), 0.9);
                Fx.particle(Fx.middle(mob).add(0, mob.getHeight() / 2 + 0.3, 0), Particle.ANGRY_VILLAGER, 1, 0, 0);
            }
        }
        Fx.ring(ground, 3, 6, point -> { // 둘레에 꽂혀 벽이 되는 대검
            visuals.plunge(cast.weapon(), point, 2.8, 8, 5, 34);
            visuals.later(7, () -> {
                Fx.particle(point.clone().add(0, 0.4, 0), Particle.EXPLOSION, 1, 0.1, 0);
                strokes.burst(point.clone().add(0, 0.2, 0), Particle.CLOUD, 5, 0.2);
            });
        });
        visuals.later(7, () -> {
            strokes.wave(ground, 10, 10, cast.color());
            visuals.light(ground, 24, 3, 6, cast.color());
            visuals.lightning(ground.clone().add(Fx.forward(player).multiply(4)), true);
            visuals.debris(ground, 12, 3, 1);
            Fx.sound(ground, Sound.BLOCK_ANVIL_LAND, 0.8, 0.5);
            Fx.sound(ground, Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 1, 0.7);
        });
        strokes.circle(player::getLocation, 3.4, 150, cast.color());
        int[] tick = {0};
        Fx.repeat(plugin, 160, () -> { // 버티는 동안 몸 둘레를 도는 금빛 고리
            if (cast.isOver()) {
                return false;
            }
            double angle = tick[0]++ * 0.3;
            for (int i = 0; i < 3; i++) {
                double turn = angle + Math.TAU * i / 3;
                Fx.glow(player.getLocation().add(Math.cos(turn) * 1.2, 0.5 + 0.45 * i, Math.sin(turn) * 1.2), cast.color().core(),
                        cast.color().main(), 1.2, 1, 0.02);
            }
            return true;
        });
        Fx.particle(center, Particle.WAX_ON, 50, 0.8, 3);
        Fx.sound(center, Sound.ITEM_SHIELD_BLOCK, 1, 0.6);
        Fx.sound(center, Sound.BLOCK_BEACON_POWER_SELECT, 0.7, 1.2);
    }
}

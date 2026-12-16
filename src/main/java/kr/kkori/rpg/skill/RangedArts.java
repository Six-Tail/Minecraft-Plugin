package kr.kkori.rpg.skill;

import kr.kkori.rpg.combat.CombatListener;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.HashSet;
import java.util.Set;

/** 활과 지팡이의 스킬 */
final class RangedArts extends Arts {

    private static final double ARROW_SPEED = 3;

    private final NamespacedKey arrowKey;

    RangedArts(Plugin plugin, CombatListener combat, Visuals visuals) {
        super(plugin, combat, visuals);
        this.arrowKey = new NamespacedKey(plugin, "skill_arrow");
    }

    void leapBack(Cast cast) {
        Player player = cast.player();
        shoot(cast, 0, Skill.LEAP_BACK);
        player.setVelocity(Fx.forward(player).multiply(-1.2).setY(0.45));
        strokes.wave(player.getLocation(), 2.6, 4, cast.color());
        strokes.helix(player::getLocation, 1, 1.6, 2, 6, cast.color());
        Fx.particle(player.getLocation(), Particle.GUST, 1, 0, 0);
        Fx.particle(player.getLocation(), Particle.CLOUD, 20, 0.4, 0.1);
        Fx.sound(player.getLocation(), Sound.ENTITY_BREEZE_JUMP, 0.7, 1.2);
        Fx.sound(player.getLocation(), Sound.ENTITY_ARROW_SHOOT, 0.8, 1.3);
    }

    /** 플레이어가 쏜 화살 양옆으로 네 발을 더 쏜다. */
    void volley(Cast cast) {
        for (int degrees : new int[] {-14, -7, 7, 14}) {
            shoot(cast, degrees, Skill.VOLLEY);
        }
        Location eye = cast.player().getEyeLocation();
        strokes.hoop(eye.clone().add(eye.getDirection().multiply(1.8)), eye.getDirection(), 1.1, cast.color());
        Fx.sound(eye, Sound.ENTITY_ARROW_SHOOT, 1, 1.3);
    }

    void blastArrow(Cast cast) {
        Location eye = cast.player().getEyeLocation();
        shoot(cast, 0, Skill.BLAST_ARROW).setGlowing(true);
        for (int ring = 0; ring < 3; ring++) { // 화살이 꿰뚫고 나가는 불의 고리
            double away = 2 + ring * 1.6;
            double size = 1 + ring * 0.5;
            visuals.later(ring * 2, () ->
                    strokes.hoop(eye.clone().add(eye.getDirection().multiply(away)), eye.getDirection(), size, Palette.FLAME));
        }
        Fx.sound(eye, Sound.ENTITY_ARROW_SHOOT, 1, 0.6);
        Fx.sound(eye, Sound.ITEM_FIRECHARGE_USE, 0.7, 1.1);
    }

    private Arrow shoot(Cast cast, double degrees, Skill skill) {
        Vector velocity = cast.player().getEyeLocation().getDirection()
                .rotateAroundY(Math.toRadians(degrees)).multiply(ARROW_SPEED);
        Arrow shot = cast.player().launchProjectile(Arrow.class, velocity, arrow -> {
            arrow.setWeapon(cast.weapon());
            arrow.setDamage(cast.damage() / ARROW_SPEED); // 화살의 피해는 속도 × 이 값
            arrow.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
            arrow.getPersistentDataContainer().set(arrowKey, PersistentDataType.STRING, skill.name());
        });
        leaveTrail(shot, skill == Skill.BLAST_ARROW ? Palette.FLAME : cast.color(), skill == Skill.BLAST_ARROW);
        return shot;
    }

    /** 화살이 지나온 자리에 빛이 남는다. */
    private void leaveTrail(Arrow arrow, Palette color, boolean burning) {
        int[] tick = {0};
        Fx.repeat(plugin, 40, () -> {
            if (!arrow.isValid() || arrow.isOnGround()) {
                return false;
            }
            Vector velocity = arrow.getVelocity();
            for (double back = 0; back < 1; back += burning ? 0.1 : 0.14) {
                Location point = arrow.getLocation().subtract(velocity.clone().multiply(back));
                Fx.glow(point, color.core(), color.main(), burning ? 1.6 : 0.9, 1, 0.02);
                if (burning && velocity.lengthSquared() > 1e-4) {
                    Frame frame = Frame.of(velocity);
                    double angle = (tick[0] - back) * 1.5;
                    for (int way : new int[] {-1, 1}) { // 화살을 감고 도는 두 줄기 불
                        Fx.glow(frame.at(point, way * Math.cos(angle) * 0.6, way * Math.sin(angle) * 0.6, 0), color.main(), color.deep(), 1.3, 1, 0);
                    }
                    Fx.particle(point, Particle.FLAME, 1, 0.1, 0.02);
                }
            }
            tick[0]++;
            return true;
        });
    }

    /** @return 스킬로 쏜 화살이 아니면 null */
    Skill skillOf(AbstractArrow arrow) {
        String name = arrow.getPersistentDataContainer().get(arrowKey, PersistentDataType.STRING);
        return name == null ? null : Skill.valueOf(name);
    }

    void explode(AbstractArrow arrow, Player player) {
        ItemStack weapon = arrow.getWeapon();
        int power = weapon == null ? 0 : weapon.getEnchantmentLevel(Enchantment.POWER);
        Cast cast = new Cast(player, weapon, arrow.getDamage() * ARROW_SPEED * (1 + power * 0.1), true, Palette.FLAME, true);
        Location center = arrow.getLocation();
        arrow.remove();
        Location ground = Visuals.floor(center, 3);
        climax(cast, ground == null ? center : ground, 6, 4);
        blast(center, 5);
        for (LivingEntity target : hitAround(cast, center, 5)) {
            Fx.push(target, center, 0.6, 0.45);
        }
    }

    /** 불길이 공처럼 부풀며 터지고 땅의 조각이 튄다. */
    private void blast(Location center, double radius) {
        strokes.nova(center, radius * 0.8, 4, Palette.FLAME);
        strokes.burst(center, Particle.FLAME, (int) (radius * 14), radius * 0.07);
        strokes.burst(center, Particle.CLOUD, (int) (radius * 5), radius * 0.08);
        Fx.ring(center, radius * 0.35, 6, point -> Fx.particle(point, Particle.EXPLOSION, 1, radius * 0.12, 0));
        Fx.flash(center, Palette.FLAME.main());
        Fx.particle(center, Particle.LARGE_SMOKE, (int) (radius * 5), radius / 4, 0.05);
        Fx.particle(center, Particle.LAVA, (int) (radius * 5), radius / 4, 0);
        Location ground = Visuals.floor(center, 3);
        if (ground != null) {
            strokes.wave(ground, radius * 1.2, 5, Palette.FLAME);
            visuals.debris(ground, (int) (radius * 2.5), radius / 2.5, 0.8);
        }
        Fx.sound(center, Sound.ENTITY_GENERIC_EXPLODE, 0.9, 1.1);
        Fx.sound(center, Sound.ITEM_FIRECHARGE_USE, 0.8, 0.6);
    }

    void arrowRain(Cast cast) {
        Location center = aimedGround(cast.player(), 30);
        Location sky = center.clone().add(0, 10, 0);
        strokes.circle(center::clone, 5.3, 60, cast.color());
        strokes.circle(sky::clone, 4.6, 54, cast.color());
        snare(cast, center::clone, 6.5, 57);
        Fx.sound(cast.player().getLocation(), Sound.ENTITY_ARROW_SHOOT, 1, 0.6);
        ItemStack arrow = new ItemStack(Material.ARROW);
        rain(cast, center, 5, 8, 6, point -> {
            if (Math.random() < 0.5) {
                visuals.plunge(arrow, point, 1.3, 10, 4, 12);
            }
            visuals.later(3, () -> {
                for (double up = 0; up < 6; up += 0.35) { // 화살이 떨어진 자취
                    Fx.glow(point.clone().add(0, up, 0), cast.color().core(), cast.color().main(), 1.1 - up * 0.1, 1, 0.02);
                }
            });
            visuals.later(6, () -> {
                Fx.glow(point.clone().add(0, 0.2, 0), cast.color().main(), cast.color().deep(), 1.2, 4, 0.25);
                strokes.burst(point.clone().add(0, 0.2, 0), Particle.CLOUD, 3, 0.15);
                if (Math.random() < 0.2) { // 모두 울리면 한 덩어리로 뭉개진다
                    Fx.sound(point, Sound.ENTITY_ARROW_HIT, 0.7, Fx.random(1, 1.4));
                }
            });
        });
        later(50, cast, () -> { // 하늘의 진이 거대한 화살이 되어 떨어진다
            visuals.plunge(arrow, center, 9, 18, 5, 18);
            Fx.sound(center, Sound.ITEM_TRIDENT_RIPTIDE_2, 1.2, 0.8);
        });
        later(56, cast, () -> {
            climax(cast, center, 6.5, 5);
            for (LivingEntity target : hitAround(cast.times(3), center.clone().add(0, 0.5, 0), 6)) {
                Fx.push(target, center, 0.7, 0.6);
            }
        });
    }

    void magicBolt(Cast cast) {
        // 평타처럼 자주 쓰므로 여운이 짧은 소리만 쓴다
        Fx.sound(cast.player().getLocation(), Sound.ENTITY_BREEZE_SHOOT, 0.45, 1.9);
        Fx.sound(cast.player().getLocation(), Sound.BLOCK_AMETHYST_BLOCK_PLACE, 0.8, 1.3);
        Location eye = cast.player().getEyeLocation();
        Frame frame = Frame.of(eye.getDirection());
        strokes.hoop(eye.clone().add(eye.getDirection().multiply(1.6)), eye.getDirection(), 0.7, cast.color());
        double[] turn = {0};
        fly(cast, 1.6, 20, 0.35, point -> {
            turn[0] += 0.55;
            for (int way : new int[] {-1, 1}) { // 빛 덩어리를 감고 도는 두 줄기
                Fx.glow(frame.at(point, way * Math.cos(turn[0]) * 0.35, way * Math.sin(turn[0]) * 0.35, 0), cast.color().main(),
                        cast.color().deep(), 0.9, 1, 0);
            }
            Fx.glow(point, cast.color().core(), cast.color().main(), 1.4, 1, 0.04);
        }, (end, target) -> {
            strokes.hoop(end, frame.front(), 0.9, cast.color());
            strokes.burst(end, Particle.END_ROD, 8, 0.18);
            Fx.sound(end, Sound.BLOCK_AMETHYST_BLOCK_BREAK, 0.6, 1.5);
            Fx.particle(end, Particle.ENCHANTED_HIT, 14, 0.15, 0.4);
            if (target != null) {
                hit(cast, target);
            }
        });
    }

    void fireball(Cast cast) {
        Fx.sound(cast.player().getLocation(), Sound.ENTITY_BLAZE_SHOOT, 0.8, 0.9);
        Cast fire = cast.with(Palette.FLAME);
        Location eye = cast.player().getEyeLocation();
        strokes.hoop(eye.clone().add(eye.getDirection().multiply(1.8)), eye.getDirection(), 1, fire.color());
        fly(fire, 1.1, 28, 0.5, point -> {
            Fx.glow(point, fire.color().core(), fire.color().main(), 1.9, 4, 0.22);
            Fx.glow(point, fire.color().main(), fire.color().deep(), 1.8, 4, 0.36);
            Fx.particle(point, Particle.FLAME, 5, 0.22, 0.03);
            Fx.particle(point, Particle.LARGE_SMOKE, 1, 0.2, 0.01);
        }, (end, target) -> burst(fire, end, target, 3));
    }

    /** 터지면서 범위 안의 적과 직접 맞은 대상을 불태운다. */
    private void burst(Cast cast, Location center, LivingEntity direct, double radius) {
        blast(center, radius);
        Set<LivingEntity> targets = new HashSet<>(Targets.around(cast.player(), center, radius));
        if (direct != null) {
            targets.add(direct);
        }
        for (LivingEntity target : targets) {
            hit(cast, target);
            target.setFireTicks(Math.max(target.getFireTicks(), 80));
        }
    }

    void meteor(Cast magic) {
        Cast cast = magic.with(Palette.FLAME);
        Location ground = aimedGround(cast.player(), 28);
        Location at = ground.clone().add(7, 22, 0);
        int fall = 24;
        Vector step = ground.toVector().subtract(at.toVector()).multiply(1.0 / fall);
        Vector back = step.clone().normalize().multiply(-1);
        Fx.sound(ground, Sound.ENTITY_WITHER_SHOOT, 1, 0.5);
        Fx.sound(ground, Sound.ENTITY_ENDER_DRAGON_GROWL, 0.6, 0.6);
        strokes.circle(ground::clone, 6, fall, cast.color());
        snare(cast, ground::clone, 6.5, fall + 1);
        strokes.circle(at.clone()::clone, 4, 10, cast.color());
        Visuals.Boulder rock = visuals.new Boulder(at, 4.2);
        int[] tick = {0};
        Fx.repeat(plugin, fall + 1, () -> {
            if (!cast.player().isOnline()) {
                rock.end();
                return false;
            }
            if (tick[0]++ == fall) {
                rock.end();
                land(cast, ground);
                return false;
            }
            for (int tail = 0; tail < 7; tail++) { // 바위를 뒤덮고 꼬리로 늘어지는 불길
                Location flame = at.clone().add(back.clone().multiply(tail * 0.9));
                double wide = 1.5 * (1 - tail * 0.11);
                Fx.glow(flame, tail < 2 ? cast.color().core() : cast.color().main(), tail < 4 ? cast.color().main() : cast.color().deep(),
                        3, 5, wide * 0.6);
                Fx.particle(flame, Particle.FLAME, 6, wide * 0.6, 0.04);
            }
            Fx.particle(at, Particle.LAVA, 5, 1, 0);
            Fx.particle(at.clone().add(back.clone().multiply(5)), Particle.CAMPFIRE_COSY_SMOKE, 4, 0.8, 0.01);
            if (tick[0] % 5 == 0) { // 내려올수록 좁혀 드는 과녁
                double near = 6.5 * (1 - (double) tick[0] / fall);
                Fx.ring(ground.clone().add(0, 0.2, 0), near + 0.5, 36, point ->
                        Fx.glow(point, cast.color().core(), cast.color().main(), 1.5, 1, 0));
                Score.pulse(ground, cast.color(), (double) tick[0] / fall);
            }
            at.add(step);
            rock.moveTo(at);
            return true;
        });
    }

    private void land(Cast cast, Location ground) {
        climax(cast, ground, 8, 5);
        Fx.ring(ground, 3.2, 12, point -> { // 튀어나온 바위가 구덩이의 테두리처럼 선다
            Vector lean = point.toVector().subtract(ground.toVector()).normalize().multiply(0.8);
            Material rock = Math.random() < 0.5 ? Material.MAGMA_BLOCK : Material.BLACKSTONE;
            visuals.spike(point, rock.createBlockData(), Fx.random(0.5, 1), Fx.random(1.2, 2.4), lean, 0, 26);
        });
        visuals.later(4, () -> strokes.nova(ground.clone().add(0, 1, 0), 9, 6, cast.color()));
        int[] tick = {0};
        Fx.repeat(plugin, 30, () -> { // 남아서 타오르는 불기둥
            strokes.vortex(ground, 2.6, 1, 6, tick[0] * 0.5, 2, cast.color());
            Fx.particle(ground.clone().add(0, 0.5, 0), Particle.FLAME, 10, 1.6, 0.06);
            return ++tick[0] < 30;
        });
        burst(cast, ground.clone().add(0, 0.5, 0), null, 5.5);
    }

    void frost(Cast magic) {
        Cast cast = magic.with(Palette.FROST);
        Location ground = cast.player().getLocation();
        Location center = ground.clone().add(0, 0.6, 0);
        strokes.circle(ground::clone, 7, 34, cast.color());
        snare(cast, ground::clone, 7.5, 26);
        strokes.wave(ground, 8, 7, cast.color());
        visuals.lightning(ground.clone().add(Fx.forward(cast.player()).multiply(5)), true);
        for (int arm = 0; arm < 6; arm++) { // 바닥에 피어나는 눈꽃
            double angle = Math.TAU * arm / 6;
            Location from = ground.clone().add(0, 0.15, 0);
            Vector out = new Vector(Math.cos(angle), 0, Math.sin(angle));
            strokes.line(from.clone().add(out.clone().multiply(7)), from, cast.color(), 1.4);
            for (double away : new double[] {2.5, 4.5, 6}) {
                for (int way : new int[] {-1, 1}) {
                    Location knot = from.clone().add(out.clone().multiply(away));
                    strokes.line(knot.clone().add(out.clone().rotateAroundY(way * Math.PI / 4).multiply(1.3)), knot, cast.color(), 1.1);
                }
            }
        }
        for (int ring = 1; ring <= 3; ring++) { // 안쪽부터 바깥으로 솟는 얼음 기둥
            int delay = ring * 2;
            double height = 0.9 + ring * 0.6;
            Fx.ring(ground, ring * 2, ring * 5, point -> {
                Vector lean = point.toVector().subtract(ground.toVector()).normalize().multiply(0.5);
                Material ice = Math.random() < 0.5 ? Material.BLUE_ICE : Material.PACKED_ICE;
                visuals.spike(point, ice.createBlockData(), Fx.random(0.3, 0.6), height * Fx.random(0.7, 1.3), lean, delay, 14);
                Fx.particle(point.clone().add(0, 0.5, 0), Particle.SNOWFLAKE, 6, 0.3, 0.06);
                Fx.particle(point.clone().add(0, 0.5, 0), Particle.CLOUD, 2, 0.3, 0.06);
            });
        }
        Fx.sound(center, Sound.BLOCK_GLASS_BREAK, 1, 0.6);
        Fx.sound(center, Sound.ENTITY_PLAYER_HURT_FREEZE, 1, 0.8);
        for (LivingEntity target : hitAround(cast, center, 7)) {
            freeze(target);
        }
        later(25, cast, () -> { // 얼음이 한꺼번에 깨지며 파편이 터진다
            climax(cast, ground, 7, 4);
            Fx.ring(center, 4, 12, point -> point.getWorld().spawnParticle(Particle.BLOCK, point, 14, 0.6, 0.6, 0.6, 0.2,
                    Material.BLUE_ICE.createBlockData()));
            strokes.burst(center, Particle.SNOWFLAKE, 60, 0.5);
            for (LivingEntity target : hitAround(cast.times(0.6), center, 7.5)) {
                freeze(target);
            }
        });
    }

    private static void freeze(LivingEntity target) {
        target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 80, 6));
        target.setFreezeTicks(Math.max(target.getFreezeTicks(), target.getMaxFreezeTicks() + 80));
    }
}

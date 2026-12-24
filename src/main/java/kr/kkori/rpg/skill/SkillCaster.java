package kr.kkori.rpg.skill;

import kr.kkori.rpg.Text;
import kr.kkori.rpg.combat.CombatListener;
import kr.kkori.rpg.combat.StatEffects;
import kr.kkori.rpg.gear.WeaponKind;
import kr.kkori.rpg.party.Parties;
import kr.kkori.rpg.profile.ProfileService;
import kr.kkori.rpg.skill.Arts.Cast;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import net.kyori.adventure.util.Ticks;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/** 스킬을 쓸 수 있는지 확인하고 쓴다. */
public final class SkillCaster {

    private static final int POISON_COLOR = 0x6FE04A;

    private final SkillBook book;
    private final Passives passives;
    private final ProfileService profiles;
    private final StatEffects effects;
    private final Strokes strokes;
    private final Cinema cinema;
    private final Stun stun;
    private final SwordArts swords;
    private final AgileArts agile;
    private final RangedArts ranged;
    private final TigerArts tiger;
    private final PhoenixArts phoenix;
    private final DragonArts dragon;
    private final TortoiseArts tortoise;

    public SkillCaster(Plugin plugin, SkillBook book, Passives passives, ProfileService profiles, StatEffects effects,
                       CombatListener combat, Visuals visuals, Parties parties) {
        Targets.setAllies(parties::areAllies);
        this.book = book;
        this.passives = passives;
        this.profiles = profiles;
        this.effects = effects;
        this.strokes = new Strokes(plugin);
        this.cinema = visuals.cinema();
        this.stun = visuals.stun();
        this.swords = new SwordArts(plugin, combat, visuals);
        this.agile = new AgileArts(plugin, combat, visuals, passives);
        this.ranged = new RangedArts(plugin, combat, visuals);
        this.tiger = new TigerArts(plugin, combat, visuals, passives);
        this.phoenix = new PhoenixArts(plugin, combat, visuals, passives);
        this.dragon = new DragonArts(plugin, combat, visuals);
        this.tortoise = new TortoiseArts(plugin, combat, visuals);
    }

    /**
     * @param quiet 쓸 수 없을 때 알리지 않을지. 일반 공격에 따라 나가는 스킬은 매번 알리면 방해가 된다.
     * @return 스킬을 썼으면 true
     */
    boolean cast(Player player, Skill skill, boolean quiet) {
        String problem = null;
        if (stun.isStunned(player)) {
            problem = "기절해 움직일 수 없습니다";
        } else if (!book.isUnlocked(player, skill)) {
            problem = "전투 " + book.settings().requiredLevel(skill) + "레벨에 열립니다";
        } else if (book.remaining(player, skill) > 0) {
            problem = book.remainingText(player, skill) + "초 남았습니다";
        } else {
            ItemStack weapon = player.getInventory().getItemInMainHand().clone();
            double base = book.settings().baseAttack(skill.weapon(), attack(player, weapon));
            problem = use(skill, new Cast(player, weapon, base * book.settings().of(skill).power() / 100,
                    skill.weapon().isRanged(), Palette.of(skill.weapon()), skill.input().isUltimate()));
        }
        if (problem != null) {
            if (!quiet) {
                player.sendActionBar(Text.of("<#FFC9C4>[%s] %s", skill.label(), problem));
            }
            return false;
        }
        book.startCooldown(player, skill);
        if (skill.input().isUltimate()) {
            announce(player, skill.weapon());
            player.sendActionBar(Text.of("<gradient:#FFD76A:#FF8A3D>★ %s ★", skill.label()));
            if (skill.weapon().isMythic()) {
                proclaim(player, skill);
            }
        }
        if (skill != Skill.MAGIC_BOLT) {
            player.damageItemStack(EquipmentSlot.HAND, 1);
        }
        return true;
    }

    /** 궁극기를 쓰면 발밑에 마법진이 그려지고 무기의 빛이 몸을 휘감아 오른다. */
    private void announce(Player player, WeaponKind weapon) {
        Palette color = Palette.of(weapon);
        strokes.circle(() -> cinema.feet(player), 2.6, 16, color);
        strokes.helix(() -> cinema.feet(player), 1.5, 3.2, 3, 8, color);
        strokes.wave(player.getLocation(), 3.6, 5, color);
        Fx.gather(player.getLocation().add(0, 1, 0), 3.5, color.core(), 24);
        if (weapon.isMythic()) {
            Score.herald(player.getLocation());
        } else {
            Fx.sound(player.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 0.8, 1.7);
            Fx.sound(player.getLocation(), Sound.ENTITY_ILLUSIONER_PREPARE_MIRROR, 0.7, 1.4);
        }
    }

    /** 사방신의 궁극기는 이름을 크게 띄운다. */
    private static void proclaim(Player player, Skill skill) {
        Palette color = Palette.of(skill.weapon());
        player.showTitle(Title.title(Component.empty(), Text.of("<gradient:#%06X:#%06X>━  %s  ━".formatted(color.core(), color.main(), skill.label())),
                Title.Times.times(Ticks.duration(6), Ticks.duration(34), Ticks.duration(16))));
    }

    /** 무기를 든 플레이어의 공격력. 힘 스탯과 날카로움이 들어 있다. */
    private static double attack(Player player, ItemStack weapon) {
        int sharpness = weapon.getEnchantmentLevel(Enchantment.SHARPNESS);
        return player.getAttribute(Attribute.ATTACK_DAMAGE).getValue() + (sharpness > 0 ? sharpness * 0.5 + 0.5 : 0);
    }

    /** @return 쓰지 못했으면 그 이유, 썼으면 null */
    private String use(Skill skill, Cast cast) {
        switch (skill) {
            case BLADE_WAVE -> swords.bladeWave(cast);
            case WHIRLWIND -> swords.whirlwind(cast);
            case DASH_SLASH -> swords.dashSlash(cast);
            case BLADE_STORM -> swords.bladeStorm(cast);
            case HEAVY_BLOW -> swords.heavyBlow(cast);
            case SMASH -> swords.smash(cast);
            case EARTH_SPLITTER -> swords.earthSplitter(cast);
            case ENDURE -> swords.endure(cast);
            case TWIN_STAB -> agile.twinStab(cast);
            case SHADOW_STEP -> {
                return agile.shadowStep(cast);
            }
            case SHADOW_DANCE -> {
                return agile.shadowDance(cast);
            }
            case SMOKE_VEIL -> agile.smokeVeil(cast);
            case FLURRY -> agile.flurry(cast);
            case PIERCE -> agile.pierce(cast);
            case DRAGON_CHARGE -> agile.dragonCharge(cast);
            case SPEAR_RAIN -> agile.spearRain(cast);
            case LEAP_BACK -> ranged.leapBack(cast);
            case VOLLEY -> ranged.volley(cast);
            case BLAST_ARROW -> ranged.blastArrow(cast);
            case ARROW_RAIN -> ranged.arrowRain(cast);
            case MAGIC_BOLT -> ranged.magicBolt(cast);
            case FIREBALL -> ranged.fireball(cast);
            case METEOR -> ranged.meteor(cast);
            case FROST -> ranged.frost(cast);
            case TIGER_CLAW -> tiger.claw(cast);
            case TIGER_ROAR -> tiger.roar(cast);
            case TIGER_DESCENT -> tiger.descent(cast);
            case HUNTING_HOUR -> tiger.hunt(cast);
            case CHAIN_LIGHTNING -> dragon.chainLightning(cast);
            case WATERSPOUT -> dragon.waterspout(cast);
            case ASCENSION -> dragon.ascension(cast);
            case JUDGMENT -> dragon.judgment(cast);
            case FLAME_FEATHER -> phoenix.feathers(cast);
            case FIRE_GLIDE -> phoenix.glide(cast);
            case PHOENIX -> phoenix.phoenix(cast);
            case REBIRTH -> phoenix.prepareRebirth(cast);
            case FROST_THRUST -> tortoise.frostThrust(cast);
            case TURTLE_SHELL -> tortoise.shell(cast);
            case TIDAL_WAVE -> tortoise.tidalWave(cast);
            case SANCTUARY -> tortoise.sanctuary(cast);
            case BATTLE_STANCE, IRON_STANCE, VENOM, LONG_REACH, HAWK_EYE, ARCANE_FOCUS,
                 PREDATOR, BURNING_PLUME, DRAGON_SCALE, TORTOISE_ARMOR ->
                    throw new IllegalArgumentException(skill + "은(는) 패시브입니다");
        }
        return null;
    }

    void togglePassive(Player player, WeaponKind weapon) {
        Skill skill = Skill.of(weapon, Input.PASSIVE);
        if (!book.isUnlocked(player, skill)) {
            player.sendActionBar(Text.of("<#FFC9C4>[%s] 전투 %s레벨에 열립니다", skill.label(),
                    book.settings().requiredLevel(skill)));
            return;
        }
        boolean on = passives.toggle(player, weapon);
        effects.apply(player, profiles.get(player.getUniqueId()));
        player.sendActionBar(Text.of(on ? "<#6BE585>[%s] 켜짐  <white>%s" : "<#8A8A99>[%s] 꺼짐", skill.label(),
                book.effectText(skill)));
        if (on) {
            strokes.circle(player::getLocation, 1.8, 12, Palette.of(weapon));
            strokes.helix(player::getLocation, 1.1, 2.4, 2, 8, Palette.of(weapon));
        }
        player.playSound(player.getLocation(), on ? Sound.BLOCK_BEACON_ACTIVATE : Sound.BLOCK_BEACON_DEACTIVATE, 0.5f, 1.6f);
    }

    /** 켜 둔 패시브에 따라 맞은 대상을 중독시키거나 불태우고, 사냥의 시간에는 발톱 자국을 남긴다. */
    void afflict(Player player, WeaponKind weapon, LivingEntity target) {
        if (weapon == WeaponKind.DAGGER && passives.isOn(player, weapon)) {
            poison(target);
        } else if (weapon == WeaponKind.VERMILION_BIRD && passives.isOn(player, weapon)) {
            PhoenixArts.ignite(target);
        } else if (weapon == WeaponKind.WHITE_TIGER && passives.has(player, Passives.Buff.HUNT)) {
            tiger.huntStrike(player, target);
        }
    }

    /** 독이 듣지 않는 언데드는 시들게 한다. */
    private static void poison(LivingEntity target) {
        if (!target.addPotionEffect(new PotionEffect(PotionEffectType.POISON, 60, 1))) {
            target.addPotionEffect(new PotionEffect(PotionEffectType.WITHER, 60, 1));
        }
        Fx.dust(Fx.middle(target), POISON_COLOR, 8, 0.3);
    }

    /** 환생을 준비했으면 되살린다. @return 되살렸으면 true */
    boolean rebirth(Player player) {
        boolean ready = passives.has(player, Passives.Buff.REBIRTH);
        if (ready) {
            phoenix.rebirth(player);
        }
        return ready;
    }

    /** @return 스킬로 쏜 화살이 아니면 null */
    Skill skillOf(AbstractArrow arrow) {
        return ranged.skillOf(arrow);
    }

    void explode(AbstractArrow arrow, Player player) {
        ranged.explode(arrow, player);
    }
}

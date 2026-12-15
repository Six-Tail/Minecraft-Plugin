package kr.kkori.rpg.skill;

import org.bukkit.Location;
import org.bukkit.Sound;

/** 큰 장면에 쓰는 소리의 묶음. 낮은 울림 위에 색마다 다른 소리를 겹쳐, 같은 폭발도 불과 물과 벼락이 다르게 들린다. */
final class Score {

    private Score() {
    }

    /** 사방신의 궁극기를 알리는 뿔피리 */
    static void herald(Location at, Palette color) {
        switch (color) {
            case DRAGON -> Fx.sound(at, Sound.ITEM_GOAT_HORN_SOUND_5, 0.9, 0.9);
            case TIGER -> Fx.sound(at, Sound.ITEM_GOAT_HORN_SOUND_1, 1, 0.7);
            case PHOENIX -> Fx.sound(at, Sound.ITEM_GOAT_HORN_SOUND_1, 0.9, 1.15);
            default -> Fx.sound(at, Sound.ITEM_GOAT_HORN_SOUND_3, 0.9, 0.75);
        }
        Fx.sound(at, Sound.BLOCK_BELL_RESONATE, 0.8, 0.6);
    }

    /**
     * 힘이 차오르는 고동. 끝에 가까울수록 높아진다.
     *
     * @param grown 0에서 1까지
     */
    static void pulse(Location at, Palette color, double grown) {
        Fx.sound(at, Sound.ENTITY_WARDEN_HEARTBEAT, 1.5, 0.6 + grown * 0.6);
        switch (color) {
            case DRAGON -> Fx.sound(at, Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 0.3, 1.2 + grown * 0.7);
            case PHOENIX, FLAME -> Fx.sound(at, Sound.ITEM_FIRECHARGE_USE, 0.6, 0.5 + grown * 0.6);
            case TORTOISE -> Fx.sound(at, Sound.AMBIENT_UNDERWATER_ENTER, 0.5, 0.9 + grown * 0.6);
            case TIGER -> Fx.sound(at, Sound.ENTITY_WIND_CHARGE_WIND_BURST, 0.4, 0.6 + grown * 0.5);
            default -> Fx.sound(at, Sound.BLOCK_BEACON_POWER_SELECT, 0.5, 0.7 + grown * 0.9);
        }
    }

    /** 절정의 대폭발 */
    static void impact(Location at, Palette color) {
        Fx.sound(at, Sound.ENTITY_GENERIC_EXPLODE, 1.5, 0.6);
        switch (color) {
            case DRAGON -> {
                Fx.sound(at, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 1.4, 0.9);
                Fx.sound(at, Sound.ENTITY_PLAYER_SPLASH_HIGH_SPEED, 1, 0.6);
            }
            case TIGER -> {
                Fx.sound(at, Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 1.5, 0.6);
                Fx.sound(at, Sound.ENTITY_BREEZE_WIND_BURST, 1.2, 0.6);
            }
            case PHOENIX, FLAME -> {
                Fx.sound(at, Sound.ENTITY_DRAGON_FIREBALL_EXPLODE, 1.4, 0.7);
                Fx.sound(at, Sound.ENTITY_BLAZE_SHOOT, 1.2, 0.5);
                Fx.sound(at, Sound.ENTITY_BLAZE_BURN, 1.2, 0.7);
            }
            case TORTOISE -> {
                Fx.sound(at, Sound.ENTITY_PLAYER_SPLASH_HIGH_SPEED, 1.5, 0.6);
                Fx.sound(at, Sound.AMBIENT_UNDERWATER_ENTER, 1.4, 0.5);
                Fx.sound(at, Sound.ITEM_MACE_SMASH_GROUND, 1, 0.5);
            }
            case FROST -> {
                Fx.sound(at, Sound.BLOCK_GLASS_BREAK, 1.5, 0.5);
                Fx.sound(at, Sound.BLOCK_AMETHYST_CLUSTER_BREAK, 1.5, 0.6);
            }
            case GOLD -> {
                Fx.sound(at, Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 1.5, 0.5);
                Fx.sound(at, Sound.BLOCK_ANVIL_LAND, 0.6, 0.5);
            }
            case VIOLET -> {
                Fx.sound(at, Sound.ENTITY_WITHER_BREAK_BLOCK, 0.9, 0.6);
                Fx.sound(at, Sound.PARTICLE_SOUL_ESCAPE, 2, 0.6);
            }
            case JADE -> {
                Fx.sound(at, Sound.ENTITY_BREEZE_WIND_BURST, 1.4, 0.7);
                Fx.sound(at, Sound.ITEM_TRIDENT_THUNDER, 0.8, 1.2);
            }
            default -> Fx.sound(at, Sound.ITEM_TRIDENT_THUNDER, 1.2, 0.9);
        }
    }

    /** 절정 뒤에 멀어지며 되울리는 소리 */
    static void echo(Location at, Palette color, double left) {
        Fx.sound(at, Sound.ENTITY_GENERIC_EXPLODE, 0.3 + left * 0.5, 0.6 + left * 0.2);
        switch (color) {
            case DRAGON, AZURE -> Fx.sound(at, Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 0.3 + left * 0.4, 0.8);
            case PHOENIX, FLAME -> Fx.sound(at, Sound.ENTITY_BLAZE_SHOOT, 0.3 + left * 0.4, 0.6);
            case TORTOISE -> Fx.sound(at, Sound.ENTITY_GENERIC_SPLASH, 0.5 + left * 0.6, 0.5);
            default -> Fx.sound(at, Sound.ENTITY_BREEZE_WIND_BURST, 0.3 + left * 0.4, 0.7);
        }
    }
}

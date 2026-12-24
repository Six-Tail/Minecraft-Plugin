package kr.kkori.rpg.ui;

import kr.kkori.rpg.combat.StatEffects;
import org.bukkit.GameMode;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;

/**
 * 화면 아래에 숫자로 보여 줄 체력과 배고픔
 *
 * @param absorption 황금 사과 등으로 얻은 추가 체력
 * @param showFood   탈것의 체력이 배고픔 자리에 나올 때는 false
 */
record Vitals(double health, double maxHealth, double absorption, Fill healthFill, int food, Fill foodFill, boolean showFood) {

    /** 막대의 색. 순서는 리소스팩의 textures/hud/vital_bars.png의 줄 순서와 같다. */
    enum Fill { HEALTH, POISON, WITHER, FROZEN, FOOD, HUNGER }

    static final int MAX_FOOD = 20;

    /** @return 바닐라처럼 체력을 보여 주지 않는 게임 모드이면 null */
    static Vitals of(Player player) {
        if (player.getGameMode() == GameMode.CREATIVE || player.getGameMode() == GameMode.SPECTATOR) {
            return null;
        }
        return new Vitals(player.getHealth(), StatEffects.maxHealth(player), player.getAbsorptionAmount(), healthFill(player),
                player.getFoodLevel(), player.hasPotionEffect(PotionEffectType.HUNGER) ? Fill.HUNGER : Fill.FOOD,
                !(player.getVehicle() instanceof LivingEntity));
    }

    private static Fill healthFill(Player player) {
        if (player.hasPotionEffect(PotionEffectType.POISON)) {
            return Fill.POISON;
        } else if (player.hasPotionEffect(PotionEffectType.WITHER)) {
            return Fill.WITHER;
        }
        return player.isFrozen() ? Fill.FROZEN : Fill.HEALTH;
    }
}

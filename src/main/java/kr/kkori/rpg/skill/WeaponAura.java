package kr.kkori.rpg.skill;

import kr.kkori.rpg.gear.GearItems;
import kr.kkori.rpg.gear.WeaponKind;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Vector;

import java.util.concurrent.ThreadLocalRandom;

/** +10 이상 강화한 무기와 사방신 무기 주변에 흩날리는 입자. 무기 둘레의 빛은 리소스팩의 아이템 모델이 그린다. */
public final class WeaponAura {

    private static final int LEVEL = 10;
    private static final int PERIOD = 3;

    private final GearItems items;

    public WeaponAura(GearItems items) {
        this.items = items;
    }

    public void start(Plugin plugin) {
        plugin.getServer().getScheduler().runTaskTimer(plugin,
                () -> plugin.getServer().getOnlinePlayers().forEach(this::show), PERIOD, PERIOD);
    }

    private void show(Player player) {
        ItemStack weapon = player.getInventory().getItemInMainHand();
        WeaponKind kind = items.kind(weapon);
        if (kind == null || !kind.isMythic() && items.read(weapon).level() < LEVEL || player.getGameMode() == GameMode.SPECTATOR
                || player.isInvisible()) {
            return;
        }
        // 오른손에서 앞쪽 위로 뻗은 무기의 어딘가
        ThreadLocalRandom random = ThreadLocalRandom.current();
        double along = random.nextDouble(0.2, 1.3);
        Vector forward = Fx.forward(player);
        Vector right = new Vector(-forward.getZ(), 0, forward.getX());
        Location at = player.getLocation().add(0, (player.isSneaking() ? 0.65 : 0.85) + along * 0.6, 0)
                .add(right.multiply(0.4)).add(forward.multiply(0.35 + along * 0.6));
        Fx.dust(at, color(kind, weapon), 1, 0.08);
    }

    /** 리소스팩에서 재료마다 쓰는 빛의 색 (tools/art/weapons.py의 MATERIALS) */
    private static int color(WeaponKind kind, ItemStack weapon) {
        switch (kind) {
            case WHITE_TIGER -> {
                return 0xEAF6FF;
            }
            case VERMILION_BIRD -> {
                return 0xFF5A1E;
            }
            case AZURE_DRAGON -> {
                return 0x2FE0C0;
            }
            case BLACK_TORTOISE -> {
                return 0x2E7BE0;
            }
            default -> {
            }
        }
        String name = weapon.getType().name();
        return switch (name.substring(0, Math.max(0, name.indexOf('_')))) {
            case "WOODEN" -> 0x8FE04A;
            case "STONE" -> 0xFF9A2E;
            case "COPPER" -> 0x35E6B8;
            case "GOLDEN" -> 0xFF3F5E;
            case "DIAMOND" -> 0xD05CFF;
            case "NETHERITE" -> 0xFF5F1E;
            default -> 0x3FA4FF;
        };
    }
}

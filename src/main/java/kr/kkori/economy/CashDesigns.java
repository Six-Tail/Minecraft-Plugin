package kr.kkori.economy;

import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** 금액에 따라 동전, 지폐, 수표 등으로 바뀌는 화폐 모양 */
public final class CashDesigns {

    /** @param model 리소스팩의 아이템 모델 */
    public record Design(long min, String name, String color, NamespacedKey model) {

        /** 을/를을 붙인 이름. 예: "수표를", "구리 동전을" */
        public String asObject() {
            char last = name.charAt(name.length() - 1);
            boolean hasFinalConsonant = last >= '가' && last <= '힣' && (last - '가') % 28 != 0;
            return name + (hasFinalConsonant ? "을" : "를");
        }
    }

    private static final Design DEFAULT =
            new Design(0, "수표", "#FFD76A", NamespacedKey.minecraft("paper"));

    private final List<Design> descending;

    public CashDesigns(ConfigurationSection config) {
        this.descending = config.getMapList("cash").stream()
                .map(CashDesigns::parse)
                .filter(Objects::nonNull)
                .sorted(Comparator.comparingLong(Design::min).reversed())
                .toList();
    }

    public Design of(long amount) {
        return descending.stream().filter(design -> amount >= design.min()).findFirst().orElse(DEFAULT);
    }

    /** 항목이 빠졌거나 잘못된 줄은 건너뛴다. */
    private static Design parse(Map<?, ?> entry) {
        NamespacedKey model = NamespacedKey.fromString(String.valueOf(entry.get("model")));
        if (!(entry.get("min") instanceof Number min) || !(entry.get("name") instanceof String name)
                || name.isBlank() || model == null) {
            return null;
        }
        String color = String.valueOf(entry.get("color"));
        return new Design(min.longValue(), name, color.matches("#[0-9A-Fa-f]{6}") ? color : DEFAULT.color(), model);
    }
}

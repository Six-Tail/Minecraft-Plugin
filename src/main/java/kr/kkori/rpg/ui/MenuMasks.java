package kr.kkori.rpg.ui;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

/**
 * 기능이 없는 칸에 까는 아이템. 배경과 똑같은 그림이라 보이지 않으며,
 * 마우스를 올렸을 때 게임이 그리는 선택 표시를 가려 누를 수 없는 칸임을 알 수 있게 한다.
 */
public final class MenuMasks {

    private final Map<String, Map<Integer, ItemStack>> masks = new HashMap<>();

    public MenuMasks() throws IOException {
        Properties properties = new Properties();
        try (InputStream input = MenuMasks.class.getResourceAsStream("/menu-masks.properties")) {
            properties.load(new InputStreamReader(input, StandardCharsets.UTF_8));
        }
        for (String name : properties.stringPropertyNames()) {
            int dot = name.indexOf('.');
            masks.computeIfAbsent(name.substring(0, dot), menu -> new HashMap<>())
                    .put(Integer.parseInt(name.substring(dot + 1)), create(properties.getProperty(name)));
        }
    }

    /** @param menu 배경 이미지 이름 (menu_*.png의 * 부분) */
    Map<Integer, ItemStack> of(String menu) {
        return masks.getOrDefault(menu, Map.of());
    }

    private static ItemStack create(String number) {
        ItemStack item = new ItemStack(Material.PAPER);
        item.editMeta(meta -> {
            meta.setItemModel(new NamespacedKey("kkori", "menu/mask_" + number));
            meta.setHideTooltip(true);
        });
        return item;
    }
}

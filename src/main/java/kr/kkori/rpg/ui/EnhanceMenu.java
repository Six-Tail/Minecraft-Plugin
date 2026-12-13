package kr.kkori.rpg.ui;

import kr.kkori.rpg.Text;
import kr.kkori.rpg.gear.Gear;
import kr.kkori.rpg.gear.GearType;
import kr.kkori.rpg.gear.Smith;
import kr.kkori.rpg.gear.Smith.Outcome;
import kr.kkori.rpg.ui.Glyphs.Paint;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * /강화 창. 보관함이나 착용 칸의 장비를 클릭해 고르고 버튼을 눌러 강화한다.
 * 제목 자리에 그린 글자는 바꿀 수 없으므로 상태가 바뀔 때마다 창을 새로 연다.
 */
public final class EnhanceMenu extends Menu {

    // 칸 위치는 배경 이미지(menu_enhance.png)와 맞춰야 한다
    private static final List<Integer> WORN_SLOTS = List.of(10, 19, 28, 37);
    private static final List<String> WORN_LABELS = List.of("투구", "갑옷", "바지", "신발");
    /** 플레이어 보관함에서 투구 칸의 번호. 갑옷, 바지, 신발은 하나씩 작아진다. */
    private static final int HELMET = 39;
    private static final int ITEM_SLOT = 21;
    private static final int RESULT_SLOT = 25;
    private static final List<Integer> OUTCOME_SLOTS = List.of(22, 23, 24);
    private static final List<Integer> BUTTON_SLOTS = List.of(39, 40, 41, 42, 43);

    private static final int NOTHING = -1;
    /** 제목이 시작하는 위치에서 창의 왼쪽 끝까지 */
    private static final int WINDOW_X = -8;
    private static final int WINDOW_WIDTH = 176;
    private static final TextColor GOLD = TextColor.color(0xFFD76A);

    private enum Button {
        ON("on", "\uE020", "\uE021"), OFF("off", "\uE022", "\uE023"), MAX("max", "\uE024", "\uE025");

        private final String image;
        private final String left;
        private final String right;

        Button(String image, String left, String right) {
            this.image = image;
            this.left = left;
            this.right = right;
        }
    }

    private final Smith smith;
    /** 고른 장비가 있는 플레이어 보관함의 칸. 없으면 NOTHING */
    private final int selected;
    private final Gear gear;
    private final Outcome last;

    /** 손에 든 장비를 고른 채로 연다. */
    public EnhanceMenu(Player player, MenuContext context, Smith smith) {
        this(player, context, smith, player.getInventory().getHeldItemSlot(), null);
    }

    private EnhanceMenu(Player player, MenuContext context, Smith smith, int slot, Outcome last) {
        this(player, context, smith, slot, slot == NOTHING ? null : smith.items().read(player.getInventory().getItem(slot)), last);
    }

    private EnhanceMenu(Player player, MenuContext context, Smith smith, int slot, Gear gear, Outcome last) {
        super(player, context, title(player, context, smith, gear, last), "enhance");
        this.smith = smith;
        this.selected = gear == null ? NOTHING : slot;
        this.gear = gear;
        this.last = last;
    }

    private static Component title(Player player, MenuContext context, Smith smith, Gear gear, Outcome last) {
        if (!context.images()) {
            return Component.text("강화");
        }
        Glyphs glyphs = context.glyphs();
        Glyphs.Line line = glyphs.line();
        line.image(WINDOW_X, "menu", "\uE007", WINDOW_WIDTH);
        line.image(WINDOW_X + 83, "menu", "\uE019", 48);
        line.image(WINDOW_X + 18, "menu", "\uE01A", 32);
        line.image(WINDOW_X + 79, "menu", switch (last) {
            case SUCCESS -> "\uE029";
            case KEPT -> "\uE02A";
            case DROPPED -> "\uE02B";
            case null, default -> "\uE028";
        }, 54);
        Button button = button(player, smith, gear);
        line.image(WINDOW_X + 61, "menu", button.left, 45);
        line.image(WINDOW_X + 106, "menu", button.right, 45);

        List<String> texts = infoTexts(smith, gear);
        int gap = 12;
        int width = texts.stream().mapToInt(glyphs::width).sum() + gap * (texts.size() - 1);
        int x = WINDOW_X + (WINDOW_WIDTH - width) / 2;
        for (int i = 0; i < texts.size(); i++) {
            line.text(x, "menu_info", texts.get(i), i == 0 && gear != null ? Paint.GOLD : Paint.WHITE);
            x += glyphs.width(texts.get(i)) + gap;
        }

        TextComponent.Builder title = Component.text();
        for (Glyphs.Piece piece : line.pieces()) {
            title.append(Component.text(piece.text(), piece.paint() == Paint.GOLD ? GOLD : NamedTextColor.WHITE)
                    .font(Key.key("kkori", piece.font())));
        }
        return title.build();
    }

    /** 창 위쪽에 쓰는 안내. 새 글자를 쓰려면 tools/art/hud.py의 TEXT에도 넣어야 한다. */
    private static List<String> infoTexts(Smith smith, Gear gear) {
        if (gear == null) {
            return List.of("강화할 장비를 클릭하세요");
        }
        if (smith.isMax(gear)) {
            return List.of("+" + gear.level() + " 최대 강화");
        }
        return List.of("+" + gear.level() + " → +" + (gear.level() + 1),
                "성공 " + Text.number(smith.chance(gear)) + "%", smith.costText(gear));
    }

    private static Button button(Player player, Smith smith, Gear gear) {
        if (gear == null) {
            return Button.OFF;
        }
        return smith.isMax(gear) ? Button.MAX : smith.canPay(player, gear) ? Button.ON : Button.OFF;
    }

    @Override
    protected void render() {
        for (int i = 0; i < WORN_SLOTS.size(); i++) {
            ItemStack worn = player.getInventory().getItem(HELMET - i);
            set(WORN_SLOTS.get(i), GearType.of(worn) == null ? empty(WORN_LABELS.get(i) + " 없음") : worn.clone());
        }
        if (gear == null) {
            set(ITEM_SLOT, empty("보관함이나 착용 칸의 장비를 클릭하세요"));
            set(RESULT_SLOT, empty("강화 결과"));
        } else {
            ItemStack item = player.getInventory().getItem(selected).clone();
            set(ITEM_SLOT, item);
            ItemStack result = item.clone();
            if (!smith.isMax(gear)) {
                smith.items().write(result, gear.withLevel(gear.level() + 1));
            }
            set(RESULT_SLOT, result);
        }
        renderButton();
        if (context.images()) {
            String image = last == null ? "none" : last.name().toLowerCase(java.util.Locale.ROOT);
            for (int i = 0; i < OUTCOME_SLOTS.size(); i++) {
                ItemStack piece = item(Material.PAPER, Component.empty(), List.of());
                int index = i;
                piece.editMeta(meta -> {
                    meta.setItemModel(new NamespacedKey("kkori", "menu/enhance_result_" + image + "_" + index));
                    meta.setHideTooltip(true);
                });
                set(OUTCOME_SLOTS.get(i), piece);
            }
        }
    }

    private void renderButton() {
        Button state = button(player, smith, gear);
        ItemStack button = item(Material.ANVIL, Text.item(state == Button.MAX ? "<#FFD76A>최대 단계" : "<#FFB37A>강화하기"),
                buttonLore(state));
        if (!context.images()) {
            set(BUTTON_SLOTS.get(2), button);
            return;
        }
        for (int i = 0; i < BUTTON_SLOTS.size(); i++) {
            ItemStack piece = button.clone();
            NamespacedKey model = new NamespacedKey("kkori", "menu/enhance_button_" + state.image + "_" + i);
            piece.editMeta(meta -> meta.setItemModel(model));
            set(BUTTON_SLOTS.get(i), piece);
        }
    }

    private List<Component> buttonLore(Button state) {
        if (gear == null) {
            return List.of(Text.item("<#8A8A99>먼저 장비를 고르세요"));
        }
        if (state == Button.MAX) {
            return List.of(Text.item("<#8A8A99>더 강화할 수 없습니다"));
        }
        List<Component> lore = new ArrayList<>();
        lore.add(Component.empty());
        lore.add(Text.item("<#8A8A99>성공 확률  <white>%s%%", Text.number(smith.chance(gear))));
        lore.add(Text.item("<#8A8A99>비용  <#FFD76A>%s", smith.costText(gear)));
        if (smith.chance(gear) < 100) {
            lore.add(smith.canDrop(gear)
                    ? Text.item("<#8A8A99>실패하면  <#FF6B5E>+%s(으)로 하락", gear.level() - 1)
                    : Text.item("<#8A8A99>실패하면  <white>단계 유지"));
        }
        lore.add(Component.empty());
        lore.add(state == Button.ON ? Text.item("<#6EC6FF>▶ 클릭하여 강화") : Text.item("<#FF6B5E>돈이 부족합니다"));
        return lore;
    }

    @Override
    protected void click(int slot, boolean shift) {
        int worn = WORN_SLOTS.indexOf(slot);
        if (worn >= 0) {
            clickOwn(HELMET - worn);
        } else if (BUTTON_SLOTS.contains(slot) && gear != null && !smith.isMax(gear)) {
            enhance();
        }
    }

    @Override
    protected void clickOwn(int slot) {
        if (GearType.of(player.getInventory().getItem(slot)) == null) {
            deniedSound();
            return;
        }
        clickSound();
        new EnhanceMenu(player, context, smith, slot, null).open();
    }

    private void enhance() {
        Outcome outcome = smith.enhance(player, selected, gear);
        switch (outcome) {
            case SUCCESS -> {
                play(Sound.BLOCK_ANVIL_USE, 0.5f, 1.4f);
                play(Sound.ENTITY_PLAYER_LEVELUP, 0.6f, 1.3f);
            }
            case KEPT -> play(Sound.BLOCK_ANVIL_LAND, 0.4f, 0.7f);
            case DROPPED -> play(Sound.ENTITY_ITEM_BREAK, 0.8f, 0.7f);
            case NO_MONEY, UNAVAILABLE -> deniedSound();
        }
        new EnhanceMenu(player, context, smith, selected,
                outcome == Outcome.NO_MONEY || outcome == Outcome.UNAVAILABLE ? null : outcome).open();
    }

    private void play(Sound sound, float volume, float pitch) {
        player.playSound(player.getLocation(), sound, volume, pitch);
    }

    /** 빈칸의 설명. 이미지를 쓰지 않으면 비워 둔다. */
    private ItemStack empty(String label) {
        return context.images() ? button(label) : null;
    }
}

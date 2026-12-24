package kr.kkori.rpg.ui;

import kr.kkori.rpg.Text;
import kr.kkori.rpg.book.BookTools;
import kr.kkori.rpg.book.WorldMap;
import kr.kkori.rpg.book.WorldMap.Mark;
import kr.kkori.rpg.book.WorldMap.MarkType;
import kr.kkori.rpg.ui.Glyphs.Paint;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** 마법 책의 지도 창. 창 제목에 한 줄 높이의 막대 글자를 색칠해 이어 붙여 그리므로 시점과 상관없이 보인다. */
public final class MapMenu extends Menu {

    // 칸과 지도의 위치는 배경 이미지(menu_map.png), 글자는 kkori:map 글꼴과 맞춰야 한다
    private static final int BACK_SLOT = 45;
    private static final int HAND_SLOT = 53;
    private static final int COLUMNS = 9;
    private static final int SLOT_SIZE = 18;
    private static final Key FONT = Key.key("kkori", "map");
    private static final char BARS = '\uE000';
    /** 너비가 1, 2, 4, ... 128인 막대의 수. 되돌아가는 공백도 같은 순서로 있다. */
    private static final int BAR_KINDS = 8;
    private static final char BACK = '\uF800';

    private static final int OUTLINE = 0x1A1420;
    private static final int REACH = 5;

    private final BookTools tools;

    MapMenu(Player player, MenuContext context, BookTools tools) {
        super(player, context, title(player, context, tools.map()), "map");
        this.tools = tools;
    }

    private static Component title(Player player, MenuContext context, WorldMap map) {
        Glyphs.Line line = context.glyphs().line();
        line.image(WINDOW_X, "menu", "\uE00D", WINDOW_WIDTH);
        line.image(WINDOW_X + 64, "menu", "\uE03D", 48);
        String place = map.place(player);
        line.text(WINDOW_X + (WINDOW_WIDTH - context.glyphs().width(place)) / 2, "menu_map", place, Paint.GOLD);
        line.moveTo(0);
        int[] picture = map.picture(player);
        map.marks(player).forEach(mark -> stamp(picture, mark, player.getYaw()));
        return title(line).append(draw(picture));
    }

    /** 같은 색이 이어지는 만큼을 막대 하나로 그린다. */
    static Component draw(int[] picture) {
        TextComponent.Builder result = Component.text().font(FONT);
        for (int row = 0; row < picture.length / WorldMap.WIDTH; row++) {
            int end = 0;
            while (end < WorldMap.WIDTH) {
                int start = end;
                int color = picture[row * WorldMap.WIDTH + start];
                while (end < WorldMap.WIDTH && picture[row * WorldMap.WIDTH + end] == color) {
                    end++;
                }
                StringBuilder run = new StringBuilder();
                for (int bit = BAR_KINDS - 1; bit >= 0; bit--) {
                    if ((end - start >> bit & 1) != 0) { // 막대는 너비보다 1픽셀 더 나아간다
                        run.append((char) (BARS + row * BAR_KINDS + bit)).append(BACK);
                    }
                }
                if (end == WorldMap.WIDTH) { // 다음 줄의 처음으로
                    for (int bit = BAR_KINDS - 1; bit >= 0; bit--) {
                        if ((end >> bit & 1) != 0) {
                            run.append((char) (BACK + bit));
                        }
                    }
                }
                result.append(Component.text(run.toString(), TextColor.color(color)));
            }
        }
        return result.build();
    }

    private static void stamp(int[] picture, Mark mark, float yaw) {
        int color = switch (mark.type()) {
            case SPAWN -> 0xFFD23C;
            case DEATH -> 0xF0463C;
            case MATE -> 0x4CB4FF;
            case SELF -> 0xFFFFFF;
        };
        for (int dy = -REACH; dy <= REACH; dy++) {
            for (int dx = -REACH; dx <= REACH; dx++) {
                double outside = distance(mark.type(), dx, dy, Math.toRadians(yaw));
                int at = (mark.y() + dy) * WorldMap.WIDTH + mark.x() + dx;
                if (outside <= 1) {
                    picture[at] = outside <= 0 ? color : OUTLINE;
                }
            }
        }
    }

    /** 표시의 모양에서 얼마나 벗어났는지. 0 이하면 안쪽이다. */
    private static double distance(MarkType type, int x, int y, double yaw) {
        if (type == MarkType.DEATH) {
            return Math.max(Math.abs(Math.abs(x) - Math.abs(y)) * 0.75, Math.max(Math.abs(x), Math.abs(y)) - 3);
        }
        if (type != MarkType.SELF) {
            return Math.abs(x) + Math.abs(y) - 3;
        }
        double ahead = -x * Math.sin(yaw) + y * Math.cos(yaw); // 바라보는 쪽이 뾰족한 화살표
        double aside = Math.abs(x * Math.cos(yaw) + y * Math.sin(yaw));
        return Math.max(aside - (3.6 - ahead) * 0.5, -2.6 - ahead);
    }

    @Override
    protected void render() {
        set(BACK_SLOT, button("뒤로"));
        set(HAND_SLOT, icon(Material.MAP, "book/map", Text.item("<#FFD76A>손에 들고 보기"), List.of(
                Text.item("<#8A8A99>책이 지도로 바뀌어 걸으면서 볼 수 있습니다"),
                Text.item("<#8A8A99>1인칭 시점에서 아래를 내려다보면 보입니다"),
                Text.item("<#8A8A99>다시 우클릭하면 접힙니다"))));
        // 표시 위에 마우스를 올리면 이름이 나온다
        Map<Integer, List<Component>> names = new TreeMap<>();
        for (Mark mark : tools.map().marks(player)) {
            String color = switch (mark.type()) {
                case SPAWN -> "<#FFD23C>";
                case DEATH -> "<#F0463C>";
                case MATE -> "<#4CB4FF>";
                case SELF -> "<white>";
            };
            int slot = mark.y() / SLOT_SIZE * COLUMNS + Math.min(mark.x() / SLOT_SIZE, COLUMNS - 1);
            names.computeIfAbsent(slot, key -> new ArrayList<>()).add(mark.type() == MarkType.SELF
                    ? Text.item(color + "◆ %s", mark.name())
                    : Text.item(color + "◆ %s  <#8A8A99>%s블록", mark.name(), mark.distance()));
        }
        names.forEach((slot, lines) -> set(slot, icon(Material.ARROW, "blank", lines.getFirst(), lines.subList(1, lines.size()))));
    }

    @Override
    protected void click(int slot, boolean shift) {
        if (slot == BACK_SLOT) {
            clickSound();
            new BookMenu(player, context, tools).open();
        } else if (slot == HAND_SLOT) {
            unfold(player, tools);
        }
    }

    /** 손에 든 책을 지도로 바꾼다. */
    static void unfold(Player player, BookTools tools) {
        player.closeInventory();
        if (!tools.map().open(player)) {
            Text.send(player, Text.FAIL + "마법 책을 손에 들고 펼치세요.");
        }
    }
}

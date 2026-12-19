package kr.kkori.kingdom;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;

import java.util.Arrays;

/** MiniMessage 텍스트 도우미. 인자는 태그로 해석되지 않도록 이스케이프한다. */
public final class Text {

    public static final String OK = "<#6BE585>✔ <white>";
    public static final String FAIL = "<#FF6B5E>✖ <#FFC9C4>";
    public static final String INFO = "<#FFD76A>● <white>";

    private static final MiniMessage MINI = MiniMessage.miniMessage();

    private Text() {
    }

    public static Component of(String template, Object... args) {
        Object[] escaped = Arrays.stream(args).map(arg -> MINI.escapeTags(String.valueOf(arg))).toArray();
        return MINI.deserialize(template.formatted(escaped));
    }

    /** 아이템 이름과 설명용. 기본 기울임을 없앤다. */
    public static Component item(String template, Object... args) {
        return of(template, args).decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    public static void send(Audience target, String template, Object... args) {
        target.sendMessage(of(template, args));
    }

    /** 접속한 모두와 콘솔에 알린다. */
    public static void broadcast(String template, Object... args) {
        Bukkit.broadcast(of(template, args));
    }

    /** 1234567 → "1,234,567" */
    public static String number(int value) {
        return "%,d".formatted(value);
    }

    /** 채워진 칸과 빈 칸의 색을 나눈 진행 막대 */
    public static String bar(double ratio, int cells) {
        int filled = (int) Math.floor(Math.clamp(ratio, 0, 1) * cells);
        return "<#FFB347>" + "▰".repeat(filled) + "<#4A4A55>" + "▱".repeat(cells - filled);
    }
}

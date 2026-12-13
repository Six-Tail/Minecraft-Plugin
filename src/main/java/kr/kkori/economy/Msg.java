package kr.kkori.economy;

import kr.kkori.economy.api.EconomyResult;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;

import java.util.Arrays;

/** MiniMessage 형식의 메시지 도우미. 인자는 태그로 해석되지 않도록 이스케이프한다. */
public final class Msg {

    public static final String OK = "<#6BE585>✔ <white>";
    public static final String FAIL = "<#FF6B5E>✖ <#FFC9C4>";
    public static final String INFO = "<#FFD76A>● <white>";
    /** 금액을 강조하고 다시 본문 색으로 돌아온다. */
    public static final String MONEY = "<#FFD76A>%s<white>";

    private static final MiniMessage MINI = MiniMessage.miniMessage();

    private Msg() {
    }

    public static Component of(String template, Object... args) {
        Object[] escaped = Arrays.stream(args).map(arg -> MINI.escapeTags(String.valueOf(arg))).toArray();
        return MINI.deserialize(template.formatted(escaped));
    }

    public static void send(Audience target, String template, Object... args) {
        target.sendMessage(of(template, args));
    }

    public static void sendFailure(Audience target, EconomyResult result) {
        send(target, FAIL + switch (result) {
            case INVALID_AMOUNT -> "금액은 1 이상이어야 합니다.";
            case INSUFFICIENT_FUNDS -> "잔고가 부족합니다.";
            case MAX_BALANCE_EXCEEDED -> "최대 보유 잔고를 넘어서 처리할 수 없습니다.";
            case SAME_ACCOUNT -> "자신에게는 송금할 수 없습니다.";
            case SUCCESS -> throw new IllegalArgumentException("실패 결과가 아닙니다.");
        });
    }
}

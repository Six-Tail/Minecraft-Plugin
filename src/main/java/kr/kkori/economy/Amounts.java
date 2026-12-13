package kr.kkori.economy;

import net.kyori.adventure.audience.Audience;

import java.util.OptionalLong;
import java.util.regex.Pattern;

/** 명령어로 입력한 금액 해석. 숫자와 천 단위 쉼표만 허용하므로 NaN, 음수, 소수는 들어올 수 없다. */
public final class Amounts {

    private static final Pattern DIGITS = Pattern.compile("[0-9]{1,16}");

    private Amounts() {
    }

    public static OptionalLong parse(String input) {
        String digits = input.replace(",", "");
        if (!DIGITS.matcher(digits).matches()) {
            return OptionalLong.empty();
        }
        long amount = Long.parseLong(digits);
        return amount <= Settings.HARD_LIMIT ? OptionalLong.of(amount) : OptionalLong.empty();
    }

    /** 해석할 수 없으면 안내를 보내고 비어 있는 값을 반환한다. */
    public static OptionalLong parseOrWarn(Audience sender, String input) {
        OptionalLong amount = parse(input);
        if (amount.isEmpty()) {
            Msg.send(sender, Msg.FAIL + "금액은 소수점 없는 숫자로 입력하세요. <#8A8A99>예: 5000");
        }
        return amount;
    }

    /** 송금과 수표 발행의 1회 한도까지 확인한다. */
    public static OptionalLong parseTransaction(Audience sender, String input, Settings settings, EconomyService economy) {
        OptionalLong amount = parseOrWarn(sender, input);
        if (amount.isEmpty()) {
            return amount;
        }
        if (amount.getAsLong() < settings.minTransaction()) {
            Msg.send(sender, Msg.FAIL + "최소 금액은 %s입니다.", economy.format(settings.minTransaction()));
            return OptionalLong.empty();
        }
        if (amount.getAsLong() > settings.maxTransaction()) {
            Msg.send(sender, Msg.FAIL + "최대 금액은 %s입니다.", economy.format(settings.maxTransaction()));
            return OptionalLong.empty();
        }
        return amount;
    }
}

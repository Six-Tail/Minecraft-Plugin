package kr.kkori.rpg.command;

import kr.kkori.rpg.Growth;
import kr.kkori.rpg.Text;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/** /rpg - 관리자 명령어. 권한은 plugin.yml에서 검사하며 접속 중인 플레이어만 대상이다. */
public final class AdminCommand implements TabExecutor {

    private static final String OK = "<#6BE585>✔ <white>";
    private static final String FAIL = "<#FF6B5E>✖ <#FFC9C4>";

    private final Growth growth;

    public AdminCommand(Growth growth) {
        this.growth = growth;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String sub = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        boolean valid = sub.equals("reset") ? args.length == 2
                : (sub.equals("level") || sub.equals("exp")) && args.length == 3;
        if (!valid) {
            help(sender, label);
            return true;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            Text.send(sender, FAIL + "'%s' 플레이어는 접속 중이 아닙니다.", args[1]);
            return true;
        }
        if (sub.equals("reset")) {
            growth.resetStats(target);
            Text.send(sender, OK + "%s님의 스탯을 초기화하고 포인트를 돌려줬습니다.", target.getName());
            return true;
        }
        int value;
        try {
            value = Integer.parseInt(args[2]);
        } catch (NumberFormatException e) {
            value = 0;
        }
        if (value < 1) {
            Text.send(sender, FAIL + "1 이상의 숫자를 입력하세요.");
        } else if (sub.equals("level")) {
            int level = growth.setLevel(target, value).level();
            Text.send(sender, OK + "%s님의 레벨을 <#FFD76A>%s<white>(으)로 설정했습니다.", target.getName(), level);
        } else {
            growth.addExp(target, value, "");
            Text.send(sender, OK + "%s님에게 경험치 <#FFB347>%s<white>을 지급했습니다.", target.getName(), "%,d".formatted(value));
        }
        return true;
    }

    private void help(CommandSender sender, String label) {
        Text.send(sender, "<#FFD76A>● <white>RPG 관리자 명령어");
        Stream.of("level <플레이어> <레벨> - 레벨 설정", "exp <플레이어> <경험치> - 경험치 지급",
                        "reset <플레이어> - 스탯 초기화")
                .forEach(line -> Text.send(sender, "  <#FFD76A>/%s <white>%s", label, line));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        Stream<String> candidates = switch (args.length) {
            case 1 -> Stream.of("level", "exp", "reset");
            case 2 -> Bukkit.getOnlinePlayers().stream().map(Player::getName);
            default -> Stream.empty();
        };
        String prefix = args[args.length - 1].toLowerCase(Locale.ROOT);
        return candidates.filter(text -> text.toLowerCase(Locale.ROOT).startsWith(prefix)).toList();
    }
}

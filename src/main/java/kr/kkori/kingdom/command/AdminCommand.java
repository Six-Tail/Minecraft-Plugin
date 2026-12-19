package kr.kkori.kingdom.command;

import kr.kkori.kingdom.Text;
import kr.kkori.kingdom.capital.Capital.Phase;
import kr.kkori.kingdom.capital.CapitalService;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.stream.Stream;

/** /왕국관리 - 되돌릴 수 없는 명령이므로 끝에 '확인'을 붙여야 실행한다. */
public final class AdminCommand implements TabExecutor {

    private static final String FILL = "채우기";
    private static final String COMPLETE = "완공";
    private static final String CONFIRM = "확인";

    private final CapitalService service;

    public AdminCommand(CapitalService service) {
        this.service = service;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        boolean confirmed = args.length == 2 && args[1].equals(CONFIRM);
        if (args.length != 1 && !confirmed) {
            return false;
        }
        switch (args[0]) {
            case FILL -> fill(sender, label, confirmed);
            case COMPLETE -> complete(sender, label, confirmed);
            default -> {
                return false;
            }
        }
        return true;
    }

    private void fill(CommandSender sender, String label, boolean confirmed) {
        if (!(sender instanceof Player player)) {
            Text.send(sender, Text.FAIL + "게임 안에서만 사용할 수 있습니다.");
        } else if (service.capital().phase() != Phase.GATHERING) {
            Text.send(sender, Text.FAIL + "재료를 모으는 중이 아닙니다.");
        } else if (confirmed) {
            service.fill(player);
        } else {
            Text.send(sender, Text.INFO + "<#FFD76A>%s<white>에 모자란 재료를 모두 채웁니다. 되돌릴 수 없습니다.", service.capital().current().name());
            askToConfirm(sender, label, FILL);
        }
    }

    private void complete(CommandSender sender, String label, boolean confirmed) {
        if (service.capital().phase() != Phase.BUILDING) {
            Text.send(sender, Text.FAIL + "재료가 다 모인 뒤에 완공할 수 있습니다.");
        } else if (confirmed) {
            service.complete();
        } else {
            Text.send(sender, Text.INFO + "<#FFD76A>%s<white> 건축을 끝내고 다음 건물을 엽니다. 되돌릴 수 없습니다.", service.capital().current().name());
            askToConfirm(sender, label, COMPLETE);
        }
    }

    private static void askToConfirm(CommandSender sender, String label, String action) {
        Text.send(sender, Text.INFO + "계속하려면 <#FFD76A>/%s %s %s", label, action, CONFIRM);
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        return args.length == 1 ? Stream.of(FILL, COMPLETE).filter(name -> name.startsWith(args[0])).toList() : List.of();
    }
}

package kr.kkori.economy.command;

import kr.kkori.economy.EconomyService;
import kr.kkori.economy.Msg;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.List;

/** /잔고 [플레이어] - 다른 플레이어 조회는 관리자만 */
public final class BalanceCommand implements TabExecutor {

    private final EconomyService economy;

    public BalanceCommand(EconomyService economy) {
        this.economy = economy;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length > 0) {
            if (!sender.hasPermission("economy.admin")) {
                Msg.send(sender, "<red>다른 플레이어의 잔고는 관리자만 볼 수 있습니다.");
                return true;
            }
            Target.find(sender, economy, args[0]).ifPresent(target -> show(sender, target.name() + "의 잔고", target));
        } else if (sender instanceof Player player) {
            show(sender, "내 잔고", new Target(player.getUniqueId(), player.getName()));
        } else {
            Msg.send(sender, "<red>콘솔에서는 플레이어 이름을 입력하세요: /bal 플레이어");
        }
        return true;
    }

    private void show(CommandSender sender, String title, Target target) {
        Msg.send(sender, Msg.LINE);
        Msg.send(sender, "<yellow> 💰 %s", title);
        Msg.send(sender, "   <green><bold>%s", economy.format(economy.getBalance(target.id())));
        Msg.send(sender, Msg.LINE);
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        return args.length == 1 && sender.hasPermission("economy.admin")
                ? Target.completeKnown(economy, args[0]) : List.of();
    }
}

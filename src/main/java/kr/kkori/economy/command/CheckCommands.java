package kr.kkori.economy.command;

import kr.kkori.economy.Amounts;
import kr.kkori.economy.Checks;
import kr.kkori.economy.EconomyService;
import kr.kkori.economy.Msg;
import kr.kkori.economy.Settings;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.List;

/** /수표 <금액>, /입금 */
public final class CheckCommands implements TabExecutor {

    private final EconomyService economy;
    private final Checks checks;
    private final Settings settings;

    public CheckCommands(EconomyService economy, Checks checks, Settings settings) {
        this.economy = economy;
        this.checks = checks;
        this.settings = settings;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            Msg.send(sender, Msg.FAIL + "플레이어만 사용할 수 있습니다.");
        } else if (command.getName().equals("deposit")) {
            if (checks.isCheck(player.getInventory().getItemInMainHand())) {
                checks.redeemHeld(player);
            } else {
                checks.redeemAll(player);
            }
        } else if (args.length != 1) {
            Msg.send(player, Msg.INFO + "사용법  <#FFD76A>%s", "/" + label + " <금액>");
        } else {
            Amounts.parseTransaction(player, args[0], settings, economy)
                    .ifPresent(amount -> checks.issue(player, amount));
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        return List.of();
    }
}

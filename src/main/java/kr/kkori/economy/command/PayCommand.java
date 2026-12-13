package kr.kkori.economy.command;

import kr.kkori.economy.Amounts;
import kr.kkori.economy.EconomyService;
import kr.kkori.economy.Msg;
import kr.kkori.economy.Settings;
import kr.kkori.economy.api.EconomyResult;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.OptionalLong;

/** /송금 <플레이어> <금액> */
public final class PayCommand implements TabExecutor {

    private final EconomyService economy;
    private final Settings settings;

    public PayCommand(EconomyService economy, Settings settings) {
        this.economy = economy;
        this.settings = settings;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            Msg.send(sender, "<red>플레이어만 사용할 수 있습니다.");
            return true;
        }
        if (args.length != 2) {
            Msg.send(player, "<yellow>사용법: <white>%s", "/" + label + " <플레이어> <금액>");
            return true;
        }
        Player target = Bukkit.getPlayerExact(args[0]);
        if (target == null) {
            Msg.send(player, "<red>'%s' 플레이어는 접속 중이 아닙니다.", args[0]);
            return true;
        }
        OptionalLong amount = Amounts.parseTransaction(player, args[1], settings, economy);
        if (amount.isPresent()) {
            pay(player, target, amount.getAsLong());
        }
        return true;
    }

    private void pay(Player from, Player to, long amount) {
        EconomyResult result = economy.transfer(from.getUniqueId(), to.getUniqueId(), amount,
                "송금 " + from.getName() + " → " + to.getName());
        if (result == EconomyResult.MAX_BALANCE_EXCEEDED) {
            Msg.send(from, "<red>%s님의 최대 보유 잔고를 넘어서 송금할 수 없습니다.", to.getName());
            return;
        }
        if (!result.isSuccess()) {
            Msg.sendFailure(from, result);
            return;
        }
        String money = economy.format(amount);
        Msg.send(from, "<green>✓ <white>%s<green>님에게 <yellow>%s<green>을 보냈습니다.", to.getName(), money);
        Msg.send(from, "<gray>남은 잔고: <yellow>%s", economy.format(economy.getBalance(from.getUniqueId())));
        Msg.send(to, "<green>✓ <white>%s<green>님에게서 <yellow>%s<green>을 받았습니다.", from.getName(), money);
        Msg.send(to, "<gray>현재 잔고: <yellow>%s", economy.format(economy.getBalance(to.getUniqueId())));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        return args.length == 1
                ? Target.complete(Bukkit.getOnlinePlayers().stream()
                        .filter(player -> !player.equals(sender)).map(Player::getName), args[0])
                : List.of();
    }
}

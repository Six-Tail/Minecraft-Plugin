package kr.kkori.kingdom.command;

import kr.kkori.kingdom.Text;
import kr.kkori.kingdom.travel.Travel;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.List;

/** /집 [설정], /자원 */
public final class TravelCommands implements TabExecutor {

    private static final String SET = "설정";

    private final Travel travel;

    public TravelCommands(Travel travel) {
        this.travel = travel;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            Text.send(sender, Text.FAIL + "플레이어만 사용할 수 있습니다.");
        } else if (command.getName().equals("자원")) {
            travel.toResource(player);
        } else if (args.length == 0) {
            travel.toHome(player);
        } else if (args.length == 1 && args[0].equals(SET)) {
            travel.setHome(player);
        } else {
            return false;
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        return command.getName().equals("집") && args.length == 1 && SET.startsWith(args[0]) ? List.of(SET) : List.of();
    }
}

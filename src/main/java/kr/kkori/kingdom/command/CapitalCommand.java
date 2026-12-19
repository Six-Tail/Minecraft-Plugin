package kr.kkori.kingdom.command;

import kr.kkori.kingdom.Text;
import kr.kkori.kingdom.capital.Capital;
import kr.kkori.kingdom.capital.CapitalService;
import kr.kkori.kingdom.capital.Goal;
import kr.kkori.kingdom.travel.Travel;
import kr.kkori.kingdom.ui.CapitalMenu;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.stream.Stream;

/** /수도 [이동|기록] */
public final class CapitalCommand implements TabExecutor {

    private static final String GO = "이동";
    private static final String RECORD = "기록";

    private final CapitalService service;
    private final Travel travel;

    public CapitalCommand(CapitalService service, Travel travel) {
        this.service = service;
        this.travel = travel;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 1 && args[0].equals(RECORD)) {
            showRecord(sender);
        } else if (args.length > 1 || args.length == 1 && !args[0].equals(GO)) {
            return false;
        } else if (sender instanceof Player player) {
            if (args.length == 1) {
                travel.toCapital(player);
            } else {
                new CapitalMenu(player, service, travel).open();
            }
        } else {
            Text.send(sender, Text.FAIL + "플레이어만 사용할 수 있습니다. 완공 기록은 /수도 기록");
        }
        return true;
    }

    /** 완공한 건물마다 함께한 사람을 보여 준다. */
    private void showRecord(CommandSender sender) {
        Capital capital = service.capital();
        List<Goal> completed = capital.goals().stream().filter(capital::isCompleted).toList();
        if (completed.isEmpty()) {
            Text.send(sender, Text.INFO + "아직 완공한 건물이 없습니다.");
        }
        for (Goal goal : completed) {
            Text.send(sender, Text.INFO + "<#FFD76A>%s<white>  %s", goal.name(), String.join(", ", capital.donors(goal)));
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        return args.length == 1 ? Stream.of(GO, RECORD).filter(name -> name.startsWith(args[0])).toList() : List.of();
    }
}

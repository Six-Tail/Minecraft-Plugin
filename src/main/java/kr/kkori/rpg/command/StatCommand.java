package kr.kkori.rpg.command;

import kr.kkori.rpg.Text;
import kr.kkori.rpg.ui.StatMenu;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.List;

public final class StatCommand implements TabExecutor {

    private final StatMenu menu;

    public StatCommand(StatMenu menu) {
        this.menu = menu;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (sender instanceof Player player) {
            menu.open(player);
        } else {
            Text.send(sender, "<#FF6B5E>✖ <#FFC9C4>플레이어만 사용할 수 있습니다.");
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        return List.of();
    }
}

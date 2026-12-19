package kr.kkori.kingdom.command;

import kr.kkori.kingdom.Text;
import kr.kkori.kingdom.market.MarketService;
import kr.kkori.kingdom.ui.MarketMenu;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.List;

/** /시장 */
public final class MarketCommand implements TabExecutor {

    private final MarketService service;

    /** @param service Towny가 없으면 null */
    public MarketCommand(MarketService service) {
        this.service = service;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (service == null) {
            Text.send(sender, Text.FAIL + "Towny 플러그인이 없어 시장을 쓸 수 없습니다.");
        } else if (!(sender instanceof Player player)) {
            Text.send(sender, Text.FAIL + "플레이어만 사용할 수 있습니다.");
        } else if (service.gate() != null) {
            Text.send(player, Text.INFO + "<#FFD76A>%s<white> 건축을 끝내면 시장이 열립니다.  /수도", service.gate().name());
        } else {
            new MarketMenu(player, service).open();
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        return List.of();
    }
}

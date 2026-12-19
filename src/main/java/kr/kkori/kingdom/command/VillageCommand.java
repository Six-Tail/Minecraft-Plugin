package kr.kkori.kingdom.command;

import kr.kkori.kingdom.Text;
import kr.kkori.kingdom.ui.VillageListMenu;
import kr.kkori.kingdom.ui.VillageMenu;
import kr.kkori.kingdom.village.VillageService;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

/** /마을 [만들기 이름|목록] */
public final class VillageCommand implements TabExecutor {

    private static final String CREATE = "만들기";
    private static final String LIST = "목록";

    private final VillageService service;

    /** @param service Towny가 없으면 null */
    public VillageCommand(VillageService service) {
        this.service = service;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (service == null) {
            Text.send(sender, Text.FAIL + "Towny 플러그인이 없어 마을을 쓸 수 없습니다.");
        } else if (!(sender instanceof Player player)) {
            Text.send(sender, Text.FAIL + "플레이어만 사용할 수 있습니다.");
        } else if (args.length == 0) {
            VillageMenu.open(player, service);
        } else if (args.length == 1 && args[0].equals(LIST)) {
            new VillageListMenu(player, service).open();
        } else if (args.length > 1 && args[0].equals(CREATE)) {
            // Towny의 마을 이름에는 빈칸을 쓸 수 없다
            player.performCommand("town new " + String.join("_", Arrays.copyOfRange(args, 1, args.length)));
        } else {
            return false;
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        return args.length == 1 ? Stream.of(CREATE, LIST).filter(name -> name.startsWith(args[0])).toList() : List.of();
    }
}

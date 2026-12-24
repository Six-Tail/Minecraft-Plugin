package kr.kkori.rpg.book;

import kr.kkori.rpg.Text;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Stream;

/** /마법책, /귓속말, /답장, /순간이동 */
public final class BookCommand implements TabExecutor {

    private static final String ACCEPT = "수락";
    private static final String DECLINE = "거절";

    private final BookTools tools;
    private final Consumer<Player> menu;

    public BookCommand(BookTools tools, Consumer<Player> menu) {
        this.tools = tools;
        this.menu = menu;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            Text.send(sender, Text.FAIL + "플레이어만 사용할 수 있습니다.");
            return true;
        }
        switch (command.getName()) {
            case "귓속말" -> whisper(player, args);
            case "답장" -> reply(player, String.join(" ", args));
            case "순간이동" -> teleport(player, args);
            default -> menu.accept(player);
        }
        return true;
    }

    private void whisper(Player player, String[] args) {
        if (args.length == 0) {
            Text.send(player, Text.FAIL + "/귓속말 <닉네임> [할 말]");
            return;
        }
        Player target = find(player, args[0]);
        if (target != null && args.length == 1) {
            tools.dialog().open(player, target);
        } else if (target != null) {
            tools.whispers().send(player, target, String.join(" ", Arrays.copyOfRange(args, 1, args.length)));
        }
    }

    private void reply(Player player, String text) {
        UUID last = tools.whispers().lastSender(player.getUniqueId());
        Player target = last == null ? null : Bukkit.getPlayer(last);
        if (target == null) {
            Text.send(player, Text.FAIL + (last == null ? "받은 귓속말이 없습니다." : "상대가 접속을 끊었습니다."));
        } else if (text.isBlank()) {
            tools.dialog().open(player, target);
        } else {
            tools.whispers().send(player, target, text);
        }
    }

    private void teleport(Player player, String[] args) {
        if (args.length == 0) {
            Text.send(player, Text.FAIL + "/순간이동 <닉네임>");
        } else if (args[0].equals(ACCEPT) || args[0].equals(DECLINE)) {
            tools.teleports().answer(player, args.length > 1 ? args[1] : null, args[0].equals(ACCEPT));
        } else {
            Player target = find(player, args[0]);
            if (target != null) {
                tools.teleports().request(player, target);
            }
        }
    }

    private static Player find(Player player, String name) {
        Player target = Bukkit.getPlayerExact(name);
        if (target == null || !player.canSee(target)) {
            Text.send(player, Text.FAIL + "'%s' 플레이어는 접속 중이 아닙니다.", name);
            return null;
        }
        return target;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            return List.of();
        }
        Stream<String> others = Bukkit.getOnlinePlayers().stream()
                .filter(other -> !other.equals(player) && player.canSee(other)).map(Player::getName);
        Stream<String> candidates = switch (command.getName()) {
            case "귓속말" -> args.length == 1 ? others : Stream.empty();
            case "순간이동" -> args.length == 1 ? Stream.concat(Stream.of(ACCEPT, DECLINE), others)
                    : args.length == 2 && (args[0].equals(ACCEPT) || args[0].equals(DECLINE))
                    ? tools.teleports().requesters(player).stream().map(Player::getName) : Stream.empty();
            default -> Stream.empty();
        };
        String prefix = args[args.length - 1].toLowerCase(Locale.ROOT);
        return candidates.filter(text -> text.toLowerCase(Locale.ROOT).startsWith(prefix)).toList();
    }
}

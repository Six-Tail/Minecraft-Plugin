package kr.kkori.economy.command;

import kr.kkori.economy.Amounts;
import kr.kkori.economy.EconomyService;
import kr.kkori.economy.Msg;
import kr.kkori.economy.Settings;
import kr.kkori.economy.api.EconomyResult;
import kr.kkori.economy.storage.Account;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.stream.Stream;

/** /경제 - 관리자 명령어. 권한은 plugin.yml에서 검사한다. */
public final class EcoCommand implements TabExecutor {

    private static final int PAGE_SIZE = 10;
    private static final List<String> SUB_COMMANDS = List.of("give", "take", "set", "balance", "list", "reset");

    private final EconomyService economy;
    private final Settings settings;

    public EcoCommand(EconomyService economy, Settings settings) {
        this.economy = economy;
        this.settings = settings;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String sub = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "give", "take", "set" -> {
                if (args.length == 3) {
                    change(sender, sub, args[1], args[2]);
                } else {
                    Msg.send(sender, "<yellow>사용법: <white>%s", "/" + label + " " + sub + " <플레이어> <금액>");
                }
            }
            case "balance", "reset" -> {
                if (args.length != 2) {
                    Msg.send(sender, "<yellow>사용법: <white>%s", "/" + label + " " + sub + " <플레이어>");
                } else if (sub.equals("reset")) {
                    change(sender, "set", args[1], Long.toString(settings.startingBalance()));
                } else {
                    Target.find(sender, economy, args[1]).ifPresent(target -> showBalance(sender, target));
                }
            }
            case "list" -> list(sender, label, args.length > 1 ? args[1] : "1");
            default -> help(sender, label);
        }
        return true;
    }

    private void change(CommandSender sender, String action, String name, String amountText) {
        Optional<Target> found = Target.find(sender, economy, name);
        if (found.isEmpty()) {
            return;
        }
        OptionalLong parsed = Amounts.parseOrWarn(sender, amountText);
        if (parsed.isEmpty()) {
            return;
        }
        Target target = found.get();
        long amount = parsed.getAsLong();
        String reason = "관리자 " + sender.getName();
        economy.register(target.id(), target.name());
        EconomyResult result = switch (action) {
            case "give" -> economy.deposit(target.id(), amount, reason);
            case "take" -> economy.withdraw(target.id(), amount, reason);
            default -> economy.setBalance(target.id(), amount, reason);
        };
        String balance = economy.format(economy.getBalance(target.id()));
        if (!result.isSuccess()) {
            Msg.sendFailure(sender, result);
            Msg.send(sender, "<gray>%s의 현재 잔고: <yellow>%s", target.name(), balance);
            return;
        }
        String verb = switch (action) {
            case "give" -> "지급";
            case "take" -> "차감";
            default -> "설정";
        };
        String money = economy.format(amount);
        Msg.send(sender, "<green>✓ <white>%s<green>: <yellow>%s<green> %s 완료 <gray>(잔고 %s)",
                target.name(), money, verb, balance);
        target.online().filter(player -> !player.equals(sender)).ifPresent(player ->
                Msg.send(player, "<gold>[관리자] <yellow>%s<white> %s <gray>(잔고 %s)", money, verb, balance));
    }

    private void showBalance(CommandSender sender, Target target) {
        Msg.send(sender, Msg.LINE);
        Msg.send(sender, "<yellow> 플레이어: <white>%s <gray>(%s)", target.name(),
                target.online().isPresent() ? "접속 중" : "오프라인");
        Msg.send(sender, "<yellow> UUID: <gray>%s", target.id());
        Msg.send(sender, "<yellow> 잔고: <green><bold>%s", economy.format(economy.getBalance(target.id())));
        Msg.send(sender, Msg.LINE);
    }

    private void list(CommandSender sender, String label, String pageText) {
        List<Account> accounts = economy.ranking();
        if (accounts.isEmpty()) {
            Msg.send(sender, "<yellow>아직 등록된 플레이어가 없습니다.");
            return;
        }
        int pages = Math.ceilDiv(accounts.size(), PAGE_SIZE);
        int page;
        try {
            page = Math.clamp(Integer.parseInt(pageText), 1, pages);
        } catch (NumberFormatException e) {
            Msg.send(sender, "<red>올바른 페이지 번호를 입력하세요.");
            return;
        }
        Msg.send(sender, "<gold>━━━━ 💰 전체 잔고 [%s / %s] ━━━━", page, pages);
        int start = (page - 1) * PAGE_SIZE;
        for (int i = start; i < Math.min(start + PAGE_SIZE, accounts.size()); i++) {
            Account account = accounts.get(i);
            Msg.send(sender, (Bukkit.getPlayer(account.id()) != null ? "<green>●" : "<dark_gray>○")
                    + " <white>%s. <aqua>%s <gray>▶ <yellow>%s", i + 1, account.name(), economy.format(account.balance()));
        }
        if (page < pages) {
            Msg.send(sender, "<gray>다음 페이지: /%s list %s", label, page + 1);
        }
    }

    private void help(CommandSender sender, String label) {
        Msg.send(sender, "<gold>━━━━ 💰 관리자 경제 명령어 ━━━━");
        Stream.of("give <플레이어> <금액> - 지급", "take <플레이어> <금액> - 차감", "set <플레이어> <금액> - 잔고 설정",
                        "balance <플레이어> - 잔고 확인", "list [페이지] - 전체 잔고 순위", "reset <플레이어> - 시작 잔고로 초기화")
                .forEach(line -> Msg.send(sender, "<yellow>/%s <white>%s", label, line));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        return switch (args.length) {
            case 1 -> Target.complete(SUB_COMMANDS.stream(), args[0]);
            case 2 -> args[0].equalsIgnoreCase("list") ? List.of() : Target.completeKnown(economy, args[1]);
            default -> List.of();
        };
    }
}

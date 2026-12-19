package kr.kkori.kingdom.command;

import kr.kkori.kingdom.Text;
import kr.kkori.kingdom.capital.Capital.Phase;
import kr.kkori.kingdom.capital.CapitalArea;
import kr.kkori.kingdom.capital.CapitalService;
import kr.kkori.kingdom.market.Stalls;
import kr.kkori.kingdom.travel.Travel;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.stream.Stream;

/** /왕국관리 - 되돌릴 수 없는 명령은 끝에 '확인'을 붙여야 실행한다. */
public final class AdminCommand implements TabExecutor {

    private static final String FILL = "채우기";
    private static final String COMPLETE = "완공";
    private static final String PLACE = "수도위치";
    private static final String ZONE = "구역";
    private static final String STALL = "가게자리";
    private static final String REMOVE = "빼기";
    private static final String RENEW = "자원초기화";
    private static final String CONFIRM = "확인";

    private final CapitalService service;
    private final Travel travel;
    private final CapitalArea area;
    private final Stalls stalls;

    /** @param stalls 시장이 없으면 null */
    public AdminCommand(CapitalService service, Travel travel, CapitalArea area, Stalls stalls) {
        this.service = service;
        this.travel = travel;
        this.area = area;
        this.stalls = stalls;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        boolean confirmed = args.length > 1 && args[args.length - 1].equals(CONFIRM);
        int given = args.length - (confirmed ? 1 : 0);
        boolean sized = given == 2 && (args[0].equals(PLACE) || args[0].equals(ZONE)) && args[1].matches("\\d{1,2}");
        boolean removing = given == 2 && args[0].equals(STALL) && args[1].equals(REMOVE);
        if (given != 1 && !sized && !removing) {
            return false;
        }
        switch (args[0]) {
            case FILL -> fill(sender, label, confirmed);
            case COMPLETE -> complete(sender, label, confirmed);
            case PLACE -> place(sender, label, sized ? Integer.parseInt(args[1]) : area.radius(), confirmed);
            case ZONE -> zone(sender, sized ? Integer.parseInt(args[1]) : area.zoneRadius());
            case STALL -> stall(sender, removing);
            case RENEW -> renew(sender, label, confirmed);
            default -> {
                return false;
            }
        }
        return true;
    }

    private void fill(CommandSender sender, String label, boolean confirmed) {
        if (!(sender instanceof Player player)) {
            Text.send(sender, Text.FAIL + "게임 안에서만 사용할 수 있습니다.");
        } else if (service.capital().phase() != Phase.GATHERING) {
            Text.send(sender, Text.FAIL + "재료를 모으는 중이 아닙니다.");
        } else if (confirmed) {
            service.fill(player);
        } else {
            Text.send(sender, Text.INFO + "<#FFD76A>%s<white>에 모자란 재료를 모두 채웁니다. 되돌릴 수 없습니다.", service.capital().current().name());
            askToConfirm(sender, label, FILL);
        }
    }

    private void complete(CommandSender sender, String label, boolean confirmed) {
        if (service.capital().phase() != Phase.BUILDING) {
            Text.send(sender, Text.FAIL + "재료가 다 모인 뒤에 완공할 수 있습니다.");
        } else if (confirmed) {
            service.complete();
        } else {
            Text.send(sender, Text.INFO + "<#FFD76A>%s<white> 건축을 끝내고 다음 건물을 엽니다. 되돌릴 수 없습니다.", service.capital().current().name());
            askToConfirm(sender, label, COMPLETE);
        }
    }

    private void place(CommandSender sender, String label, int radius, boolean confirmed) {
        if (!(sender instanceof Player player)) {
            Text.send(sender, Text.FAIL + "게임 안에서만 사용할 수 있습니다.");
        } else if (area.isSet() && !confirmed) {
            Text.send(sender, Text.INFO + "수도를 지금 선 곳으로 옮깁니다. 지은 것은 남지만, 새 자리에 들지 않는 땅은 보호가 풀립니다.");
            askToConfirm(sender, label, PLACE + " " + radius);
        } else {
            area.establish(player, radius);
        }
    }

    private void zone(CommandSender sender, int radius) {
        if (sender instanceof Player player) {
            area.setZone(player, radius);
        } else {
            Text.send(sender, Text.FAIL + "게임 안에서만 사용할 수 있습니다.");
        }
    }

    private void stall(CommandSender sender, boolean removing) {
        if (stalls == null || !(sender instanceof Player player)) {
            Text.send(sender, Text.FAIL + (stalls == null ? "Towny 플러그인이 없어 시장을 쓸 수 없습니다." : "게임 안에서만 사용할 수 있습니다."));
        } else if (removing) {
            stalls.removeNear(player);
        } else {
            stalls.add(player);
        }
    }

    private void renew(CommandSender sender, String label, boolean confirmed) {
        if (travel.resource() == null) {
            Text.send(sender, Text.FAIL + "자원 월드를 꺼 두었습니다.");
        } else if (!confirmed) {
            Text.send(sender, Text.INFO + "자원 월드를 지우고 새로 만듭니다. 안에 지은 것과 상자는 모두 사라집니다.");
            askToConfirm(sender, label, RENEW);
        } else if (!travel.resource().renew()) {
            Text.send(sender, Text.FAIL + "새로 만들지 못했습니다. 자원 월드에 사람이 없을 때 다시 해 보세요.");
        }
    }

    private static void askToConfirm(CommandSender sender, String label, String action) {
        Text.send(sender, Text.INFO + "계속하려면 <#FFD76A>/%s %s %s", label, action, CONFIRM);
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 2 && args[0].equals(STALL)) {
            return List.of(REMOVE);
        }
        return args.length == 1 ? Stream.of(PLACE, ZONE, FILL, COMPLETE, STALL, RENEW).filter(name -> name.startsWith(args[0])).toList() : List.of();
    }
}

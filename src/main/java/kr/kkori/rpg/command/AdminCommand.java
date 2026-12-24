package kr.kkori.rpg.command;

import kr.kkori.rpg.Growth;
import kr.kkori.rpg.Text;
import kr.kkori.rpg.gear.GearDrops;
import kr.kkori.rpg.gear.Rarity;
import kr.kkori.rpg.gear.WeaponKind;
import kr.kkori.rpg.profile.Field;
import kr.kkori.rpg.reset.ResetScroll;
import kr.kkori.rpg.reset.ScrollKind;
import kr.kkori.rpg.skill.SkillBook;
import kr.kkori.rpg.training.TrainingBots;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/** /rpg - 관리자 명령어. 권한은 plugin.yml에서 검사하며 접속 중인 플레이어만 대상이다. */
public final class AdminCommand implements TabExecutor {

    private static final String REMOVE = "제거";

    private final Growth growth;
    private final GearDrops gear;
    private final SkillBook skills;
    private final TrainingBots bots;
    private final Map<ScrollKind, ResetScroll> scrolls;

    public AdminCommand(Growth growth, GearDrops gear, SkillBook skills, TrainingBots bots,
                        Map<ScrollKind, ResetScroll> scrolls) {
        this.growth = growth;
        this.gear = gear;
        this.skills = skills;
        this.bots = bots;
        this.scrolls = scrolls;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String sub = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        if (sub.equals("cooldown") && args.length == 1 && sender instanceof Player player) {
            clearCooldowns(sender, player);
            return true;
        }
        if (sub.equals("bot") && args.length <= 2) {
            bot(sender, args.length == 2 ? args[1] : "1");
            return true;
        }
        int expected = switch (sub) {
            case "level", "exp", "gear" -> 3;
            case "field", "fieldexp" -> 4;
            case "reset", "cooldown" -> 2;
            default -> -1;
        };
        boolean weapon = sub.equals("gear") && args.length == 4;
        boolean scroll = sub.equals("scroll") && (args.length == 3 || args.length == 4);
        if (args.length != expected && !weapon && !scroll) {
            help(sender, label);
            return true;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            Text.send(sender, Text.FAIL + "'%s' 플레이어는 접속 중이 아닙니다.", args[1]);
        } else if (sub.equals("reset")) {
            growth.resetPoints(target);
            Text.send(sender, Text.OK + "%s님의 스탯과 특성을 초기화하고 포인트를 돌려줬습니다.", target.getName());
        } else if (sub.equals("cooldown")) {
            clearCooldowns(sender, target);
        } else if (scroll) {
            giveScroll(sender, target, args[2], args.length == 4 ? args[3] : "1");
        } else if (sub.equals("gear")) {
            giveGear(sender, target, args[2], weapon ? args[3] : null);
        } else {
            change(sender, target, sub, args);
        }
        return true;
    }

    private void clearCooldowns(CommandSender sender, Player target) {
        skills.clearCooldowns(target);
        Text.send(sender, Text.OK + "%s님의 스킬 대기시간을 초기화했습니다.", target.getName());
    }

    private void bot(CommandSender sender, String text) {
        if (text.equals(REMOVE)) {
            Text.send(sender, Text.OK + "훈련용 봇 %s명을 없앴습니다.", bots.removeAll());
            return;
        }
        int count = positive(text);
        if (count == 0 || count > TrainingBots.MAX_AT_ONCE) {
            Text.send(sender, Text.FAIL + "1~%s 사이의 숫자나 '%s'를 입력하세요.", TrainingBots.MAX_AT_ONCE, REMOVE);
        } else if (!(sender instanceof Player player)) {
            Text.send(sender, Text.FAIL + "게임 안에서만 소환할 수 있습니다.");
        } else {
            int summoned = bots.summon(player, count);
            if (summoned == 0) {
                Text.send(sender, Text.FAIL + "봇이 너무 많습니다. /rpg bot %s로 먼저 없애 주세요.", REMOVE);
            } else {
                Text.send(sender, Text.OK + "훈련용 봇 %s명을 소환했습니다.", summoned);
            }
        }
    }

    private void giveGear(CommandSender sender, Player target, String name, String weapon) {
        Optional<Rarity> rarity = Rarity.find(name).filter(gear::canCreate);
        if (rarity.isEmpty()) {
            Text.send(sender, Text.FAIL + "등급은 %s 중에서 고르세요.", String.join(", ", rarities()));
            return;
        }
        Optional<WeaponKind> kind = weapon == null ? Optional.empty() : WeaponKind.find(weapon);
        if (weapon != null && kind.isEmpty()) {
            Text.send(sender, Text.FAIL + "무기는 %s 중에서 고르세요.", String.join(", ", weapons()));
            return;
        }
        if (rarity.get() == Rarity.MYTHIC && kind.isEmpty()) {
            Text.send(sender, Text.FAIL + "신화 등급은 무기(%s)까지 입력하세요.",
                    String.join(", ", WeaponKind.mythic().stream().map(WeaponKind::shortName).toList()));
            return;
        }
        ItemStack item = kind.isPresent() ? gear.create(rarity.get(), kind.get()) : gear.create(rarity.get());
        if (item == null) {
            Text.send(sender, Text.FAIL + "%s 등급에는 없는 무기입니다.", rarity.get().label());
            return;
        }
        give(target, item);
        Text.send(sender, Text.OK + "%s님에게 <" + rarity.get().color() + ">%s<white> 장비를 지급했습니다.",
                target.getName(), rarity.get().label());
    }

    private void giveScroll(CommandSender sender, Player target, String name, String text) {
        Optional<ScrollKind> kind = ScrollKind.find(name);
        if (kind.isEmpty()) {
            Text.send(sender, Text.FAIL + "두루마리는 %s 중에서 고르세요.", String.join(", ", scrollNames()));
            return;
        }
        int count = positive(text);
        if (count == 0 || count > 16) {
            Text.send(sender, Text.FAIL + "1~16 사이의 숫자를 입력하세요.");
            return;
        }
        give(target, scrolls.get(kind.get()).create(count));
        Text.send(sender, Text.OK + "%s님에게 %s %s장을 지급했습니다.", target.getName(), kind.get().label(), count);
    }

    private static List<String> scrollNames() {
        return Arrays.stream(ScrollKind.values()).map(ScrollKind::target).toList();
    }

    private static void give(Player target, ItemStack item) {
        target.getInventory().addItem(item).values()
                .forEach(left -> target.getWorld().dropItem(target.getLocation(), left));
    }

    private static List<String> weapons() {
        return Arrays.stream(WeaponKind.values()).map(WeaponKind::shortName).toList();
    }

    private List<String> rarities() {
        return Arrays.stream(Rarity.values()).filter(gear::canCreate).map(Rarity::label).toList();
    }

    private void change(CommandSender sender, Player target, String sub, String[] args) {
        int value = positive(args[args.length - 1]);
        if (value == 0) {
            Text.send(sender, Text.FAIL + "1 이상의 숫자를 입력하세요.");
            return;
        }
        String number = "%,d".formatted(value);
        if (sub.equals("level")) {
            int level = growth.setLevel(target, value).overall().level();
            Text.send(sender, Text.OK + "%s님의 종합 레벨을 <#FFD76A>%s<white>(으)로 설정했습니다.", target.getName(), level);
            return;
        }
        if (sub.equals("exp")) {
            growth.addOverallExp(target, value);
            Text.send(sender, Text.OK + "%s님에게 종합 경험치 <#FFB347>%s<white>을 지급했습니다.", target.getName(), number);
            return;
        }
        Optional<Field> found = Field.find(args[2]);
        if (found.isEmpty()) {
            Text.send(sender, Text.FAIL + "분야는 %s 중에서 고르세요.", String.join(", ", MenuCommands.labels()));
            return;
        }
        Field field = found.get();
        if (sub.equals("field")) {
            int level = growth.setFieldLevel(target, field, value).field(field).level();
            Text.send(sender, Text.OK + "%s님의 %s 레벨을 <#FFD76A>%s<white>(으)로 설정했습니다.",
                    target.getName(), field.label(), level);
        } else {
            growth.addExp(target, field, value, "");
            Text.send(sender, Text.OK + "%s님에게 %s 경험치 <#FFB347>%s<white>을 지급했습니다.",
                    target.getName(), field.label(), number);
        }
    }

    /** 1 이상의 정수가 아니면 0 */
    private static int positive(String text) {
        try {
            return Math.max(0, Integer.parseInt(text));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private void help(CommandSender sender, String label) {
        Text.send(sender, "<#FFD76A>● <white>RPG 관리자 명령어");
        Stream.of("level <플레이어> <레벨> - 종합 레벨 설정", "exp <플레이어> <경험치> - 종합 경험치 지급",
                        "field <플레이어> <분야> <레벨> - 분야 레벨 설정",
                        "fieldexp <플레이어> <분야> <경험치> - 분야 경험치 지급",
                        "gear <플레이어> <등급> [무기] - 장비 지급",
                        "scroll <플레이어> <스탯|특성> [개수] - 초기화 두루마리 지급",
                        "cooldown [플레이어] - 스킬 대기시간 초기화",
                        "bot [마릿수|제거] - 훈련용 봇 소환과 제거",
                        "reset <플레이어> - 스탯과 특성 초기화")
                .forEach(line -> Text.send(sender, "  <#FFD76A>/%s <white>%s", label, line));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        Stream<String> candidates = switch (args.length) {
            case 1 -> Stream.of("level", "exp", "field", "fieldexp", "gear", "scroll", "cooldown", "bot", "reset");
            case 2 -> args[0].equals("bot") ? Stream.of(REMOVE, "1", "3", "5") : Bukkit.getOnlinePlayers().stream().map(Player::getName);
            case 3 -> args[0].startsWith("field") ? MenuCommands.labels().stream()
                    : args[0].equals("gear") ? rarities().stream() : args[0].equals("scroll") ? scrollNames().stream() : Stream.empty();
            case 4 -> args[0].equals("gear") ? weapons().stream() : Stream.empty();
            default -> Stream.empty();
        };
        String prefix = args[args.length - 1].toLowerCase(Locale.ROOT);
        return candidates.filter(text -> text.toLowerCase(Locale.ROOT).startsWith(prefix)).toList();
    }
}

package kr.kkori.rpg.command;

import kr.kkori.rpg.Text;
import kr.kkori.rpg.gear.Smith;
import kr.kkori.rpg.indicator.DamageSkins;
import kr.kkori.rpg.profile.Field;
import kr.kkori.rpg.skill.Cinema;
import kr.kkori.rpg.skill.SkillBook;
import kr.kkori.rpg.ui.EnhanceMenu;
import kr.kkori.rpg.ui.MenuContext;
import kr.kkori.rpg.ui.SkillMenu;
import kr.kkori.rpg.ui.SkinMenu;
import kr.kkori.rpg.ui.StatMenu;
import kr.kkori.rpg.ui.TalentMenu;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/** /스탯, /특성 [분야], /데미지스킨, /강화, /스킬 [연출] */
public final class MenuCommands implements TabExecutor {

    private static final String CINEMA = "연출";

    private final MenuContext context;
    private final DamageSkins skins;
    private final Smith smith;
    private final SkillBook skillBook;
    private final Cinema cinema;

    public MenuCommands(MenuContext context, DamageSkins skins, Smith smith, SkillBook skillBook, Cinema cinema) {
        this.context = context;
        this.skins = skins;
        this.smith = smith;
        this.skillBook = skillBook;
        this.cinema = cinema;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            Text.send(sender, Text.FAIL + "플레이어만 사용할 수 있습니다.");
            return true;
        }
        if (command.getName().equals("데미지스킨")) {
            new SkinMenu(player, context, skins).open();
            return true;
        }
        if (command.getName().equals("강화")) {
            new EnhanceMenu(player, context, smith).open();
            return true;
        }
        if (command.getName().equals("스킬") && args.length == 1 && args[0].equals(CINEMA)) {
            Text.send(player, Text.OK + (cinema.toggle(player) ? "궁극기를 3인칭 시네마틱으로 보여 줍니다."
                    : "궁극기를 1인칭으로 보여 줍니다. 다시 켜려면 /스킬 연출"));
            return true;
        }
        if (command.getName().equals("스킬")) {
            new SkillMenu(player, context, skillBook, false).open();
            return true;
        }
        if (command.getName().equals("스탯") || args.length == 0) {
            new StatMenu(player, context).open();
            return true;
        }
        Optional<Field> field = Field.find(args[0]);
        if (field.isPresent()) {
            new TalentMenu(player, context, field.get()).open();
        } else {
            Text.send(player, Text.FAIL + "분야는 %s 중에서 고르세요.", String.join(", ", labels()));
        }
        return true;
    }

    static List<String> labels() {
        return Arrays.stream(Field.values()).map(Field::label).toList();
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        List<String> candidates = args.length != 1 ? List.of() : switch (command.getName()) {
            case "특성" -> labels();
            case "스킬" -> List.of(CINEMA);
            default -> List.of();
        };
        return candidates.stream().filter(name -> name.startsWith(args[0])).toList();
    }
}

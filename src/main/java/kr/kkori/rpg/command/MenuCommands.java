package kr.kkori.rpg.command;

import kr.kkori.rpg.Text;
import kr.kkori.rpg.gear.Smith;
import kr.kkori.rpg.indicator.DamageSkins;
import kr.kkori.rpg.profile.Field;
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

/** /스탯, /특성 [분야], /데미지스킨, /강화, /스킬 */
public final class MenuCommands implements TabExecutor {

    private final MenuContext context;
    private final DamageSkins skins;
    private final Smith smith;
    private final SkillBook skillBook;

    public MenuCommands(MenuContext context, DamageSkins skins, Smith smith, SkillBook skillBook) {
        this.context = context;
        this.skins = skins;
        this.smith = smith;
        this.skillBook = skillBook;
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
        return command.getName().equals("특성") && args.length == 1
                ? labels().stream().filter(name -> name.startsWith(args[0])).toList() : List.of();
    }
}

package kr.kkori.rpg.book;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import kr.kkori.rpg.Text;
import kr.kkori.rpg.book.Whispers.Message;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.event.ClickCallback;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;

/** 나눈 말을 보면서 답장을 쓰는 창 */
@SuppressWarnings("UnstableApiUsage") // 대화상자 API가 아직 실험 단계
public final class WhisperDialog {

    private static final String INPUT = "text";
    private static final int WIDTH = 300;

    private final Plugin plugin;
    private final Whispers whispers;

    public WhisperDialog(Plugin plugin, Whispers whispers) {
        this.plugin = plugin;
        this.whispers = whispers;
    }

    public void open(Player player, Player other) {
        player.playSound(player.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, 0.8f, 1.1f);
        open(player, other.getUniqueId(), other.getName(), "");
    }

    /** @param typed 입력칸에 미리 넣어 둘 말 */
    private void open(Player player, UUID other, String name, String typed) {
        Component send = Text.of("<#C9A6FF>보내기");
        player.showDialog(Dialog.create(factory -> factory.empty()
                .base(DialogBase.builder(Text.of("%s님과의 귓속말", name))
                        .pause(false)
                        .afterAction(DialogBase.DialogAfterAction.CLOSE)
                        .body(List.of(DialogBody.plainMessage(lines(whispers.read(player.getUniqueId(), other), name), WIDTH)))
                        .inputs(List.of(DialogInput.text(INPUT, Component.empty()).labelVisible(false).width(WIDTH)
                                .maxLength(Whispers.MAX_LENGTH).initial(typed).build()))
                        .build())
                .type(DialogType.multiAction(List.of(
                                button(send, view -> submit(player, other, name, typed(view))),
                                button(Component.text("새로 고침"), view -> open(player, other, name, typed(view)))),
                        ActionButton.builder(Component.text("닫기")).width(100).build(), 2))));
    }

    private static String typed(DialogResponseView view) {
        return Objects.requireNonNullElse(view.getText(INPUT), "");
    }

    private ActionButton button(Component label, Consumer<DialogResponseView> action) {
        return ActionButton.builder(label).width(145).action(DialogAction.customClick(
                (view, audience) -> plugin.getServer().getScheduler().runTask(plugin, () -> action.accept(view)),
                ClickCallback.Options.builder().uses(1).lifetime(Duration.ofMinutes(30)).build())).build();
    }

    private void submit(Player player, UUID other, String name, String typed) {
        Player target = plugin.getServer().getPlayer(other);
        if (!player.isOnline()) {
            return;
        }
        if (target == null) {
            Text.send(player, Text.FAIL + "%s님이 접속을 끊었습니다.", name);
        } else if (typed.isBlank() || whispers.send(player, target, typed)) { // 빈칸으로 누르면 창만 다시 보여 준다
            open(player, other, name, "");
        }
    }

    private static Component lines(List<Message> messages, String name) {
        if (messages.isEmpty()) {
            return Text.of("<#8A8A99>아직 나눈 말이 없습니다.");
        }
        return Component.join(JoinConfiguration.newlines(), messages.stream().map(message -> message.mine()
                ? Text.of("<#8A8A99>나<white>  %s", message.text())
                : Text.of("<#FFD76A>%s<white>  %s", name, message.text())).toList());
    }
}

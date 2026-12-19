package kr.kkori.kingdom.ui;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import kr.kkori.kingdom.Text;
import kr.kkori.kingdom.village.Towns.Town;
import kr.kkori.kingdom.village.VillageService;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;

/** 마을이 없는 플레이어의 /마을 창. 새로 만들거나 초대받은 마을에 들어간다. */
final class StartMenu extends Menu {

    private static final int CREATE_SLOT = 11;
    private static final int LIST_SLOT = 15;
    private static final int MAX_NAME = 20;

    private final VillageService service;
    private List<String> invitations = List.of();

    StartMenu(Player player, VillageService service) {
        super(player, Component.text("마을"));
        this.service = service;
    }

    @Override
    protected void render() {
        set(CREATE_SLOT, item(Material.CAMPFIRE, Text.item("<#FFD76A>마을 만들기"), List.of(
                Text.item("<#8A8A99>지금 서 있는 곳이 마을의 중심이 됩니다."),
                Text.item("<#8A8A99>3~5명이 함께 사는 것을 권합니다."))));
        set(LIST_SLOT, item(Material.FILLED_MAP, Text.item("<#FFD76A>모든 마을"), List.of(
                Text.item("<#8A8A99>들어가고 싶은 마을의 촌장에게"), Text.item("<#8A8A99>초대해 달라고 해 보세요."))));
        invitations = service.towns().invitations(player).stream().limit(NeedList.SIZE).toList();
        for (int i = 0; i < invitations.size(); i++) {
            set(NeedList.slot(i, invitations.size()), item(Material.PAPER, Text.item("<#FFD76A>%s<white>의 초대", Town.title(invitations.get(i))),
                    List.of(Text.item("<#FFD76A>클릭 <#8A8A99>이 마을에 들어가기"))));
        }
    }

    @Override
    protected void click(int slot, boolean shift) {
        int invitation = NeedList.index(slot, invitations.size());
        if (invitation >= 0) {
            run("invite accept " + invitations.get(invitation));
        } else if (slot == CREATE_SLOT) {
            player.closeInventory();
            player.showDialog(nameDialog());
        } else if (slot == LIST_SLOT) {
            new VillageListMenu(player, service).open();
        }
    }

    private static Dialog nameDialog() {
        return Dialog.create(factory -> factory.empty()
                .base(DialogBase.builder(Component.text("마을 만들기"))
                        .body(List.of(DialogBody.plainMessage(Component.text("지금 서 있는 곳이 마을의 중심이 됩니다."))))
                        .inputs(List.of(DialogInput.text("name", Component.text("마을 이름")).maxLength(MAX_NAME).build()))
                        .build())
                .type(DialogType.confirmation(
                        ActionButton.builder(Component.text("만들기")).action(DialogAction.commandTemplate("마을 만들기 $(name)")).build(),
                        ActionButton.builder(Component.text("취소")).build())));
    }
}

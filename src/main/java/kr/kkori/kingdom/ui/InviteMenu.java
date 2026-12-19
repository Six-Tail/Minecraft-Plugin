package kr.kkori.kingdom.ui;

import kr.kkori.kingdom.Text;
import kr.kkori.kingdom.village.VillageService;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.Comparator;
import java.util.List;

/** 접속 중인 사람 가운데 마을이 없는 사람을 골라 초대한다. */
final class InviteMenu extends Menu {

    private static final int MAX = 45;
    private static final int BACK_SLOT = 49;

    private final VillageService service;
    private List<String> names = List.of();

    InviteMenu(Player player, VillageService service) {
        super(player, Component.text("초대할 친구"));
        this.service = service;
    }

    @Override
    protected void render() {
        List<? extends Player> players = Bukkit.getOnlinePlayers().stream().filter(other -> service.towns().of(other) == null)
                .filter(player::canSee).sorted(Comparator.comparing(Player::getName, String.CASE_INSENSITIVE_ORDER)).limit(MAX).toList();
        names = players.stream().map(Player::getName).toList();
        for (int i = 0; i < players.size(); i++) {
            Player other = players.get(i);
            ItemStack head = item(Material.PLAYER_HEAD, Text.item("<white>%s", other.getName()), List.of(Text.item("<#FFD76A>클릭 <#8A8A99>초대하기")));
            head.editMeta(SkullMeta.class, meta -> meta.setPlayerProfile(other.getPlayerProfile()));
            set(i, head);
        }
        if (players.isEmpty()) {
            set(22, item(Material.BARRIER, Text.item("<#FFC9C4>초대할 사람이 없습니다"), List.of(
                    Text.item("<#8A8A99>접속 중이고 마을이 없는 사람만 보입니다."))));
        }
        set(BACK_SLOT, item(Material.ARROW, Text.item("<white>돌아가기"), List.of()));
    }

    @Override
    protected void click(int slot, boolean shift) {
        if (slot == BACK_SLOT) {
            VillageMenu.open(player, service);
        } else if (slot < names.size()) {
            run("town invite " + names.get(slot));
        }
    }
}

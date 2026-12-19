package kr.kkori.kingdom.ui;

import kr.kkori.kingdom.Text;
import kr.kkori.kingdom.village.Stage;
import kr.kkori.kingdom.village.Towns.Town;
import kr.kkori.kingdom.village.VillageService;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/** 왕국의 모든 마을. 순위 없이 이름순으로 보여 준다. */
public final class VillageListMenu extends Menu {

    private static final int MAX = 45;
    private static final int BACK_SLOT = 49;

    private final VillageService service;
    private List<Town> towns = List.of();

    public VillageListMenu(Player player, VillageService service) {
        super(player, Component.text("모든 마을"));
        this.service = service;
    }

    @Override
    protected void render() {
        towns = service.towns().all().stream().limit(MAX).toList();
        for (int i = 0; i < towns.size(); i++) {
            Town town = towns.get(i);
            Stage stage = service.villages().stage(town.id());
            List<Component> lore = new ArrayList<>();
            lore.add(Text.item("<#8A8A99>단계  <white>%s", stage.name()));
            lore.add(Text.item("<#8A8A99>촌장  <white>%s", town.mayor()));
            lore.add(Text.item("<#8A8A99>주민 %s명", town.size()));
            lore.addAll(nameLines(town.residents()));
            lore.add(Component.empty());
            lore.add(Text.item("<#FFD76A>클릭 <#8A8A99>놀러 가기"));
            set(i, item(stage.icon(), Text.item("<#FFD76A>%s", town.title()), lore));
        }
        if (towns.isEmpty()) {
            set(22, item(Material.BARRIER, Text.item("<#FFC9C4>아직 마을이 없습니다"), List.of()));
        }
        set(BACK_SLOT, item(Material.ARROW, Text.item("<white>돌아가기"), List.of()));
    }

    @Override
    protected void click(int slot, boolean shift) {
        if (slot == BACK_SLOT) {
            VillageMenu.open(player, service);
        } else if (slot < towns.size()) {
            run("town spawn " + towns.get(slot).name());
        }
    }
}

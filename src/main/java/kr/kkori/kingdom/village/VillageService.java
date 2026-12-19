package kr.kkori.kingdom.village;

import kr.kkori.kingdom.Festival;
import kr.kkori.kingdom.SaveFile;
import kr.kkori.kingdom.Text;
import kr.kkori.kingdom.need.Hand;
import kr.kkori.kingdom.need.Need;
import kr.kkori.kingdom.village.Towns.Town;
import net.kyori.adventure.title.Title;
import net.kyori.adventure.util.Ticks;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.util.UUID;
import java.util.function.Consumer;

/** 주민이 낸 재료로 마을을 키우고, 자란 만큼 땅을 넓혀 준다. */
public final class VillageService {

    private final Villages villages;
    private final Towns towns;
    private final SaveFile file;
    private final Festival festival;
    private final Runnable onChange;
    private Consumer<UUID> onDelete = town -> { };

    /** @param onChange 진행 상황이나 주민이 바뀔 때마다 부른다 */
    public VillageService(Villages villages, Towns towns, SaveFile file, Festival festival, Runnable onChange) {
        this.villages = villages;
        this.towns = towns;
        this.file = file;
        this.festival = festival;
        this.onChange = onChange;
    }

    /** 마을이 사라지면 알려 준다. */
    public void whenDeleted(Consumer<UUID> action) {
        onDelete = action;
    }

    public Villages villages() {
        return villages;
    }

    public Towns towns() {
        return towns;
    }

    /** 설정에서 단계의 땅을 바꿨을 수 있으므로 켤 때 모두 다시 맞춘다. */
    public void syncClaims() {
        towns.all().forEach(town -> syncClaims(town.id()));
    }

    private void syncClaims(UUID town) {
        towns.setClaims(town, villages.stage(town).claims());
    }

    /**
     * 보관함의 재료를 마을에 낸다. 다 모이면 바로 다음 단계로 자란다.
     *
     * @param limit 한 번에 낼 최대 개수
     * @return 낸 개수
     */
    public int donate(Player player, Need need, int limit) {
        Town town = towns.of(player);
        if (town == null) {
            return 0;
        }
        int given = Hand.give(player, need, limit, (item, amount) -> villages.donate(town.id(), need, amount, town.size()));
        if (given > 0) {
            player.sendActionBar(Text.of("<#FFD76A>%s <white>%s개를 %s에 냈습니다.", need.label(), Text.number(given), town.title()));
            file.changed();
            if (!growIfReady(town)) {
                onChange.run();
            }
        }
        return given;
    }

    /** 주민이 줄어 필요한 양이 적어지면 더 내지 않아도 자랄 수 있다. @return 자랐으면 true */
    public boolean growIfReady(Town town) {
        Stage stage = villages.grow(town.id(), town.size());
        if (stage == null) {
            return false;
        }
        syncClaims(town.id());
        Text.broadcast(Text.OK + "<#FFD76A>%s<white> 성장! 이제 <#FFD76A>%s<white> 단계입니다.", town.title(), stage.name());
        Title title = Title.title(Text.of("<gradient:#8FE58A:#FFD76A>%s", stage.name()),
                Text.of("<white>땅을 %s청크까지 가질 수 있습니다", stage.claims()),
                Title.Times.times(Ticks.duration(10), Ticks.duration(60), Ticks.duration(20)));
        towns.online(town.id()).forEach(player -> {
            player.showTitle(title);
            player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.8f, 1.2f);
        });
        festival.cheer(() -> towns.online(town.id()));
        file.changed();
        onChange.run();
        return true;
    }

    void created(UUID town) {
        syncClaims(town);
    }

    void deleted(UUID town) {
        villages.forget(town);
        onDelete.accept(town);
        file.changed();
        onChange.run();
    }

    void refresh() {
        onChange.run();
    }
}

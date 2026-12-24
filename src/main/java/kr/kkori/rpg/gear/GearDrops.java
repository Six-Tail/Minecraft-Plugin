package kr.kkori.rpg.gear;

import kr.kkori.rpg.Chance;
import kr.kkori.rpg.Text;
import kr.kkori.rpg.combat.Rewards;
import kr.kkori.rpg.gear.GearSettings.Base;
import kr.kkori.rpg.gear.GearSettings.DropTable;
import kr.kkori.rpg.gear.GearSettings.MythicDrop;
import kr.kkori.rpg.gear.GearSettings.RaritySettings;
import kr.kkori.rpg.party.Parties;
import org.bukkit.Sound;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** 몬스터가 떨어뜨리는 등급 장비 */
public final class GearDrops implements Listener {

    private final GearItems items;
    private final GearSettings settings;
    private final Rewards rewards;
    private final Chance chance;
    private final Parties parties;

    public GearDrops(GearItems items, GearSettings settings, Rewards rewards, Chance chance, Parties parties) {
        this.items = items;
        this.settings = settings;
        this.rewards = rewards;
        this.chance = chance;
        this.parties = parties;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onKill(EntityDeathEvent event) {
        Player killer = event.getEntity().getKiller();
        if (killer == null || !(event.getEntity() instanceof Enemy)) {
            return;
        }
        dropMythic(killer, event);
        DropTable table = settings.table(event.getEntityType());
        Map<Rarity, Double> weights = new EnumMap<>(table.weights());
        weights.keySet().removeIf(rarity -> settings.rarity(rarity).materials().isEmpty());
        if (weights.isEmpty() || !chance.roll(table.chance() * rewards.gearMultiplier(event.getEntity()))) {
            return;
        }
        Rarity rarity = chance.pick(weights);
        ItemStack item = create(rarity);
        if (table.boss()) { // 엔더 드래곤처럼 공중에서 죽으면 잃어버릴 수 있다
            killer.getWorld().dropItem(killer.getLocation(), item);
        } else {
            event.getDrops().add(item);
        }
        killer.sendMessage(Text.of("<" + rarity.color() + ">◆ %s 장비 발견!  ", rarity.label()).append(item.displayName()));
        parties.mates(killer).forEach(mate -> mate.sendMessage(Text.of("<" + rarity.color() + ">◆ <white>%s님이 <"
                + rarity.color() + ">%s 장비<white>를 발견했습니다.  ", killer.getName(), rarity.label()).append(item.displayName())));
        if (rarity.compareTo(Rarity.RARE) >= 0) {
            killer.playSound(killer.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 1.2f);
            killer.playSound(killer.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.5f, 1.6f);
        }
    }

    private void dropMythic(Player killer, EntityDeathEvent event) {
        MythicDrop drop = settings.mythicDrop(event.getEntityType());
        if (drop == null || !chance.roll(drop.chance() * rewards.multiplier(event.getEntity()))) {
            return;
        }
        ItemStack item = create(Rarity.MYTHIC, drop.kind());
        killer.getWorld().dropItem(killer.getLocation(), item, dropped -> {
            dropped.setGlowing(true);
            dropped.setInvulnerable(true); // 용암이나 폭발에 사라지지 않게 한다
        });
        killer.getServer().broadcast(Text.of("<" + Rarity.MYTHIC.color() + ">★ <white>%s<"
                + Rarity.MYTHIC.color() + ">님이 신화 무기를 얻었습니다!  ", killer.getName()).append(item.displayName()));
        killer.getWorld().playSound(killer.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
    }

    /** 무작위 장비를 만든다. 드롭되는 아이템이 정해져 있지 않은 등급(일반)은 만들 수 없다. */
    public ItemStack create(Rarity rarity) {
        return create(rarity, settings.rarity(rarity).materials());
    }

    /** 정해진 종류의 무기를 만든다. 그 등급에서 나오지 않는 종류면 null */
    public ItemStack create(Rarity rarity, WeaponKind kind) {
        if (rarity == Rarity.MYTHIC || kind.isMythic()) {
            return rarity == Rarity.MYTHIC && kind.isMythic()
                    ? items.createMythic(kind, options(rarity, GearType.WEAPON)) : null;
        }
        List<Base> bases = settings.rarity(rarity).materials().stream()
                .filter(base -> (base.kind() == null ? WeaponKind.ofVanilla(base.material()) : base.kind()) == kind).toList();
        return bases.isEmpty() ? null : create(rarity, bases);
    }

    private ItemStack create(Rarity rarity, List<Base> bases) {
        Base base = bases.get(chance.below(bases.size()));
        ItemStack item = new ItemStack(base.material());
        items.write(item, new Gear(rarity, 0, options(rarity, GearType.of(item))),
                base.kind() == null ? items.kind(item) : base.kind());
        return item;
    }

    private Map<GearStat, Double> options(Rarity rarity, GearType type) {
        RaritySettings tier = settings.rarity(rarity);
        List<GearStat> candidates = new ArrayList<>(GearStat.of(type));
        Map<GearStat, Double> options = new EnumMap<>(GearStat.class);
        while (options.size() < tier.options() && !candidates.isEmpty()) {
            GearStat stat = candidates.remove(chance.below(candidates.size()));
            // 같은 등급이라도 최대치의 70~100% 사이에서 달라진다
            double value = settings.maxOption(stat) * tier.power() / 100 * chance.between(0.7, 1);
            options.put(stat, Math.max(0.1, Math.round(value * 10) / 10.0));
        }
        return options;
    }

    public boolean canCreate(Rarity rarity) {
        return rarity == Rarity.MYTHIC || !settings.rarity(rarity).materials().isEmpty();
    }
}

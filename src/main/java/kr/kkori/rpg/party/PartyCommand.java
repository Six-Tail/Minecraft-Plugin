package kr.kkori.rpg.party;

import kr.kkori.rpg.Text;
import kr.kkori.rpg.profile.ProfileService;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

/** /파티 [초대|수락|거절|나가기|추방|위임|해산], /파티채팅 */
public final class PartyCommand implements TabExecutor {

    static final String PREFIX = "<#7FD4FF>[파티] <white>";

    private final Parties parties;
    private final ProfileService profiles;

    public PartyCommand(Parties parties, ProfileService profiles) {
        this.parties = parties;
        this.profiles = profiles;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            Text.send(sender, Text.FAIL + "플레이어만 사용할 수 있습니다.");
            return true;
        }
        if (command.getName().equals("파티채팅")) {
            chat(player, String.join(" ", args));
            return true;
        }
        String name = args.length > 1 ? args[1] : null;
        switch (args.length == 0 ? "" : args[0]) {
            case "초대" -> invite(player, name);
            case "수락" -> answer(player, name, true);
            case "거절" -> answer(player, name, false);
            case "나가기" -> leave(player);
            case "추방" -> kick(player, name);
            case "위임" -> promote(player, name);
            case "해산" -> disband(player);
            default -> status(player);
        }
        return true;
    }

    private void invite(Player player, String name) {
        Player target = name == null ? null : Bukkit.getPlayerExact(name);
        if (target == null || !player.canSee(target)) {
            Text.send(player, Text.FAIL + (name == null ? "초대할 플레이어를 입력하세요. /파티 초대 <닉네임>"
                    : "'%s' 플레이어는 접속 중이 아닙니다."), Objects.requireNonNullElse(name, ""));
            return;
        }
        if (target.equals(player)) {
            Text.send(player, Text.FAIL + "자신은 초대할 수 없습니다.");
            return;
        }
        switch (parties.invite(player.getUniqueId(), target.getUniqueId())) {
            case NOT_LEADER -> Text.send(player, Text.FAIL + "파티장만 초대할 수 있습니다.");
            case HAS_PARTY -> Text.send(player, Text.FAIL + "%s님은 이미 파티가 있습니다.", target.getName());
            case FULL -> Text.send(player, Text.FAIL + "파티는 %s명까지입니다.", parties.settings().maxSize());
            case SENT -> {
                Text.send(player, Text.OK + "%s님을 파티에 초대했습니다.", target.getName());
                Text.send(target, PREFIX + "<#FFD76A>%1$s<white>님이 파티에 초대했습니다.  "
                                + button("#6BE585", "수락 %1$s", "수락") + " " + button("#FF6B5E", "거절 %1$s", "거절")
                                + " <#8A8A99>(%2$s초)", player.getName(), parties.settings().inviteSeconds());
                target.playSound(target.getLocation(), Sound.BLOCK_NOTE_BLOCK_BELL, 0.7f, 1.4f);
            }
        }
    }

    /** @param name 초대한 사람. 받은 초대가 하나뿐이면 생략할 수 있다. */
    private void answer(Player player, String name, boolean accept) {
        List<Player> inviters = parties.inviters(player.getUniqueId()).stream().map(Bukkit::getPlayer).filter(Objects::nonNull)
                .filter(inviter -> name == null || inviter.getName().equalsIgnoreCase(name)).toList();
        if (inviters.size() != 1) {
            Text.send(player, Text.FAIL + (inviters.isEmpty() ? "받은 초대가 없거나 시간이 지났습니다."
                    : "초대가 여러 개입니다. 초대한 사람의 닉네임도 입력하세요."));
            return;
        }
        Player inviter = inviters.getFirst();
        if (!accept) {
            parties.decline(player.getUniqueId(), inviter.getUniqueId());
            Text.send(player, Text.OK + "%s님의 초대를 거절했습니다.", inviter.getName());
            Text.send(inviter, PREFIX + "%s님이 초대를 거절했습니다.", player.getName());
            return;
        }
        switch (parties.accept(player, inviter)) {
            case HAS_PARTY -> Text.send(player, Text.FAIL + "이미 파티가 있습니다. 먼저 /파티 나가기로 나오세요.");
            case NO_INVITE -> Text.send(player, Text.FAIL + "받은 초대가 없거나 시간이 지났습니다.");
            case FULL -> Text.send(player, Text.FAIL + "파티가 가득 찼습니다.");
            case DONE -> {
                Party party = parties.of(player.getUniqueId());
                tell(party, "%s님이 파티에 들어왔습니다. <#8A8A99>(%s/%s)", player.getName(), party.size(), parties.settings().maxSize());
                Parties.online(party).forEach(member ->
                        member.playSound(member.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.5f, 1.7f));
            }
        }
    }

    private void leave(Player player) {
        Party party = parties.of(player.getUniqueId());
        if (party == null) {
            noParty(player);
            return;
        }
        remove(party, player.getUniqueId(), "%s님이 파티에서 나갔습니다.", player.getName());
        Text.send(player, Text.OK + "파티에서 나왔습니다.");
    }

    private void kick(Player player, String name) {
        Party party = led(player);
        UUID target = party == null ? null : member(player, party, name);
        if (target == null) {
            return;
        }
        String targetName = party.members().get(target);
        remove(party, target, "%s님이 파티에서 추방됐습니다.", targetName);
        Player kicked = Bukkit.getPlayer(target);
        if (kicked != null) {
            Text.send(kicked, PREFIX + "파티에서 추방됐습니다.");
        }
    }

    /** 한 명을 빼고 남은 사람들에게 알린다. */
    private void remove(Party party, UUID target, String message, String name) {
        UUID before = party.leader();
        parties.remove(target);
        tell(party, message, name);
        if (party.size() < 2) {
            tell(party, "혼자 남아 파티가 해산됐습니다.");
        } else if (!party.isLeader(before)) {
            tell(party, "%s님이 파티장이 됐습니다.", party.members().get(party.leader()));
        }
    }

    private void promote(Player player, String name) {
        Party party = led(player);
        UUID target = party == null ? null : member(player, party, name);
        if (target != null && Bukkit.getPlayer(target) == null) {
            Text.send(player, Text.FAIL + "접속 중인 파티원에게만 넘길 수 있습니다.");
        } else if (target != null) {
            parties.promote(party, target);
            tell(party, "%s님이 파티장이 됐습니다.", party.members().get(target));
        }
    }

    private void disband(Player player) {
        Party party = led(player);
        if (party != null) {
            tell(party, "파티가 해산됐습니다.");
            parties.disband(party);
        }
    }

    private void chat(Player player, String message) {
        Party party = parties.of(player.getUniqueId());
        if (party == null) {
            noParty(player);
        } else if (message.isBlank()) {
            Text.send(player, Text.FAIL + "보낼 말을 입력하세요. /파티채팅 <할 말>");
        } else {
            tell(party, "<#FFD76A>%s<white>: %s", player.getName(), message);
        }
    }

    private void status(Player player) {
        Party party = parties.of(player.getUniqueId());
        if (party == null) {
            Text.send(player, "<#7FD4FF>● <white>파티가 없습니다. <#FFD76A>/파티 초대 <닉네임><white>으로 시작하세요.");
            Text.send(player, "  <#8A8A99>가까운 파티원끼리 경험치와 돈을 나누고, 한 명 늘 때마다 합계가 %s%% 늘어납니다.",
                    Text.number(parties.settings().bonusPerMember()));
            return;
        }
        Text.send(player, "<#7FD4FF>● <white>파티 <#8A8A99>(%s/%s)", party.size(), parties.settings().maxSize());
        boolean leader = party.isLeader(player.getUniqueId());
        for (Map.Entry<UUID, String> member : party.members().entrySet()) {
            Player online = Bukkit.getPlayer(member.getKey());
            String state = online == null ? "  <#8A8A99>접속하지 않음" : online.equals(player) || parties.isNear(player, online)
                    ? "" : "  <#8A8A99>멀리 있어 보상을 나누지 않음";
            String buttons = leader && !member.getKey().equals(player.getUniqueId())
                    ? "  " + button("#FFD76A", "위임 %2$s", "위임") + " " + button("#FF6B5E", "추방 %2$s", "추방") : "";
            Text.send(player, "  <#FFD76A>Lv.%1$s <white>%2$s" + (party.isLeader(member.getKey()) ? " <#FFD76A>★" : "")
                    + state + buttons, profiles.get(member.getKey()).overall().level(), member.getValue());
        }
        Text.send(player, "  " + button("#B8B8C8", "나가기", "나가기") + (leader ? " " + button("#FF6B5E", "해산", "해산") : "")
                + "  <#8A8A99>파티 채팅은 /파티채팅 또는 /pc");
    }

    /** 이 사람이 이끄는 파티. 아니면 이유를 알리고 null */
    private Party led(Player player) {
        Party party = parties.of(player.getUniqueId());
        if (party == null) {
            noParty(player);
        } else if (!party.isLeader(player.getUniqueId())) {
            Text.send(player, Text.FAIL + "파티장만 할 수 있습니다.");
            return null;
        }
        return party;
    }

    /** 이름으로 찾은 다른 파티원. 없으면 알리고 null */
    private static UUID member(Player player, Party party, String name) {
        Optional<UUID> found = name == null ? Optional.empty() : party.find(name).filter(id -> !id.equals(player.getUniqueId()));
        if (found.isEmpty()) {
            Text.send(player, Text.FAIL + "다른 파티원의 닉네임을 입력하세요.");
        }
        return found.orElse(null);
    }

    private static void noParty(Player player) {
        Text.send(player, Text.FAIL + "파티가 없습니다.");
    }

    private static void tell(Party party, String message, Object... args) {
        Parties.online(party).forEach(member -> Text.send(member, PREFIX + message, args));
    }

    private static String button(String color, String arguments, String label) {
        return "<click:run_command:'/파티 " + arguments + "'><" + color + ">[" + label + "]</" + color + "></click>";
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player) || !command.getName().equals("파티")) {
            return List.of();
        }
        Party party = parties.of(player.getUniqueId());
        Stream<String> candidates = switch (args.length) {
            case 1 -> Stream.of("초대", "수락", "거절", "나가기", "추방", "위임", "해산");
            case 2 -> switch (args[0]) {
                case "초대" -> Bukkit.getOnlinePlayers().stream().filter(other -> !other.equals(player) && player.canSee(other)
                        && parties.of(other.getUniqueId()) == null).map(Player::getName);
                case "수락", "거절" -> parties.inviters(player.getUniqueId()).stream().map(Bukkit::getPlayer)
                        .filter(Objects::nonNull).map(Player::getName);
                case "추방", "위임" -> party == null ? Stream.empty()
                        : party.members().values().stream().filter(name -> !name.equals(player.getName()));
                default -> Stream.empty();
            };
            default -> Stream.empty();
        };
        String prefix = args[args.length - 1].toLowerCase(Locale.ROOT);
        return candidates.filter(text -> text.toLowerCase(Locale.ROOT).startsWith(prefix)).toList();
    }
}

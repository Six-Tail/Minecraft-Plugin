package kr.kkori.rpg.book;

import kr.kkori.rpg.Text;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 귓속말과 주고받은 기록. 기록은 저장하지 않으므로 서버를 다시 켜면 사라진다. */
public final class Whispers {

    /** @param mine 내가 보낸 말인지 */
    record Message(boolean mine, String text) {
    }

    private static final class Talk {

        private final Deque<Message> messages = new ArrayDeque<>();
        private int unread;

        private void add(Message message) {
            messages.add(message);
            if (messages.size() > KEPT) {
                messages.remove();
            }
        }
    }

    static final int MAX_LENGTH = 200;
    /** 상대마다 남겨 두는 말의 수 */
    static final int KEPT = 10;
    private static final String PREFIX = "<#C9A6FF>[귓속말] ";

    private final Quiet quiet;
    /** 사람 → 상대 → 나눈 말 */
    private final Map<UUID, Map<UUID, Talk>> talks = new HashMap<>();
    /** 사람 → 마지막으로 귓속말을 보내온 사람 */
    private final Map<UUID, UUID> last = new HashMap<>();

    public Whispers(Quiet quiet) {
        this.quiet = quiet;
    }

    /** @return 보냈는지. 보내지 못한 이유는 보낸 사람에게 알린다. */
    boolean send(Player from, Player to, String typed) {
        String text = clean(typed);
        if (text.isEmpty()) {
            Text.send(from, Text.FAIL + "보낼 말을 입력하세요.");
            return false;
        }
        if (from.equals(to)) {
            Text.send(from, Text.FAIL + "자신에게는 보낼 수 없습니다.");
            return false;
        }
        if (quiet.blocks(to, from)) {
            Text.send(from, Text.FAIL + "%s님은 지금 방해 금지 중입니다.", to.getName());
            return false;
        }
        talk(from.getUniqueId(), to.getUniqueId()).add(new Message(true, text));
        Talk received = talk(to.getUniqueId(), from.getUniqueId());
        received.add(new Message(false, text));
        received.unread++;
        last.put(to.getUniqueId(), from.getUniqueId());
        Text.send(from, PREFIX + "<#8A8A99>나 → %s<white>: %s", to.getName(), text);
        Text.send(to, PREFIX + "<#FFD76A>%1$s<white>: %2$s  <click:run_command:'/귓속말 %1$s'><#C9A6FF>[답장]</#C9A6FF></click>",
                from.getName(), text);
        to.playSound(to.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 1, 1.6f);
        return true;
    }

    /** 색을 바꾸는 글자와 줄바꿈을 빼고, 너무 길면 자른다. */
    private static String clean(String typed) {
        StringBuilder text = new StringBuilder();
        typed.strip().codePoints().map(code -> Character.isISOControl(code) ? ' ' : code)
                .filter(code -> code != '§').limit(MAX_LENGTH).forEach(text::appendCodePoint);
        return text.toString().strip();
    }

    private Talk talk(UUID owner, UUID other) {
        return talks.computeIfAbsent(owner, id -> new HashMap<>()).computeIfAbsent(other, id -> new Talk());
    }

    /** 나눈 말을 오래된 순서로 돌려주고, 모두 읽은 것으로 한다. */
    List<Message> read(UUID owner, UUID other) {
        Talk talk = talk(owner, other);
        talk.unread = 0;
        return List.copyOf(talk.messages);
    }

    public int unread(UUID owner, UUID other) {
        Talk talk = talks.getOrDefault(owner, Map.of()).get(other);
        return talk == null ? 0 : talk.unread;
    }

    public int unread(UUID owner) {
        return talks.getOrDefault(owner, Map.of()).values().stream().mapToInt(talk -> talk.unread).sum();
    }

    /** @return 받은 귓속말이 없으면 null */
    UUID lastSender(UUID playerId) {
        return last.get(playerId);
    }
}

package kr.kkori.rpg.party;

import org.bukkit.configuration.ConfigurationSection;

/**
 * @param shareRange     보상을 나눠 받는 거리 (블록)
 * @param bonusPerMember 함께 받는 사람이 한 명 늘 때마다 커지는 보상 합계 (%)
 * @param inviteSeconds  초대를 수락할 수 있는 시간
 * @param friendlyFire   파티원끼리 다치게 할 수 있는지
 */
public record PartySettings(int maxSize, double shareRange, double bonusPerMember, int inviteSeconds, boolean friendlyFire) {

    /** 화면에는 나를 뺀 파티원 네 명까지 보인다. */
    private static final int SIZE_LIMIT = 5;

    public static PartySettings from(ConfigurationSection config) {
        return new PartySettings(Math.clamp(config.getInt("party.max-size"), 2, SIZE_LIMIT),
                Math.max(0, config.getDouble("party.share-range")), Math.max(0, config.getDouble("party.bonus-per-member")),
                Math.max(1, config.getInt("party.invite-seconds")), config.getBoolean("party.friendly-fire"));
    }
}

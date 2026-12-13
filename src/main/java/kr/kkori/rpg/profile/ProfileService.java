package kr.kkori.rpg.profile;

import kr.kkori.rpg.RpgSettings;

import java.sql.SQLException;
import java.util.Map;
import java.util.UUID;

/** 레벨, 경험치, 스탯 규칙. 메인 스레드에서만 사용한다. */
public final class ProfileService {

    /** 경험치 지급 결과 */
    public record ExpGain(Profile before, Profile after) {

        public int levelsGained() {
            return after.level() - before.level();
        }
    }

    private final RpgSettings settings;
    private final ProfileStore store;
    private final Map<UUID, Profile> profiles;

    public ProfileService(RpgSettings settings, ProfileStore store) throws SQLException {
        this.settings = settings;
        this.store = store;
        this.profiles = store.loadAll();
    }

    public Profile get(UUID playerId) {
        return profiles.getOrDefault(playerId, Profile.fresh(playerId));
    }

    public int availablePoints(Profile profile) {
        return Math.max(0, totalPoints(profile) - profile.spentPoints());
    }

    public boolean isMaxLevel(Profile profile) {
        return profile.level() >= settings.maxLevel();
    }

    public ExpGain addExp(UUID playerId, long amount) {
        Profile before = get(playerId);
        if (amount <= 0 || isMaxLevel(before)) {
            return new ExpGain(before, before);
        }
        int level = before.level();
        long exp = before.exp() + amount;
        while (level < settings.maxLevel() && exp >= settings.expToNext(level)) {
            exp -= settings.expToNext(level);
            level++;
        }
        Profile after = before.withProgress(level, level >= settings.maxLevel() ? 0 : exp);
        save(after);
        return new ExpGain(before, after);
    }

    /** 레벨을 낮춰 투자한 포인트가 남는 포인트보다 많아지면 스탯을 초기화한다. */
    public Profile setLevel(UUID playerId, int level) {
        Profile changed = get(playerId).withProgress(Math.clamp(level, 1, settings.maxLevel()), 0);
        if (changed.spentPoints() > totalPoints(changed)) {
            changed = changed.withoutStats();
        }
        return save(changed);
    }

    /** @return 실제로 투자한 포인트 (남은 포인트와 스탯 한도까지만) */
    public int investPoints(UUID playerId, Stat stat, int points) {
        Profile profile = get(playerId);
        int current = profile.stat(stat);
        int invested = Math.min(points, Math.min(availablePoints(profile), settings.maxStat() - current));
        if (invested <= 0) {
            return 0;
        }
        save(profile.withStat(stat, current + invested));
        return invested;
    }

    public Profile resetStats(UUID playerId) {
        return save(get(playerId).withoutStats());
    }

    private int totalPoints(Profile profile) {
        return (profile.level() - 1) * settings.pointsPerLevel();
    }

    private Profile save(Profile profile) {
        profiles.put(profile.id(), profile);
        store.save(profile);
        return profile;
    }
}

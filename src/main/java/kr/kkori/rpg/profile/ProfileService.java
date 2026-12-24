package kr.kkori.rpg.profile;

import kr.kkori.rpg.RpgSettings;

import java.sql.SQLException;
import java.util.Map;
import java.util.UUID;

/** 레벨, 스탯, 특성 규칙. 메인 스레드에서만 사용한다. */
public final class ProfileService {

    /** 경험치 지급 전후의 상태 */
    public record Gain(Profile before, Profile after) {

        public boolean overallLevelUp() {
            return after.overall().level() > before.overall().level();
        }

        public boolean fieldLevelUp(Field field) {
            return after.field(field).level() > before.field(field).level();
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

    public int availableStatPoints(Profile profile) {
        return Math.max(0, totalStatPoints(profile) - profile.spentStatPoints());
    }

    public int availableTalentPoints(Profile profile, Field field) {
        return Math.max(0, totalTalentPoints(profile, field) - profile.spentTalentPoints(field));
    }

    public boolean isMaxLevel(Profile profile) {
        return profile.overall().level() >= settings.maxLevel();
    }

    public boolean isMaxLevel(Profile profile, Field field) {
        return profile.field(field).level() >= settings.maxFieldLevel();
    }

    /** 분야 경험치를 주고, 설정한 비율만큼 종합 경험치도 준다. */
    public Gain addExp(UUID playerId, Field field, long amount) {
        Profile before = get(playerId);
        long shared = Math.round(amount * settings.overallShare().get(field) / 100);
        return changed(before, before
                .withField(field, before.field(field).plus(amount, settings.maxFieldLevel(), settings::fieldExpToNext))
                .withOverall(before.overall().plus(shared, settings.maxLevel(), settings::expToNext)));
    }

    public Gain addOverallExp(UUID playerId, long amount) {
        Profile before = get(playerId);
        return changed(before, before.withOverall(before.overall().plus(amount, settings.maxLevel(), settings::expToNext)));
    }

    /** 레벨을 낮춰 투자한 포인트가 총 포인트보다 많아지면 스탯을 초기화한다. */
    public Profile setLevel(UUID playerId, int level) {
        Profile changed = get(playerId).withOverall(new Progress(Math.clamp(level, 1, settings.maxLevel()), 0));
        return save(changed.spentStatPoints() > totalStatPoints(changed) ? changed.withoutStats() : changed);
    }

    /** 레벨을 낮춰 투자한 포인트가 총 포인트보다 많아지면 그 분야의 특성을 초기화한다. */
    public Profile setFieldLevel(UUID playerId, Field field, int level) {
        Profile changed = get(playerId)
                .withField(field, new Progress(Math.clamp(level, 1, settings.maxFieldLevel()), 0));
        boolean overspent = changed.spentTalentPoints(field) > totalTalentPoints(changed, field);
        return save(overspent ? changed.withoutTalents(field) : changed);
    }

    /** @return 실제로 투자한 포인트 (남은 포인트와 한도까지만) */
    public int invest(UUID playerId, Stat stat, int points) {
        Profile profile = get(playerId);
        int current = profile.stat(stat);
        int invested = Math.min(points, Math.min(availableStatPoints(profile), settings.maxStat() - current));
        if (invested <= 0) {
            return 0;
        }
        save(profile.withStat(stat, current + invested));
        return invested;
    }

    /** @return 실제로 투자한 포인트 (남은 포인트와 한도까지만) */
    public int invest(UUID playerId, Talent talent, int points) {
        Profile profile = get(playerId);
        int current = profile.talent(talent);
        int invested = Math.min(points,
                Math.min(availableTalentPoints(profile, talent.field()), settings.maxTalent() - current));
        if (invested <= 0) {
            return 0;
        }
        save(profile.withTalent(talent, current + invested));
        return invested;
    }

    /** 투자한 스탯만 되돌린다. */
    public Profile resetStats(UUID playerId) {
        return save(get(playerId).withoutStats());
    }

    /** 한 분야에 투자한 특성만 되돌린다. */
    public Profile resetTalents(UUID playerId, Field field) {
        return save(get(playerId).withoutTalents(field));
    }

    /** 투자한 스탯과 특성을 모두 되돌린다. */
    public Profile resetPoints(UUID playerId) {
        Profile profile = get(playerId).withoutStats();
        for (Field field : Field.values()) {
            profile = profile.withoutTalents(field);
        }
        return save(profile);
    }

    private int totalStatPoints(Profile profile) {
        return (profile.overall().level() - 1) * settings.pointsPerLevel();
    }

    private int totalTalentPoints(Profile profile, Field field) {
        return profile.field(field).level() / settings.levelsPerTalentPoint();
    }

    private Gain changed(Profile before, Profile after) {
        if (!after.equals(before)) {
            save(after);
        }
        return new Gain(before, after);
    }

    private Profile save(Profile profile) {
        profiles.put(profile.id(), profile);
        store.save(profile);
        return profile;
    }
}

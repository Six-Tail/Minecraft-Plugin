package kr.kkori.rpg.profile;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

/** 프로필을 SQLite에 저장한다. 쓰기는 전용 스레드에서 처리해 서버 틱을 막지 않는다. */
public final class ProfileStore implements AutoCloseable {

    private final Connection connection;
    private final Logger logger;
    private final ExecutorService writer = Executors.newSingleThreadExecutor(
            task -> new Thread(task, "RPG-Storage"));

    private final Object lock = new Object();
    private Map<UUID, Profile> pending = new LinkedHashMap<>();
    private boolean flushQueued;

    public ProfileStore(Path file, Logger logger) throws SQLException {
        this.logger = logger;
        try {
            Class.forName("org.sqlite.JDBC");
        } catch (ClassNotFoundException e) {
            throw new SQLException("SQLite 드라이버를 찾을 수 없습니다.", e);
        }
        this.connection = DriverManager.getConnection("jdbc:sqlite:" + file);
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA journal_mode=WAL");
            statement.execute("PRAGMA synchronous=NORMAL");
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS profiles (
                        uuid TEXT PRIMARY KEY,
                        level INTEGER NOT NULL,
                        exp INTEGER NOT NULL,
                        strength INTEGER NOT NULL,
                        vitality INTEGER NOT NULL,
                        agility INTEGER NOT NULL,
                        luck INTEGER NOT NULL
                    )""");
        } catch (SQLException e) {
            connection.close();
            throw e;
        }
    }

    public Map<UUID, Profile> loadAll() throws SQLException {
        Map<UUID, Profile> profiles = new HashMap<>();
        try (Statement statement = connection.createStatement();
             ResultSet rows = statement.executeQuery("SELECT * FROM profiles")) {
            while (rows.next()) {
                UUID id = UUID.fromString(rows.getString("uuid"));
                Map<Stat, Integer> stats = new EnumMap<>(Stat.class);
                for (Stat stat : Stat.values()) {
                    stats.put(stat, rows.getInt(stat.key()));
                }
                profiles.put(id, new Profile(id, rows.getInt("level"), rows.getLong("exp"), stats));
            }
        }
        return profiles;
    }

    public void save(Profile profile) {
        synchronized (lock) {
            pending.put(profile.id(), profile);
            if (!flushQueued) {
                flushQueued = true;
                writer.execute(this::flush);
            }
        }
    }

    private void flush() {
        Map<UUID, Profile> batch;
        synchronized (lock) {
            batch = pending;
            pending = new LinkedHashMap<>();
            flushQueued = false;
        }
        if (batch.isEmpty()) {
            return;
        }
        try {
            write(batch.values());
        } catch (SQLException e) {
            logger.log(Level.SEVERE, "프로필 저장 실패. 다음 저장 때 다시 시도합니다.", e);
            synchronized (lock) {
                batch.forEach(pending::putIfAbsent); // 그사이 바뀐 최신 값은 덮어쓰지 않음
            }
        }
    }

    private void write(Collection<Profile> profiles) throws SQLException {
        connection.setAutoCommit(false);
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT OR REPLACE INTO profiles (uuid, level, exp, strength, vitality, agility, luck)
                VALUES (?, ?, ?, ?, ?, ?, ?)""")) {
            for (Profile profile : profiles) {
                statement.setString(1, profile.id().toString());
                statement.setInt(2, profile.level());
                statement.setLong(3, profile.exp());
                statement.setInt(4, profile.stat(Stat.STRENGTH));
                statement.setInt(5, profile.stat(Stat.VITALITY));
                statement.setInt(6, profile.stat(Stat.AGILITY));
                statement.setInt(7, profile.stat(Stat.LUCK));
                statement.addBatch();
            }
            statement.executeBatch();
            connection.commit();
        } catch (SQLException e) {
            connection.rollback();
            throw e;
        } finally {
            connection.setAutoCommit(true);
        }
    }

    /** 남은 변경을 모두 저장하고 닫는다. */
    @Override
    public void close() {
        writer.shutdown();
        try {
            if (!writer.awaitTermination(10, TimeUnit.SECONDS)) {
                logger.warning("프로필 저장이 10초 안에 끝나지 않았습니다.");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        flush(); // 앞서 실패해 남아 있는 변경을 마지막으로 시도
        synchronized (lock) {
            pending.values().forEach(profile -> logger.severe("저장하지 못한 프로필: " + profile));
        }
        try {
            connection.close();
        } catch (SQLException e) {
            logger.log(Level.WARNING, "데이터베이스를 닫지 못했습니다.", e);
        }
    }
}

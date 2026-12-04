package com.sparxilium.essentialsi18n.common.storage;

import com.sparxilium.essentialsi18n.common.PluginConfig.MysqlConfig;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;

/**
 * SQL 儲存，支援 MySQL／MariaDB（MariaDB Connector/J，可連兩者）與 SQLite。
 * 兩者只差在建表與 upsert 語法，見 {@link Dialect}。
 */
public final class SqlStorage implements I18nStorage {

    private enum Dialect {
        MYSQL {
            @Override
            String createTexts(String t) {
                return "CREATE TABLE IF NOT EXISTS " + t + " ("
                    + "namespace VARCHAR(64) NOT NULL,"
                    + "text_key VARCHAR(191) NOT NULL,"
                    + "locale VARCHAR(16) NOT NULL,"
                    + "source VARCHAR(8) NOT NULL,"
                    + "content TEXT NOT NULL,"
                    + "updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,"
                    + "PRIMARY KEY (namespace, text_key, locale, source)"
                    + ") DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin";
            }

            @Override
            String createPlayers(String t) {
                return "CREATE TABLE IF NOT EXISTS " + t + " ("
                    + "uuid CHAR(36) NOT NULL PRIMARY KEY,"
                    + "locale VARCHAR(16) NOT NULL,"
                    + "updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP"
                    + ") DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin";
            }

            @Override
            String upsertText(String t) {
                return "INSERT INTO " + t + " (namespace, text_key, locale, source, content) VALUES (?, ?, ?, ?, ?)"
                    + " ON DUPLICATE KEY UPDATE content = VALUES(content)";
            }

            @Override
            String upsertPlayer(String t) {
                return "INSERT INTO " + t + " (uuid, locale) VALUES (?, ?) ON DUPLICATE KEY UPDATE locale = VALUES(locale)";
            }
        },
        SQLITE {
            @Override
            String createTexts(String t) {
                return "CREATE TABLE IF NOT EXISTS " + t + " ("
                    + "namespace TEXT NOT NULL,"
                    + "text_key TEXT NOT NULL,"
                    + "locale TEXT NOT NULL,"
                    + "source TEXT NOT NULL,"
                    + "content TEXT NOT NULL,"
                    + "updated_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,"
                    + "PRIMARY KEY (namespace, text_key, locale, source))";
            }

            @Override
            String createPlayers(String t) {
                return "CREATE TABLE IF NOT EXISTS " + t + " ("
                    + "uuid TEXT NOT NULL PRIMARY KEY,"
                    + "locale TEXT NOT NULL,"
                    + "updated_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP)";
            }

            @Override
            String upsertText(String t) {
                return "INSERT INTO " + t + " (namespace, text_key, locale, source, content) VALUES (?, ?, ?, ?, ?)"
                    + " ON CONFLICT (namespace, text_key, locale, source)"
                    + " DO UPDATE SET content = excluded.content, updated_at = CURRENT_TIMESTAMP";
            }

            @Override
            String upsertPlayer(String t) {
                return "INSERT INTO " + t + " (uuid, locale) VALUES (?, ?)"
                    + " ON CONFLICT (uuid) DO UPDATE SET locale = excluded.locale, updated_at = CURRENT_TIMESTAMP";
            }
        };

        abstract String createTexts(String table);

        abstract String createPlayers(String table);

        abstract String upsertText(String table);

        abstract String upsertPlayer(String table);
    }

    private final Dialect dialect;
    private final HikariDataSource dataSource;
    private final String texts;
    private final String players;

    /** MySQL／MariaDB。 */
    public static SqlStorage mysql(MysqlConfig config, String tablePrefix, Logger logger) throws SQLException {
        HikariConfig hikari = new HikariConfig();
        hikari.setDriverClassName("org.mariadb.jdbc.Driver");
        hikari.setJdbcUrl("jdbc:mariadb://" + config.host() + ":" + config.port() + "/" + config.database()
            + "?sslMode=" + (config.useSsl() ? "verify-full" : "disable"));
        hikari.setUsername(config.username());
        hikari.setPassword(config.password());
        hikari.setMaximumPoolSize(config.poolSize());
        hikari.setMinimumIdle(1);
        SqlStorage storage = new SqlStorage(Dialect.MYSQL, hikari, tablePrefix);
        logger.info("Using MySQL storage {}:{}/{} (tables {}, {})",
            config.host(), config.port(), config.database(), storage.texts, storage.players);
        return storage;
    }

    /**
     * SQLite 檔案。Paper／Folia 由伺服器提供 driver；Velocity 由本插件 jar 內附。
     * 單一連線即可：寫入都在同一條背景執行緒，讀取只在啟動、reload 與玩家登入時。
     */
    public static SqlStorage sqlite(Path file, String tablePrefix, Logger logger) throws SQLException {
        HikariConfig hikari = new HikariConfig();
        hikari.setDriverClassName("org.sqlite.JDBC");
        hikari.setJdbcUrl("jdbc:sqlite:" + file.toAbsolutePath());
        hikari.setMaximumPoolSize(1);
        hikari.setConnectionInitSql("PRAGMA busy_timeout = 5000");
        SqlStorage storage = new SqlStorage(Dialect.SQLITE, hikari, tablePrefix);
        logger.info("Using SQLite storage {}", file);
        return storage;
    }

    private SqlStorage(Dialect dialect, HikariConfig hikari, String tablePrefix) throws SQLException {
        this.dialect = dialect;
        // table prefix 會直接拼進 SQL，PluginConfig 已限制為英數與底線
        this.texts = tablePrefix + "texts";
        this.players = tablePrefix + "players";
        hikari.setPoolName("EssentialsI18N-Hikari");
        hikari.setConnectionTimeout(10_000);
        this.dataSource = new HikariDataSource(hikari);
        try {
            createTables();
        } catch (SQLException e) {
            dataSource.close();
            throw e;
        }
    }

    private void createTables() throws SQLException {
        try (Connection c = dataSource.getConnection(); Statement st = c.createStatement()) {
            if (dialect == Dialect.SQLITE) {
                st.execute("PRAGMA journal_mode = WAL");
            }
            st.executeUpdate(dialect.createTexts(texts));
            st.executeUpdate(dialect.createPlayers(players));
        }
    }

    @Override
    public Snapshot loadAll(boolean includeDefaults) throws SQLException {
        List<TextRow> rows = new ArrayList<>();
        Map<UUID, String> locales = new HashMap<>();
        String sql = "SELECT namespace, text_key, locale, source, content FROM " + texts
            + (includeDefaults ? "" : " WHERE source = ?");
        try (Connection c = dataSource.getConnection()) {
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                if (!includeDefaults) {
                    ps.setString(1, Source.CUSTOM.id());
                }
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        Source source = Source.of(rs.getString(4));
                        if (source != null) {
                            rows.add(new TextRow(rs.getString(1), rs.getString(2), rs.getString(3), source, rs.getString(5)));
                        }
                    }
                }
            }
            try (PreparedStatement ps = c.prepareStatement("SELECT uuid, locale FROM " + players);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    try {
                        locales.put(UUID.fromString(rs.getString(1)), rs.getString(2));
                    } catch (IllegalArgumentException ignored) {
                        // 手動寫入的錯誤 UUID：略過
                    }
                }
            }
        }
        return new Snapshot(rows, locales);
    }

    @Override
    public void upsertDefaults(String namespace, String locale, Map<String, String> values) throws SQLException {
        try (Connection c = dataSource.getConnection(); PreparedStatement ps = c.prepareStatement(dialect.upsertText(texts))) {
            c.setAutoCommit(false);
            try {
                for (Map.Entry<String, String> e : values.entrySet()) {
                    ps.setString(1, namespace);
                    ps.setString(2, e.getKey());
                    ps.setString(3, locale);
                    ps.setString(4, Source.DEFAULT.id());
                    ps.setString(5, e.getValue());
                    ps.addBatch();
                }
                ps.executeBatch();
                c.commit();
            } catch (SQLException ex) {
                c.rollback();
                throw ex;
            } finally {
                c.setAutoCommit(true);
            }
        }
    }

    @Override
    public void setCustom(String namespace, String key, String locale, String content) throws SQLException {
        try (Connection c = dataSource.getConnection(); PreparedStatement ps = c.prepareStatement(dialect.upsertText(texts))) {
            ps.setString(1, namespace);
            ps.setString(2, key);
            ps.setString(3, locale);
            ps.setString(4, Source.CUSTOM.id());
            ps.setString(5, content);
            ps.executeUpdate();
        }
    }

    @Override
    public boolean deleteCustom(String namespace, String key, String locale) throws SQLException {
        String sql = "DELETE FROM " + texts + " WHERE namespace = ? AND text_key = ? AND locale = ? AND source = ?";
        try (Connection c = dataSource.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, namespace);
            ps.setString(2, key);
            ps.setString(3, locale);
            ps.setString(4, Source.CUSTOM.id());
            return ps.executeUpdate() > 0;
        }
    }

    @Override
    public String loadPlayerLocale(UUID playerId) throws SQLException {
        try (Connection c = dataSource.getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT locale FROM " + players + " WHERE uuid = ?")) {
            ps.setString(1, playerId.toString());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString(1) : null;
            }
        }
    }

    @Override
    public void setPlayerLocale(UUID playerId, String locale) throws SQLException {
        try (Connection c = dataSource.getConnection()) {
            if (locale == null) {
                try (PreparedStatement ps = c.prepareStatement("DELETE FROM " + players + " WHERE uuid = ?")) {
                    ps.setString(1, playerId.toString());
                    ps.executeUpdate();
                }
            } else {
                try (PreparedStatement ps = c.prepareStatement(dialect.upsertPlayer(players))) {
                    ps.setString(1, playerId.toString());
                    ps.setString(2, locale);
                    ps.executeUpdate();
                }
            }
        }
    }

    @Override
    public void close() {
        dataSource.close();
    }
}

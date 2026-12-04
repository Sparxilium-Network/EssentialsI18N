package com.sparxilium.essentialsi18n.common.storage;

import com.sparxilium.essentialsi18n.common.PluginConfig.DatabaseConfig;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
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

/** MySQL／MariaDB 儲存，使用 MariaDB Connector/J（可連 MySQL 與 MariaDB）。 */
public final class SqlStorage implements I18nStorage {
    private final HikariDataSource dataSource;
    private final String texts;
    private final String players;

    public SqlStorage(DatabaseConfig config, Logger logger) throws SQLException {
        // table prefix 會直接拼進 SQL，PluginConfig 已限制為英數與底線
        this.texts = config.tablePrefix() + "texts";
        this.players = config.tablePrefix() + "players";

        HikariConfig hikari = new HikariConfig();
        hikari.setPoolName("EssentialsI18N-Hikari");
        hikari.setDriverClassName("org.mariadb.jdbc.Driver");
        hikari.setJdbcUrl("jdbc:mariadb://" + config.host() + ":" + config.port() + "/" + config.database()
            + "?sslMode=" + (config.useSsl() ? "verify-full" : "disable"));
        hikari.setUsername(config.username());
        hikari.setPassword(config.password());
        hikari.setMaximumPoolSize(config.poolSize());
        hikari.setMinimumIdle(1);
        hikari.setConnectionTimeout(10_000);
        this.dataSource = new HikariDataSource(hikari);
        try {
            createTables();
        } catch (SQLException e) {
            dataSource.close();
            throw e;
        }
        logger.info("Connected to database {}:{}/{} (tables {}, {})",
            config.host(), config.port(), config.database(), texts, players);
    }

    private void createTables() throws SQLException {
        try (Connection c = dataSource.getConnection(); Statement st = c.createStatement()) {
            st.executeUpdate("CREATE TABLE IF NOT EXISTS " + texts + " ("
                + "namespace VARCHAR(64) NOT NULL,"
                + "text_key VARCHAR(191) NOT NULL,"
                + "locale VARCHAR(16) NOT NULL,"
                + "source VARCHAR(8) NOT NULL,"
                + "content TEXT NOT NULL,"
                + "updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,"
                + "PRIMARY KEY (namespace, text_key, locale, source)"
                + ") DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin");
            st.executeUpdate("CREATE TABLE IF NOT EXISTS " + players + " ("
                + "uuid CHAR(36) NOT NULL PRIMARY KEY,"
                + "locale VARCHAR(16) NOT NULL,"
                + "updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP"
                + ") DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin");
        }
    }

    @Override
    public Snapshot loadAll() throws SQLException {
        List<TextRow> rows = new ArrayList<>();
        Map<UUID, String> locales = new HashMap<>();
        try (Connection c = dataSource.getConnection()) {
            try (PreparedStatement ps = c.prepareStatement(
                "SELECT namespace, text_key, locale, source, content FROM " + texts);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Source source = Source.of(rs.getString(4));
                    if (source != null) {
                        rows.add(new TextRow(rs.getString(1), rs.getString(2), rs.getString(3), source, rs.getString(5)));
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
        String sql = "INSERT INTO " + texts + " (namespace, text_key, locale, source, content) VALUES (?, ?, ?, ?, ?)"
            + " ON DUPLICATE KEY UPDATE content = VALUES(content)";
        try (Connection c = dataSource.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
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
        String sql = "INSERT INTO " + texts + " (namespace, text_key, locale, source, content) VALUES (?, ?, ?, ?, ?)"
            + " ON DUPLICATE KEY UPDATE content = VALUES(content)";
        try (Connection c = dataSource.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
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
                try (PreparedStatement ps = c.prepareStatement("INSERT INTO " + players + " (uuid, locale) VALUES (?, ?)"
                    + " ON DUPLICATE KEY UPDATE locale = VALUES(locale)")) {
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

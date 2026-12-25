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
 * SQL storage for MySQL/MariaDB (MariaDB Connector/J talks to both) and SQLite. They differ only in the CREATE TABLE
 * and upsert syntax, see {@link Dialect}. Every value is bound with PreparedStatement; only table names (validated
 * prefix) are concatenated.
 * <br>SQL 儲存，支援 MySQL／MariaDB（MariaDB Connector/J，可連兩者）與 SQLite。
 * 兩者只差在建表與 upsert 語法，見 {@link Dialect}。
 */
public final class SqlStorage implements I18nStorage {

    /**
     * The SQL that differs between databases.
     * <br>各資料庫不同的 SQL。
     */
    private enum Dialect {
        // utf8mb4_bin: full Unicode and case-sensitive keys; 191 chars keeps the primary key within index limits
        // utf8mb4_bin：完整 Unicode、key 區分大小寫；191 字元讓主鍵不超過索引長度上限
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
                    // updated_at refreshes itself via ON UPDATE CURRENT_TIMESTAMP
                    // updated_at 由 ON UPDATE CURRENT_TIMESTAMP 自動更新
                    + " ON DUPLICATE KEY UPDATE content = VALUES(content)";
            }

            @Override
            String upsertPlayer(String t) {
                return "INSERT INTO " + t + " (uuid, locale) VALUES (?, ?) ON DUPLICATE KEY UPDATE locale = VALUES(locale)";
            }
        },
        // SQLite: default BINARY collation, also case-sensitive; updated_at is refreshed explicitly
        // SQLite：預設 BINARY 定序，同樣區分大小寫；updated_at 需明確更新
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

        /**
         * CREATE TABLE for texts.
         * <br>建立 texts 資料表。
         *
         * @param table the table name / 資料表名稱
         * @return the SQL / SQL
         */
        abstract String createTexts(String table);

        /**
         * CREATE TABLE for player languages.
         * <br>建立玩家語言資料表。
         *
         * @param table the table name / 資料表名稱
         * @return the SQL / SQL
         */
        abstract String createPlayers(String table);

        /**
         * Insert-or-update of a text; parameters: namespace, key, locale, source, content.
         * <br>新增或更新文本；參數：namespace、key、locale、source、content。
         *
         * @param table the table name / 資料表名稱
         * @return the SQL / SQL
         */
        abstract String upsertText(String table);

        /**
         * Insert-or-update of a player language; parameters: uuid, locale.
         * <br>新增或更新玩家語言；參數：uuid、locale。
         *
         * @param table the table name / 資料表名稱
         * @return the SQL / SQL
         */
        abstract String upsertPlayer(String table);
    }

    private final Dialect dialect;
    // Connection pool (relocated HikariCP)
    // 連線池（relocate 後的 HikariCP）
    private final HikariDataSource dataSource;
    // Full table names: prefix + texts / players
    // 完整資料表名稱：prefix + texts／players
    private final String texts;
    private final String players;

    /**
     * Opens MySQL/MariaDB and creates the tables if needed.
     * <br>開啟 MySQL／MariaDB，必要時建立資料表。
     *
     * @param config      connection settings / 連線設定
     * @param tablePrefix validated table prefix / 已驗證的資料表前綴
     * @param logger      logs where data is stored (never the password) / 記錄資料存放位置（不含密碼）
     * @return the storage / 儲存
     * @throws SQLException if the connection or table creation fails / 連線或建表失敗
     */
    public static SqlStorage mysql(MysqlConfig config, String tablePrefix, Logger logger) throws SQLException {
        HikariConfig hikari = new HikariConfig();
        hikari.setDriverClassName("org.mariadb.jdbc.Driver");
        hikari.setJdbcUrl("jdbc:mariadb://" + config.host() + ":" + config.port() + "/" + config.database()
            // Always explicit; PluginConfig only accepts its SSL_MODES
            // 一律明確指定；PluginConfig 只接受 SSL_MODES 裡的值
            + "?sslMode=" + config.sslMode()
            // Without these a frozen database would block a login or the only write thread forever
            // 沒有這兩個逾時，資料庫卡死時會永遠卡住登入或唯一的寫入執行緒
            + "&connectTimeout=4000&socketTimeout=10000");
        // A login waits at most this long for a free connection, then keeps the cached language
        // 登入最多等這麼久取得連線，之後沿用快取的語言
        hikari.setConnectionTimeout(5_000);
        hikari.setValidationTimeout(3_000);
        hikari.setUsername(config.username());
        hikari.setPassword(config.password());
        hikari.setMaximumPoolSize(config.poolSize());
        hikari.setMinimumIdle(1);
        SqlStorage storage;
        try {
            storage = new SqlStorage(Dialect.MYSQL, hikari, tablePrefix);
        } catch (SQLException | RuntimeException e) {
            if (!config.sslMode().equals("disable")) {
                logger.error("Could not connect to MySQL with TLS. If the database does not support TLS or its certificate "
                    + "cannot be verified, fix that on the database, or set storage.mysql.ssl-mode to disable (unencrypted).");
            }
            throw e;
        }
        logger.info("Using MySQL storage {}:{}/{} (tables {}, {})",
            config.host(), config.port(), config.database(), storage.texts, storage.players);
        storage.logEncryption(logger);
        return storage;
    }

    /**
     * Logs whether the connection is really encrypted, as reported by the database.
     * <br>記錄連線是否真的有加密，以資料庫回報的為準。
     *
     * @param logger the platform logger / 平台的 logger
     */
    private void logEncryption(Logger logger) {
        try (Connection c = dataSource.getConnection(); Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SHOW SESSION STATUS LIKE 'Ssl_cipher'")) {
            String cipher = rs.next() ? rs.getString(2) : null;
            if (cipher == null || cipher.isEmpty()) {
                logger.warn("The MySQL connection is NOT encrypted (storage.mysql.ssl-mode)");
            } else {
                logger.info("The MySQL connection is encrypted ({})", cipher);
            }
        } catch (SQLException e) {
            // Information only: never stop the plugin because of it
            // 只是資訊，不因此中止插件
            logger.warn("Could not check whether the MySQL connection is encrypted: {}", e.getMessage());
        }
    }

    /**
     * A SQLite file. Paper/Folia provide the driver; for Velocity it is bundled in this plugin's jar.
     * One connection is enough: all writes run on one background thread and reads only happen at startup,
     * on reload and on player login.
     * <br>SQLite 檔案。Paper／Folia 由伺服器提供 driver；Velocity 由本插件 jar 內附。
     * 單一連線即可：寫入都在同一條背景執行緒，讀取只在啟動、reload 與玩家登入時。
     *
     * @param file        the database file / 資料庫檔案
     * @param tablePrefix validated table prefix / 已驗證的資料表前綴
     * @param logger      logs the file location / 記錄檔案位置
     * @return the storage / 儲存
     * @throws SQLException if the file cannot be opened / 檔案無法開啟
     */
    public static SqlStorage sqlite(Path file, String tablePrefix, Logger logger) throws SQLException {
        HikariConfig hikari = new HikariConfig();
        hikari.setDriverClassName("org.sqlite.JDBC");
        hikari.setJdbcUrl("jdbc:sqlite:" + file.toAbsolutePath());
        hikari.setMaximumPoolSize(1);
        hikari.setConnectionTimeout(10_000);
        // Wait up to 5 s instead of failing immediately when the file is locked
        // 檔案被鎖住時最多等 5 秒，而不是立即失敗
        hikari.setConnectionInitSql("PRAGMA busy_timeout = 5000");
        SqlStorage storage = new SqlStorage(Dialect.SQLITE, hikari, tablePrefix);
        logger.info("Using SQLite storage {}", file);
        return storage;
    }

    /**
     * Opens the pool and creates the tables; closes the pool again when that fails.
     * <br>開啟連線池並建立資料表；失敗時把連線池關掉。
     *
     * @param dialect     the SQL dialect / SQL 方言
     * @param hikari      pool settings / 連線池設定
     * @param tablePrefix validated table prefix / 已驗證的資料表前綴
     * @throws SQLException if table creation fails / 建表失敗
     */
    private SqlStorage(Dialect dialect, HikariConfig hikari, String tablePrefix) throws SQLException {
        this.dialect = dialect;
        // The table prefix is concatenated into SQL; PluginConfig already restricts it to letters, digits and _
        // table prefix 會直接拼進 SQL，PluginConfig 已限制為英數與底線
        this.texts = tablePrefix + "texts";
        this.players = tablePrefix + "players";
        hikari.setPoolName("EssentialsI18N-Hikari");
        this.dataSource = new HikariDataSource(hikari);
        try {
            createTables();
        } catch (SQLException e) {
            dataSource.close();
            throw e;
        }
    }

    /**
     * Creates the tables if they do not exist.
     * <br>資料表不存在時建立。
     *
     * @throws SQLException on database errors / 資料庫錯誤
     */
    private void createTables() throws SQLException {
        try (Connection c = dataSource.getConnection(); Statement st = c.createStatement()) {
            if (dialect == Dialect.SQLITE) {
                // WAL: readers do not block the writer
                // WAL：讀取不會阻擋寫入
                st.execute("PRAGMA journal_mode = WAL");
            }
            st.executeUpdate(dialect.createTexts(texts));
            st.executeUpdate(dialect.createPlayers(players));
        }
    }

    /**
     * See {@link I18nStorage}.
     * <br>見 {@link I18nStorage}。
     */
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
                        // Unknown source values (written by hand) are skipped
                        // 不認得的 source 值（手動寫入）略過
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
                        // A malformed UUID written by hand: skip
                        // 手動寫入的錯誤 UUID：略過
                    }
                }
            }
        }
        return new Snapshot(rows, locales);
    }

    /**
     * See {@link I18nStorage}. Written as one transaction, so a plugin's texts are saved all or nothing.
     * <br>見 {@link I18nStorage}。以單一交易寫入，一個插件的文本要嘛全部存入、要嘛都不存。
     */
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

    /**
     * See {@link I18nStorage}.
     * <br>見 {@link I18nStorage}。
     */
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

    /**
     * See {@link I18nStorage}.
     * <br>見 {@link I18nStorage}。
     */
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

    /**
     * See {@link I18nStorage}.
     * <br>見 {@link I18nStorage}。
     */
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

    /**
     * See {@link I18nStorage}.
     * <br>見 {@link I18nStorage}。
     */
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

    /**
     * See {@link I18nStorage}.
     * <br>見 {@link I18nStorage}。
     */
    @Override
    public void close() {
        dataSource.close();
    }
}

package com.sparxilium.essentialsi18n.common;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.yaml.snakeyaml.Yaml;

/**
 * Reads {@code <folder>/config.yml}, copying the default from the jar when missing. Both platforms share the format.
 * <br>讀取 {@code <資料夾>/config.yml}；不存在時從 jar 複製預設檔。兩個平台共用同一格式。
 *
 * @param defaultLocale the server default locale / 伺服器預設語言
 * @param storage       storage settings / 儲存設定
 */
public record PluginConfig(String defaultLocale, StorageConfig storage) {
    private static final String DEFAULT_RESOURCE = "/essentialsi18n/config.yml";
    // The table prefix is concatenated into SQL, so only letters, digits and _ are allowed (no injection)
    // table prefix 會直接拼進 SQL，所以只允許英數與底線（防止注入）
    private static final Pattern PREFIX = Pattern.compile("[A-Za-z0-9_]{0,32}");
    private static final Pattern DB_NAME = Pattern.compile("[A-Za-z0-9_$-]{1,64}");
    private static final Pattern HOST = Pattern.compile("[A-Za-z0-9.:\\[\\]_-]{1,253}");

    /**
     * Allowed values of {@code ssl-mode}; the value goes into the JDBC URL. The driver's {@code allow} is left out on
     * purpose: it falls back to an unencrypted connection, which an attacker on the network could force.
     * <br>{@code ssl-mode} 允許的值；這個值會放進 JDBC URL。刻意不提供 driver 的 {@code allow}：
     * 它會退回未加密連線，網路上的攻擊者可以藉此迫使連線不加密。
     */
    static final Set<String> SSL_MODES = Set.of("verify-full", "verify-ca", "trust", "disable");

    /** Where data is stored. <br>資料儲存的位置。 */
    public enum StorageType {
        /** A local SQLite file, for a single server. <br>本機 SQLite 檔案，單台伺服器使用。 */
        SQLITE,
        /** MySQL/MariaDB, shared by a proxy and several backends. <br>MySQL／MariaDB，proxy 與多台後端共用。 */
        MYSQL
    }

    /**
     * The {@code storage} section.
     * <br>{@code storage} 區段。
     *
     * @param type              sqlite or mysql / sqlite 或 mysql
     * @param storeDefaultTexts whether plugin default texts are also written to the database; when false the database
     *                          only holds administrator overrides and player languages
     *                          / 是否把插件註冊的預設文本也寫入資料庫；false 時資料庫只存管理員覆寫與玩家語言
     * @param tablePrefix       prefix of the table names / 資料表名稱前綴
     * @param mysql             MySQL settings, used only when type is mysql / MySQL 設定，只在 type 為 mysql 時使用
     */
    public record StorageConfig(StorageType type, boolean storeDefaultTexts, String tablePrefix, MysqlConfig mysql) {
    }

    /**
     * The {@code storage.mysql} section.
     * <br>{@code storage.mysql} 區段。
     *
     * @param host     database host / 資料庫主機
     * @param port     port / 連接埠
     * @param database database name / 資料庫名稱
     * @param username user / 使用者
     * @param password password; never logged / 密碼；不會寫進日誌
     * @param sslMode  one of {@link #SSL_MODES} / {@link #SSL_MODES} 其中之一
     * @param poolSize maximum connections (at least 1) / 最大連線數（至少 1）
     */
    public record MysqlConfig(String host, int port, String database, String username, String password,
                              String sslMode, int poolSize) {
        /**
         * Omits the username and password so the config can be logged safely.
         * <br>不輸出帳號與密碼，可以安全地寫進日誌。
         *
         * @return a description without credentials / 不含帳密的描述
         */
        @Override
        public String toString() {
            // Do not print the password
            // 不輸出密碼
            return "MysqlConfig[host=" + host + ", port=" + port + ", database=" + database + "]";
        }
    }

    /**
     * Loads the configuration; invalid values that could be unsafe (table prefix, database name, host) throw,
     * other invalid values fall back to defaults with a warning.
     * <br>載入設定；可能不安全的錯誤值（table prefix、資料庫名稱、主機）拋出例外，其他錯誤值記錄警告後改用預設值。
     *
     * @param dataDir the plugin data folder / 插件資料夾
     * @param logger  for warnings / 用來記錄警告
     * @return the configuration / 設定
     * @throws IOException if the file cannot be read or a value is invalid / 檔案無法讀取或值不正確
     */
    public static PluginConfig load(Path dataDir, Logger logger) throws IOException {
        Files.createDirectories(dataDir);
        Path file = dataDir.resolve("config.yml");
        if (Files.notExists(file)) {
            try (InputStream in = PluginConfig.class.getResourceAsStream(DEFAULT_RESOURCE)) {
                if (in == null) {
                    throw new IOException("Missing default config resource " + DEFAULT_RESOURCE);
                }
                Files.copy(in, file);
            }
            logger.info("Created default config at {}", file);
        }
        Map<String, Object> root;
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            // config.yml is written by the server owner, not by players
            // config.yml 由伺服器管理者撰寫，不是玩家輸入
            Object loaded = new Yaml().load(reader);
            root = loaded instanceof Map<?, ?> m ? cast(m) : Map.of();
        }
        if (root.containsKey("database") && !root.containsKey("storage")) {
            logger.warn("config.yml uses the old 'database' section, which is no longer read. "
                + "Move the settings to 'storage' (see the default config); using SQLite for now.");
        }

        String defaultLocale = Locales.normalize(str(root, "default-locale", "en_us"));
        if (defaultLocale == null) {
            logger.warn("Invalid default-locale in config.yml, using en_us");
            defaultLocale = "en_us";
        }

        Map<String, Object> storage = section(root, "storage");
        String typeName = str(storage, "type", "sqlite").trim().toUpperCase(Locale.ROOT);
        StorageType type;
        try {
            type = StorageType.valueOf(typeName);
        } catch (IllegalArgumentException e) {
            throw new IOException("Invalid storage.type in config.yml: use sqlite or mysql");
        }
        String prefix = str(storage, "table-prefix", "essentialsi18n_");
        require(PREFIX, prefix, "storage.table-prefix (letters, digits, _; max 32)");

        Map<String, Object> my = section(storage, "mysql");
        MysqlConfig mysql = new MysqlConfig(
            str(my, "host", "localhost"),
            integer(my, "port", 3306),
            str(my, "database", "minecraft"),
            str(my, "username", "root"),
            str(my, "password", ""),
            // Encrypted and verified unless changed explicitly, also when the config does not have the setting
            // 除非明確修改，否則一律加密並驗證憑證；設定檔沒有這一項時也是
            str(my, "ssl-mode", "verify-full").trim().toLowerCase(Locale.ROOT),
            Math.max(1, integer(my, "pool-size", 4)));
        if (type == StorageType.MYSQL) {
            require(DB_NAME, mysql.database(), "storage.mysql.database");
            require(HOST, mysql.host(), "storage.mysql.host");
            if (!SSL_MODES.contains(mysql.sslMode())) {
                throw new IOException("Invalid storage.mysql.ssl-mode in config.yml: use verify-full, verify-ca, trust or disable");
            }
            if (my.containsKey("use-ssl")) {
                logger.warn("storage.mysql.use-ssl is no longer read; using ssl-mode: {}. "
                    + "Remove use-ssl from config.yml and set ssl-mode instead.", mysql.sslMode());
            }
        }
        return new PluginConfig(defaultLocale,
            new StorageConfig(type, bool(storage, "store-default-texts", false), prefix, mysql));
    }

    /**
     * Throws when the value does not match.
     * <br>值不符合格式時拋出例外。
     *
     * @param pattern the allowed format / 允許的格式
     * @param value   the value / 值
     * @param name    the setting name for the error message / 錯誤訊息中的設定名稱
     * @throws IOException if it does not match / 不符合
     */
    private static void require(Pattern pattern, String value, String name) throws IOException {
        if (!pattern.matcher(value).matches()) {
            throw new IOException("Invalid " + name + " in config.yml");
        }
    }

    /**
     * A sub-section, or an empty map when missing.
     * <br>子區段；不存在時回傳空 Map。
     *
     * @param map the parent section / 上層區段
     * @param key the key / key
     * @return the section / 區段
     */
    private static Map<String, Object> section(Map<String, Object> map, String key) {
        return map.get(key) instanceof Map<?, ?> m ? cast(m) : Map.of();
    }

    /**
     * YAML map keys are strings in config.yml.
     * <br>config.yml 的 YAML key 都是字串。
     *
     * @param map the map / Map
     * @return the same map, typed / 同一個 Map，加上型別
     */
    @SuppressWarnings("unchecked")
    private static Map<String, Object> cast(Map<?, ?> map) {
        return (Map<String, Object>) map;
    }

    /**
     * A string value.
     * <br>字串值。
     *
     * @param map the section / 區段
     * @param key the key / key
     * @param def the default when missing / 不存在時的預設值
     * @return the value / 值
     */
    private static String str(Map<String, Object> map, String key, String def) {
        Object v = map.get(key);
        return v == null ? def : String.valueOf(v);
    }

    /**
     * An integer value; unparsable values fall back to the default.
     * <br>整數值；無法解析時使用預設值。
     *
     * @param map the section / 區段
     * @param key the key / key
     * @param def the default / 預設值
     * @return the value / 值
     */
    private static int integer(Map<String, Object> map, String key, int def) {
        Object v = map.get(key);
        if (v instanceof Number n) {
            return n.intValue();
        }
        try {
            return v == null ? def : Integer.parseInt(String.valueOf(v).trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }

    /**
     * A boolean value; anything other than "true" is false.
     * <br>布林值；不是「true」的都視為 false。
     *
     * @param map the section / 區段
     * @param key the key / key
     * @param def the default when missing / 不存在時的預設值
     * @return the value / 值
     */
    private static boolean bool(Map<String, Object> map, String key, boolean def) {
        Object v = map.get(key);
        return v == null ? def : Boolean.parseBoolean(String.valueOf(v).trim());
    }
}

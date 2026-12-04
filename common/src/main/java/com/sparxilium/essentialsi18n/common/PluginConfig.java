package com.sparxilium.essentialsi18n.common;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.yaml.snakeyaml.Yaml;

/** 讀取 {@code <資料夾>/config.yml}；不存在時從 jar 複製預設檔。兩個平台共用同一格式。 */
public record PluginConfig(String defaultLocale, StorageConfig storage) {
    private static final String DEFAULT_RESOURCE = "/essentialsi18n/config.yml";
    private static final Pattern PREFIX = Pattern.compile("[A-Za-z0-9_]{0,32}");
    private static final Pattern DB_NAME = Pattern.compile("[A-Za-z0-9_$-]{1,64}");
    private static final Pattern HOST = Pattern.compile("[A-Za-z0-9.:\\[\\]_-]{1,253}");

    public enum StorageType {
        /** 本機 SQLite 檔案，單台伺服器使用。 */
        SQLITE,
        /** MySQL／MariaDB，proxy 與多台後端共用。 */
        MYSQL
    }

    /**
     * @param storeDefaultTexts 是否把插件註冊的預設文本也寫入資料庫；false 時資料庫只存管理員覆寫與玩家語言
     */
    public record StorageConfig(StorageType type, boolean storeDefaultTexts, String tablePrefix, MysqlConfig mysql) {
    }

    public record MysqlConfig(String host, int port, String database, String username, String password,
                              boolean useSsl, int poolSize) {
        @Override
        public String toString() {
            // 不輸出密碼
            return "MysqlConfig[host=" + host + ", port=" + port + ", database=" + database + "]";
        }
    }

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
            bool(my, "use-ssl", false),
            Math.max(1, integer(my, "pool-size", 4)));
        if (type == StorageType.MYSQL) {
            require(DB_NAME, mysql.database(), "storage.mysql.database");
            require(HOST, mysql.host(), "storage.mysql.host");
        }
        return new PluginConfig(defaultLocale,
            new StorageConfig(type, bool(storage, "store-default-texts", false), prefix, mysql));
    }

    private static void require(Pattern pattern, String value, String name) throws IOException {
        if (!pattern.matcher(value).matches()) {
            throw new IOException("Invalid " + name + " in config.yml");
        }
    }

    private static Map<String, Object> section(Map<String, Object> map, String key) {
        return map.get(key) instanceof Map<?, ?> m ? cast(m) : Map.of();
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> cast(Map<?, ?> map) {
        return (Map<String, Object>) map;
    }

    private static String str(Map<String, Object> map, String key, String def) {
        Object v = map.get(key);
        return v == null ? def : String.valueOf(v);
    }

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

    private static boolean bool(Map<String, Object> map, String key, boolean def) {
        Object v = map.get(key);
        return v == null ? def : Boolean.parseBoolean(String.valueOf(v).trim());
    }
}

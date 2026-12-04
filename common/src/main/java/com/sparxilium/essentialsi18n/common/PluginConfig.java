package com.sparxilium.essentialsi18n.common;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.yaml.snakeyaml.Yaml;

/** 讀取 {@code <資料夾>/config.yml}；不存在時從 jar 複製預設檔。兩個平台共用同一格式。 */
public record PluginConfig(String defaultLocale, DatabaseConfig database) {
    private static final String DEFAULT_RESOURCE = "/essentialsi18n/config.yml";
    private static final Pattern PREFIX = Pattern.compile("[A-Za-z0-9_]{0,32}");
    private static final Pattern DB_NAME = Pattern.compile("[A-Za-z0-9_$-]{1,64}");
    private static final Pattern HOST = Pattern.compile("[A-Za-z0-9.:\\[\\]_-]{1,253}");

    public record DatabaseConfig(boolean enabled, String host, int port, String database, String username,
                                 String password, String tablePrefix, boolean useSsl, int poolSize) {
        @Override
        public String toString() {
            // 不輸出密碼
            return "DatabaseConfig[enabled=" + enabled + ", host=" + host + ", port=" + port
                + ", database=" + database + ", tablePrefix=" + tablePrefix + "]";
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
        String defaultLocale = Locales.normalize(str(root, "default-locale", "en_us"));
        if (defaultLocale == null) {
            logger.warn("Invalid default-locale in config.yml, using en_us");
            defaultLocale = "en_us";
        }
        Map<String, Object> db = root.get("database") instanceof Map<?, ?> m ? cast(m) : Map.of();
        DatabaseConfig dbConfig = new DatabaseConfig(
            bool(db, "enabled", false),
            str(db, "host", "localhost"),
            integer(db, "port", 3306),
            str(db, "database", "minecraft"),
            str(db, "username", "root"),
            str(db, "password", ""),
            str(db, "table-prefix", "essentialsi18n_"),
            bool(db, "use-ssl", false),
            Math.max(1, integer(db, "pool-size", 4)));
        if (dbConfig.enabled()) {
            require(PREFIX, dbConfig.tablePrefix(), "database.table-prefix (letters, digits, _; max 32)");
            require(DB_NAME, dbConfig.database(), "database.database");
            require(HOST, dbConfig.host(), "database.host");
        }
        return new PluginConfig(defaultLocale, dbConfig);
    }

    private static void require(Pattern pattern, String value, String name) throws IOException {
        if (!pattern.matcher(value).matches()) {
            throw new IOException("Invalid " + name + " in config.yml");
        }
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

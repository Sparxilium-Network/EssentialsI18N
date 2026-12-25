package com.sparxilium.essentialsi18n.common;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Normalisation and validation of locale codes, namespaces and keys. These rules also keep every value
 * stored in the database to a safe, bounded format.
 * <br>語言代碼、namespace、key 的正規化與驗證。這些規則也讓寫入資料庫的值保持安全、長度有限的格式。
 */
public final class Locales {
    // e.g. en, en_us, zh_tw, es_419, zlm_arab, enws
    // 例如 en、en_us、zh_tw、es_419、zlm_arab、enws
    private static final Pattern LOCALE = Pattern.compile("[a-z]{2,4}(_[a-z0-9]{2,8})?");
    private static final Pattern NAMESPACE = Pattern.compile("[a-z0-9_.-]{1,64}");
    // 191 = the longest utf8mb4 VARCHAR that still fits in a MySQL index
    // 191 = 仍能放進 MySQL 索引的最長 utf8mb4 VARCHAR
    private static final Pattern KEY = Pattern.compile("[A-Za-z0-9_.-]{1,191}");

    private Locales() {
    }

    /**
     * Converts to lowercase with underscores ({@code en-US} → {@code en_us}).
     * <br>轉成小寫底線格式（{@code en-US} → {@code en_us}）。
     *
     * @param locale the locale code, may be null / 語言代碼，可為 null
     * @return the normalised code, or null when null or malformed / 正規化後的代碼；null 或格式不正確時回傳 null
     */
    public static String normalize(String locale) {
        if (locale == null) {
            return null;
        }
        String s = locale.trim().replace('-', '_').toLowerCase(Locale.ROOT);
        return LOCALE.matcher(s).matches() ? s : null;
    }

    /**
     * Same as {@link #normalize(String)} for a Java {@link Locale} (e.g. a client locale).
     * <br>同 {@link #normalize(String)}，用於 Java {@link Locale}（例如客戶端語言）。
     *
     * @param locale the locale, may be null / 語言，可為 null
     * @return the normalised code, or null / 正規化後的代碼，或 null
     */
    public static String normalize(Locale locale) {
        if (locale == null) {
            return null;
        }
        // Not toString(): with a script it gives "zlm__#Arab". Velocity parses the client's zlm_arab that way
        // 不用 toString()：有文字系統時會變成「zlm__#Arab」，Velocity 會把客戶端的 zlm_arab 解析成這樣
        String region = locale.getCountry().isEmpty() ? locale.getScript() : locale.getCountry();
        return normalize(region.isEmpty() ? locale.getLanguage() : locale.getLanguage() + '_' + region);
    }

    /**
     * Normalises a locale code or throws.
     * <br>正規化語言代碼，格式不正確時拋出例外。
     *
     * @param locale the locale code / 語言代碼
     * @return the normalised code / 正規化後的代碼
     * @throws IllegalArgumentException if malformed / 格式不正確
     */
    public static String requireLocale(String locale) {
        String n = normalize(locale);
        if (n == null) {
            throw new IllegalArgumentException("Invalid locale: " + locale);
        }
        return n;
    }

    /**
     * Whether the namespace is valid: lowercase letters, digits and {@code _ . -}, 1–64 characters.
     * <br>namespace 是否合法：小寫英數與 {@code _ . -}，1～64 字元。
     *
     * @param namespace the namespace, may be null / namespace，可為 null
     * @return whether it is valid / 是否合法
     */
    public static boolean isNamespace(String namespace) {
        return namespace != null && NAMESPACE.matcher(namespace).matches();
    }

    /**
     * Whether the key is valid: letters, digits and {@code _ . -}, 1–191 characters (case-sensitive).
     * <br>key 是否合法：英數與 {@code _ . -}，1～191 字元（區分大小寫）。
     *
     * @param key the key, may be null / key，可為 null
     * @return whether it is valid / 是否合法
     */
    public static boolean isKey(String key) {
        return key != null && KEY.matcher(key).matches();
    }

    /**
     * Throws when the namespace is invalid.
     * <br>namespace 不合法時拋出例外。
     *
     * @param namespace the namespace / namespace
     * @throws IllegalArgumentException if invalid / 不合法
     */
    public static void requireNamespace(String namespace) {
        if (!isNamespace(namespace)) {
            throw new IllegalArgumentException("Invalid namespace: " + namespace);
        }
    }

    /**
     * Throws when the key is invalid.
     * <br>key 不合法時拋出例外。
     *
     * @param key the key / key
     * @throws IllegalArgumentException if invalid / 不合法
     */
    public static void requireKey(String key) {
        if (!isKey(key)) {
            throw new IllegalArgumentException("Invalid key: " + key);
        }
    }
}

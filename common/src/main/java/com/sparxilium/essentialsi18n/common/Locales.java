package com.sparxilium.essentialsi18n.common;

import java.util.Locale;
import java.util.regex.Pattern;

/** 語言代碼、namespace、key 的正規化與驗證。 */
public final class Locales {
    private static final Pattern LOCALE = Pattern.compile("[a-z]{2,3}(_[a-z0-9]{2,8})?");
    private static final Pattern NAMESPACE = Pattern.compile("[a-z0-9_.-]{1,64}");
    private static final Pattern KEY = Pattern.compile("[A-Za-z0-9_.-]{1,191}");

    private Locales() {
    }

    /** 轉成小寫底線格式；格式不正確時回傳 null。 */
    public static String normalize(String locale) {
        if (locale == null) {
            return null;
        }
        String s = locale.trim().replace('-', '_').toLowerCase(Locale.ROOT);
        return LOCALE.matcher(s).matches() ? s : null;
    }

    public static String normalize(Locale locale) {
        return locale == null ? null : normalize(locale.toString());
    }

    public static String requireLocale(String locale) {
        String n = normalize(locale);
        if (n == null) {
            throw new IllegalArgumentException("Invalid locale: " + locale);
        }
        return n;
    }

    public static boolean isNamespace(String namespace) {
        return namespace != null && NAMESPACE.matcher(namespace).matches();
    }

    public static boolean isKey(String key) {
        return key != null && KEY.matcher(key).matches();
    }

    public static void requireNamespace(String namespace) {
        if (!isNamespace(namespace)) {
            throw new IllegalArgumentException("Invalid namespace: " + namespace);
        }
    }

    public static void requireKey(String key) {
        if (!isKey(key)) {
            throw new IllegalArgumentException("Invalid key: " + key);
        }
    }
}

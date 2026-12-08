package com.sparxilium.essentialsi18n.common;

import com.sparxilium.essentialsi18n.api.I18n;
import com.sparxilium.essentialsi18n.api.Messages;
import java.util.Map;
import java.util.Optional;
import net.kyori.adventure.text.Component;

/**
 * Implementation of {@link Messages}: forwards each call to {@link I18n} with the namespace filled in.
 * <br>{@link Messages} 的實作：把呼叫轉給 {@link I18n} 並帶入 namespace。
 *
 * @param i18n      the underlying service / 底層服務
 * @param namespace the bound namespace / 綁定的 namespace
 */
record NamespacedMessages(I18n i18n, String namespace) implements Messages {

    /**
     * Validates the namespace up front, so a typo fails at startup rather than on first lookup.
     * <br>建立時就檢查 namespace，打錯會在啟動時失敗，而不是第一次查詢時。
     */
    NamespacedMessages {
        Locales.requireNamespace(namespace);
    }

    @Override
    public Messages registerDefaults(String locale, Map<String, String> texts) {
        i18n.registerDefaults(namespace, locale, texts);
        return this;
    }

    @Override
    public Messages registerResources(Class<?> anchor, String directory) {
        // Locale → texts, one entry per language file found
        // 語言 → 文本，每個找到的語言檔一筆
        LangResources.load(anchor, directory).forEach(this::registerDefaults);
        return this;
    }

    @Override
    public Messages registerResources(Class<?> anchor, String directory, String... locales) {
        // An empty list would silently register nothing; the no-locale overload auto-discovers instead
        // 空清單會什麼都不註冊；要自動尋找請用不帶語言的版本
        if (locales.length == 0) {
            throw new IllegalArgumentException("No locales given");
        }
        LangResources.load(anchor, directory, locales).forEach(this::registerDefaults);
        return this;
    }

    @Override
    public Optional<String> raw(String locale, String key) {
        return i18n.raw(locale, namespace, key);
    }

    @Override
    public String text(String locale, String key, Object... args) {
        return i18n.text(locale, namespace, key, args);
    }

    @Override
    public Component component(String locale, String key, Object... args) {
        return i18n.component(locale, namespace, key, args);
    }
}

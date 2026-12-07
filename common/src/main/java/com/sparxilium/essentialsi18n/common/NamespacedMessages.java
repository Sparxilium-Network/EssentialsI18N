package com.sparxilium.essentialsi18n.common;

import com.sparxilium.essentialsi18n.api.I18n;
import com.sparxilium.essentialsi18n.api.Messages;
import java.util.Map;
import java.util.Optional;
import net.kyori.adventure.text.Component;

/** {@link Messages} 的實作：把呼叫轉給 {@link I18n} 並帶入 namespace。 */
record NamespacedMessages(I18n i18n, String namespace) implements Messages {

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
        LangResources.load(anchor, directory).forEach(this::registerDefaults);
        return this;
    }

    @Override
    public Messages registerResources(Class<?> anchor, String directory, String... locales) {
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

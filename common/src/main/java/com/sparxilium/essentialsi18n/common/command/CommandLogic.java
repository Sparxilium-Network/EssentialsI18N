package com.sparxilium.essentialsi18n.common.command;

import com.sparxilium.essentialsi18n.common.BuiltinTexts;
import com.sparxilium.essentialsi18n.common.I18nService;
import com.sparxilium.essentialsi18n.common.Locales;
import java.util.UUID;

/**
 * /lang 與 /i18n 的實際邏輯，Paper 與 Velocity 共用；各平台只負責建立 Brigadier 指令樹與權限檢查。
 * 參數格式由 Brigadier 的 word() 限制，這裡再驗證一次。
 */
public final class CommandLogic {
    public static final String AUTO = "auto";

    private final I18nService i18n;

    public CommandLogic(I18nService i18n) {
        this.i18n = i18n;
    }

    private String localeOf(Sender sender) {
        UUID id = sender.uniqueId();
        return id == null ? i18n.defaultLocale() : i18n.localeOf(id);
    }

    private void send(Sender sender, String key, Object... args) {
        sender.sendMessage(i18n.component(localeOf(sender), BuiltinTexts.NAMESPACE, key, args));
    }

    /** /hello、/vhello */
    public void hello(Sender sender, String key, String name) {
        send(sender, key, name);
    }

    /** /lang（無參數）：顯示目前語言與可用語言。 */
    public void showLang(Sender sender, String label) {
        UUID id = sender.uniqueId();
        String locale = localeOf(sender);
        String loc = locale;
        boolean isChosen = id != null && i18n.chosenLocale(id).isPresent();
        String source = i18n.text(loc, BuiltinTexts.NAMESPACE, isChosen ? "lang.source.chosen" : "lang.source.auto");
        send(sender, "lang.current", locale, source);
        send(sender, "lang.available", String.join(", ", i18n.availableLocales()), label);
    }

    /** /lang <語言|auto> */
    public void setLang(Sender sender, String value) {
        UUID id = sender.uniqueId();
        if (id == null) {
            send(sender, "lang.console");
            return;
        }
        if (AUTO.equalsIgnoreCase(value)) {
            i18n.setChosenLocale(id, null);
            send(sender, "lang.cleared");
            return;
        }
        String locale = Locales.normalize(value);
        if (locale == null || !i18n.availableLocales().contains(locale)) {
            send(sender, "lang.unknown", value, String.join(", ", i18n.availableLocales()));
            return;
        }
        i18n.setChosenLocale(id, locale);
        // 用新語言回覆
        send(sender, "lang.set", locale);
    }

    public void reload(Sender sender) {
        if (!i18n.persistent()) {
            send(sender, "admin.reload-memory");
            return;
        }
        i18n.reload().whenComplete((result, error) -> {
            if (error != null) {
                Throwable cause = error.getCause() != null ? error.getCause() : error;
                send(sender, "admin.failed", String.valueOf(cause.getMessage()));
            } else {
                send(sender, "admin.reloaded", result.texts(), result.players());
            }
        });
    }

    public void get(Sender sender, String namespace, String key, String locale) {
        String loc = Locales.normalize(locale);
        if (!valid(namespace, key, loc)) {
            send(sender, "admin.invalid");
            return;
        }
        String id = namespace + ":" + key;
        i18n.exact(loc, namespace, key).ifPresentOrElse(
            text -> send(sender, "admin.get", id, loc, text),
            () -> send(sender, "admin.get-none", id, loc));
    }

    public void set(Sender sender, String namespace, String key, String locale, String text) {
        String loc = Locales.normalize(locale);
        if (!valid(namespace, key, loc)) {
            send(sender, "admin.invalid");
            return;
        }
        i18n.setCustom(namespace, key, loc, text);
        send(sender, "admin.set", namespace + ":" + key, loc);
    }

    public void reset(Sender sender, String namespace, String key, String locale) {
        String loc = Locales.normalize(locale);
        if (!valid(namespace, key, loc)) {
            send(sender, "admin.invalid");
            return;
        }
        boolean existed = i18n.resetCustom(namespace, key, loc);
        send(sender, existed ? "admin.reset" : "admin.reset-none", namespace + ":" + key, loc);
    }

    private static boolean valid(String namespace, String key, String locale) {
        return locale != null && Locales.isNamespace(namespace) && Locales.isKey(key);
    }
}

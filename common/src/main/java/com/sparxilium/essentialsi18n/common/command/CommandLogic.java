package com.sparxilium.essentialsi18n.common.command;

import com.sparxilium.essentialsi18n.common.BuiltinTexts;
import com.sparxilium.essentialsi18n.common.I18nService;
import com.sparxilium.essentialsi18n.common.Locales;
import java.util.UUID;

/**
 * The actual behaviour of /lang and /i18n, shared by Paper and Velocity; each platform only builds the Brigadier
 * tree and checks permissions. Argument formats are limited by Brigadier's word() and validated again here.
 * <br>/lang 與 /i18n 的實際邏輯，Paper 與 Velocity 共用；各平台只負責建立 Brigadier 指令樹與權限檢查。
 * 參數格式由 Brigadier 的 word() 限制，這裡再驗證一次。
 */
public final class CommandLogic {
    /** {@code /lang auto}: clear the choice and use the client language. <br>{@code /lang auto}：清除選擇，改用客戶端語言。 */
    public static final String AUTO = "auto";

    private final I18nService i18n;

    /**
     * Creates the command logic.
     * <br>建立指令邏輯。
     *
     * @param i18n the service / 服務
     */
    public CommandLogic(I18nService i18n) {
        this.i18n = i18n;
    }

    /**
     * The sender's language; console uses the default.
     * <br>執行者的語言；console 用預設語言。
     *
     * @param sender the sender / 執行者
     * @return the locale / 語言代碼
     */
    private String localeOf(Sender sender) {
        UUID id = sender.uniqueId();
        return id == null ? i18n.defaultLocale() : i18n.localeOf(id);
    }

    /**
     * Sends a built-in text in the sender's language.
     * <br>以執行者的語言送出內建文本。
     *
     * @param sender the sender / 執行者
     * @param key    a key of {@link BuiltinTexts} / {@link BuiltinTexts} 的 key
     * @param args   positional arguments / 位置參數
     */
    private void send(Sender sender, String key, Object... args) {
        sender.sendMessage(i18n.component(localeOf(sender), BuiltinTexts.NAMESPACE, key, args));
    }

    /**
     * /lang (no argument): shows the current and available languages.
     * <br>/lang（無參數）：顯示目前語言與可用語言。
     *
     * @param sender the sender / 執行者
     * @param label  the command name for the hint ({@code lang} or {@code vlang}) / 提示裡的指令名稱（{@code lang} 或 {@code vlang}）
     */
    public void showLang(Sender sender, String label) {
        UUID id = sender.uniqueId();
        String locale = localeOf(sender);
        String loc = locale;
        boolean isChosen = id != null && i18n.chosenLocale(id).isPresent();
        String source = i18n.text(loc, BuiltinTexts.NAMESPACE, isChosen ? "lang.source.chosen" : "lang.source.auto");
        if (i18n.availableLocales().contains(locale)) {
            send(sender, "lang.current", locale, source);
        } else {
            // e.g. a zh_hk client: no texts in that language, so the default language is shown
            // 例如客戶端是 zh_hk：沒有該語言的文本，實際顯示預設語言
            send(sender, "lang.current-fallback", locale, i18n.defaultLocale());
        }
        send(sender, "lang.available", String.join(", ", i18n.availableLocales()), label);
    }

    /**
     * /lang &lt;locale|auto&gt;: chooses a language; only languages that have texts are accepted.
     * <br>/lang &lt;語言|auto&gt;：選擇語言；只接受目前有文本的語言。
     *
     * @param sender the sender; must be a player / 執行者；必須是玩家
     * @param value  the locale or {@code auto} / 語言代碼或 {@code auto}
     */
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
        // Reply in the new language (setChosenLocale updates the cache immediately)
        // 用新語言回覆（setChosenLocale 會立即更新快取）
        send(sender, "lang.set", locale);
    }

    /**
     * /i18n reload: re-reads everything from the database in the background and reports the counts.
     * <br>/i18n reload：在背景從資料庫重新讀取全部，完成後回報筆數。
     *
     * @param sender the sender / 執行者
     */
    public void reload(Sender sender) {
        if (!i18n.persistent()) {
            send(sender, "admin.reload-memory");
            return;
        }
        i18n.reload().whenComplete((result, error) -> {
            if (error != null) {
                // Unwrap the CompletionException to show the real reason
                // 拆開 CompletionException，顯示真正的原因
                Throwable cause = error.getCause() != null ? error.getCause() : error;
                send(sender, "admin.failed", String.valueOf(cause.getMessage()));
            } else {
                send(sender, "admin.reloaded", result.texts(), result.players());
            }
        });
    }

    /**
     * /i18n get: shows the text exactly as stored for that locale (no fallback to the default locale).
     * <br>/i18n get：顯示該語言實際存的文本（不回退到預設語言）。
     *
     * @param sender    the sender / 執行者
     * @param namespace the namespace / namespace
     * @param key       the key / key
     * @param locale    the locale / 語言代碼
     */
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

    /**
     * /i18n set: saves an administrator override; takes effect immediately on this server.
     * <br>/i18n set：儲存管理員覆寫；在這台伺服器立即生效。
     *
     * @param sender    the sender / 執行者
     * @param namespace the namespace / namespace
     * @param key       the key / key
     * @param locale    the locale / 語言代碼
     * @param text      the MiniMessage text / MiniMessage 文本
     */
    public void set(Sender sender, String namespace, String key, String locale, String text) {
        String loc = Locales.normalize(locale);
        if (!valid(namespace, key, loc)) {
            send(sender, "admin.invalid");
            return;
        }
        i18n.setCustom(namespace, key, loc, text);
        send(sender, "admin.set", namespace + ":" + key, loc);
    }

    /**
     * /i18n reset: removes the administrator override, back to the plugin default.
     * <br>/i18n reset：移除管理員覆寫，恢復插件預設。
     *
     * @param sender    the sender / 執行者
     * @param namespace the namespace / namespace
     * @param key       the key / key
     * @param locale    the locale / 語言代碼
     */
    public void reset(Sender sender, String namespace, String key, String locale) {
        String loc = Locales.normalize(locale);
        if (!valid(namespace, key, loc)) {
            send(sender, "admin.invalid");
            return;
        }
        boolean existed = i18n.resetCustom(namespace, key, loc);
        send(sender, existed ? "admin.reset" : "admin.reset-none", namespace + ":" + key, loc);
    }

    /**
     * Whether all three values have a valid format (locale already normalised; null = invalid).
     * <br>三個值的格式是否都正確（locale 已正規化；null 表示不正確）。
     *
     * @param namespace the namespace / namespace
     * @param key       the key / key
     * @param locale    the normalised locale / 正規化後的語言代碼
     * @return whether valid / 是否正確
     */
    private static boolean valid(String namespace, String key, String locale) {
        return locale != null && Locales.isNamespace(namespace) && Locales.isKey(key);
    }
}

package com.sparxilium.essentialsi18n.api;

import java.io.InputStream;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.identity.Identity;
import net.kyori.adventure.text.Component;

/**
 * The multilingual service provided by EssentialsI18N. Get it with {@link EssentialsI18NProvider#get()}.
 * <br>EssentialsI18N 對外提供的多語系服務。透過 {@link EssentialsI18NProvider#get()} 取得。
 *
 * <p>A text is identified by namespace (the plugin name in lowercase is recommended) + key + locale. Content uses
 * <a href="https://docs.papermc.io/adventure/minimessage/format">MiniMessage</a>; arguments are positional
 * {@code {0}}, {@code {1}}…, or named such as {@code {player}} via {@link Arg}, and both can be mixed.
 * Arguments are inserted as plain text (or as a {@link Component}) and never parsed as formatting tags,
 * so player input is safe to pass.
 * <br>文本以 namespace（建議用插件名稱小寫）＋ key ＋ 語言代碼識別，內容使用 MiniMessage 格式，
 * 參數以位置 {@code {0}}、{@code {1}}…，或以 {@link Arg} 具名代入 {@code {player}} 這類參數，兩者可混用。
 * 參數會當成純文字（或 {@link Component}）插入，不會被解析成格式標籤，因此可以放心代入玩家輸入的內容。
 *
 * <p>Locale codes are always normalised to lowercase with underscores, such as {@code en_us} and {@code zh_tw}.
 * <br>語言代碼一律正規化為小寫底線格式，例如 {@code en_us}、{@code zh_tw}。
 *
 * <p>All lookups read only the in-memory cache and may be called from any thread.
 * <br>所有查詢都只讀記憶體快取，可在任何執行緒呼叫。
 *
 * <p>Most plugins should get a {@link Messages} with {@link #namespace(String)}, so the namespace is not passed every time:
 * <br>一般插件建議用 {@link #namespace(String)} 取得 {@link Messages}，之後不必每次傳 namespace：
 * <pre>{@code
 * Messages msg = EssentialsI18NProvider.get().namespace("myplugin");
 * msg.registerResources(MyPlugin.class, "lang");   // lang/en_us.json, lang/zh_tw.yml… in the jar / jar 內的語言檔
 * msg.send(sender, "welcome", Arg.of("player", sender.getName()));   // in the sender's language / 以 sender 的語言送出
 * }</pre>
 */
public interface I18n {

    /**
     * The server's default locale, used when a text is missing in the player's language.
     * <br>伺服器預設語言，查不到玩家語言的文本時使用。
     *
     * @return the default locale, e.g. {@code en_us} / 預設語言代碼，例如 {@code en_us}
     */
    String defaultLocale();

    /**
     * Locales used by any text at the moment (including the default locale).
     * <br>目前任何文本有使用到的語言代碼（含預設語言）。
     *
     * @return the locale codes / 語言代碼集合
     */
    Set<String> availableLocales();

    /**
     * Registers the plugin's own default texts, usually in onEnable.
     * <br>註冊插件自己的預設文本，通常在 onEnable 呼叫。
     *
     * <p>Only "default" texts are written; texts overridden by an administrator are not affected.
     * Nothing is written to the database when the content is unchanged.
     * <br>只會寫入「預設」文本；管理員覆寫過的文本不受影響。內容與資料庫相同時不會寫入資料庫。
     *
     * @param namespace lowercase letters, digits and {@code _ - .}, at most 64 characters
     *                  / 小寫英數與 {@code _ - .}，最長 64 字元
     * @param locale    the locale, e.g. {@code en_us} / 語言代碼，例如 {@code en_us}
     * @param texts     key → MiniMessage text; keys are letters, digits and {@code _ - .}, at most 191 characters
     *                  / key → MiniMessage 文本；key 為英數與 {@code _ - .}，最長 191 字元
     * @throws IllegalArgumentException if the namespace, locale or a key is malformed / namespace、語言或 key 格式不正確
     */
    void registerDefaults(String namespace, String locale, Map<String, String> texts);

    /**
     * Registers default texts from YAML (UTF-8); same effect as {@link #registerDefaults(String, String, Map)}.
     * <br>從 YAML（UTF-8）註冊預設文本，效果同 {@link #registerDefaults(String, String, Map)}。
     *
     * <p>The format is {@code key: "<gold>text"}; nested maps are joined with {@code .} ({@code menu: {title: …}} →
     * {@code menu.title}); lists are joined into one text with newlines. Does not close {@code yaml}.
     * <br>格式為 {@code key: "<gold>文本"}；巢狀的對應會以 {@code .} 接成 key（{@code menu: {title: …}} →
     * {@code menu.title}）；清單會以換行接成一段文本。不會關閉 {@code yaml}。
     *
     * @param namespace see {@link #registerDefaults(String, String, Map)} / 見 {@link #registerDefaults(String, String, Map)}
     * @param locale    the locale, e.g. {@code en_us} / 語言代碼，例如 {@code en_us}
     * @param yaml      UTF-8 YAML content / UTF-8 的 YAML 內容
     * @throws IllegalArgumentException if the YAML, namespace, locale or a key is invalid / YAML 格式、namespace、語言或 key 不正確
     */
    void registerDefaults(String namespace, String locale, InputStream yaml);

    /**
     * Returns a {@link Messages} bound to a namespace, so later registrations and lookups need no namespace.
     * <br>取得綁定 namespace 的 {@link Messages}，之後的註冊與查詢都不必再傳 namespace。
     *
     * @param namespace see {@link #registerDefaults(String, String, Map)} / 見 {@link #registerDefaults(String, String, Map)}
     * @return the bound messages; cheap, keep it in a field / 綁定後的 Messages；建立成本低，可存成欄位
     * @throws IllegalArgumentException if the namespace is malformed / namespace 格式不正確
     */
    Messages namespace(String namespace);

    /**
     * The player's language: chosen by the player → client language → server default. There may be no texts in the
     * client language; lookups then fall back to the default locale.
     * <br>玩家的語言：玩家自選 → 客戶端語言 → 伺服器預設。客戶端語言不一定有文本，這時查詢會回退到預設語言。
     *
     * @param playerId the player's UUID; the player may be offline / 玩家 UUID；玩家可以不在線
     * @return the locale code / 語言代碼
     */
    String localeOf(UUID playerId);

    /**
     * The language of any {@link Audience} (player, console…): one with {@link Identity#UUID} (a player) uses
     * {@link #localeOf(UUID)}; others (console etc.) use the server default.
     * <br>任何 {@link Audience}（玩家、console…）的語言：帶有 {@link Identity#UUID} 的（玩家）用
     * {@link #localeOf(UUID)}，其他（console 等）用伺服器預設語言。
     *
     * @param audience a player, console or other audience / 玩家、console 或其他對象
     * @return the locale code / 語言代碼
     */
    default String localeOf(Audience audience) {
        return audience.get(Identity.UUID).map(this::localeOf).orElseGet(this::defaultLocale);
    }

    /**
     * The language the player chose with /lang.
     * <br>玩家用 /lang 自選的語言。
     *
     * @param playerId the player's UUID / 玩家 UUID
     * @return the chosen locale, or empty when none was chosen / 自選的語言；沒選過時為空
     */
    Optional<String> chosenLocale(UUID playerId);

    /**
     * Sets the player's chosen language; {@code null} clears it so the client language is used. Takes effect
     * immediately and the database is updated in the background; several changes in a short time are merged into one
     * write, and a failed write is retried.
     * <br>設定玩家自選語言；{@code null} 表示清除，改用客戶端語言。立即生效，資料庫在背景更新；
     * 短時間內多次變更會合併成一次寫入，寫入失敗會重試。
     *
     * @param playerId the player's UUID / 玩家 UUID
     * @param locale   the locale, or {@code null} to clear / 語言代碼；{@code null} 表示清除
     * @return completes when this or a newer choice is saved (immediately without a database); completes exceptionally
     *         when an attempt fails, although it is still retried
     *         / 這次或更新的選擇存進資料庫後完成（沒有資料庫時立即完成）；嘗試失敗時以例外完成，但仍會重試
     */
    CompletableFuture<Void> setChosenLocale(UUID playerId, String locale);

    /**
     * The raw text without arguments filled in. Tries the given locale, then the default locale.
     * <br>取得未代入參數的原始文本。依序嘗試指定語言、預設語言。
     *
     * @param locale    the locale / 語言代碼
     * @param namespace the namespace / namespace
     * @param key       the key / key
     * @return the MiniMessage text, or empty when neither locale has it / MiniMessage 文本；兩種語言都沒有時為空
     */
    Optional<String> raw(String locale, String namespace, String key);

    /**
     * Plain text (formatting removed) in the given locale.
     * <br>指定語言的純文字（已移除格式）。
     *
     * @param locale    the locale / 語言代碼
     * @param namespace the namespace / namespace
     * @param key       the key / key
     * @param args      positional values and/or {@link Arg} / 位置參數與／或 {@link Arg}
     * @return the text, or {@code namespace:key} when not found / 文本；查不到時回傳 {@code namespace:key}
     */
    String text(String locale, String namespace, String key, Object... args);

    /**
     * The Component in the given locale.
     * <br>指定語言的 Component。
     *
     * @param locale    the locale / 語言代碼
     * @param namespace the namespace / namespace
     * @param key       the key / key
     * @param args      positional values and/or {@link Arg} / 位置參數與／或 {@link Arg}
     * @return the component, or a text component {@code namespace:key} when not found
     *         / Component；查不到時回傳內容為 {@code namespace:key} 的文字
     */
    Component component(String locale, String namespace, String key, Object... args);

    /**
     * Plain text in the player's language (see {@link #localeOf(UUID)}).
     * <br>以玩家的語言（見 {@link #localeOf(UUID)}）取得純文字。
     *
     * @param playerId  the player's UUID / 玩家 UUID
     * @param namespace the namespace / namespace
     * @param key       the key / key
     * @param args      positional values and/or {@link Arg} / 位置參數與／或 {@link Arg}
     * @return the text / 文本
     */
    default String text(UUID playerId, String namespace, String key, Object... args) {
        return text(localeOf(playerId), namespace, key, args);
    }

    /**
     * The Component in the player's language (see {@link #localeOf(UUID)}).
     * <br>以玩家的語言（見 {@link #localeOf(UUID)}）取得 Component。
     *
     * @param playerId  the player's UUID / 玩家 UUID
     * @param namespace the namespace / namespace
     * @param key       the key / key
     * @param args      positional values and/or {@link Arg} / 位置參數與／或 {@link Arg}
     * @return the component / Component
     */
    default Component component(UUID playerId, String namespace, String key, Object... args) {
        return component(localeOf(playerId), namespace, key, args);
    }

    /**
     * Plain text in the audience's language (see {@link #localeOf(Audience)}).
     * <br>以 audience 的語言（見 {@link #localeOf(Audience)}）取得純文字。
     *
     * @param audience  a player, console or other audience / 玩家、console 或其他對象
     * @param namespace the namespace / namespace
     * @param key       the key / key
     * @param args      positional values and/or {@link Arg} / 位置參數與／或 {@link Arg}
     * @return the text / 文本
     */
    default String text(Audience audience, String namespace, String key, Object... args) {
        return text(localeOf(audience), namespace, key, args);
    }

    /**
     * The Component in the audience's language (see {@link #localeOf(Audience)}).
     * <br>以 audience 的語言（見 {@link #localeOf(Audience)}）取得 Component。
     *
     * @param audience  a player, console or other audience / 玩家、console 或其他對象
     * @param namespace the namespace / namespace
     * @param key       the key / key
     * @param args      positional values and/or {@link Arg} / 位置參數與／或 {@link Arg}
     * @return the component / Component
     */
    default Component component(Audience audience, String namespace, String key, Object... args) {
        return component(localeOf(audience), namespace, key, args);
    }

    /**
     * Sends a message in the audience's language. Groups (such as Paper's {@code Server} or {@code World}, or
     * {@link Audience#audience(Audience...)}) are split, so every member gets the version in their own language.
     * <br>以 audience 的語言送出訊息。群組（例如 Paper 的 {@code Server}、{@code World}，或
     * {@link Audience#audience(Audience...)}）會拆開，每個成員各自收到自己語言的版本。
     *
     * @param audience  a player, console or group / 玩家、console 或群組
     * @param namespace the namespace / namespace
     * @param key       the key / key
     * @param args      positional values and/or {@link Arg} / 位置參數與／或 {@link Arg}
     */
    default void send(Audience audience, String namespace, String key, Object... args) {
        // forEachAudience visits each member of a group (or the audience itself when it is not a group)
        // forEachAudience 逐一走訪群組成員（不是群組時就是它自己）
        audience.forEachAudience(member -> member.sendMessage(component(member, namespace, key, args)));
    }
}

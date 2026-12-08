package com.sparxilium.essentialsi18n.api;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;

/**
 * An {@link I18n} bound to one namespace, obtained with {@link I18n#namespace(String)}. The methods are the same
 * as {@link I18n} without the namespace parameter. It can be kept in a field and used from any thread.
 * <br>綁定單一 namespace 的 {@link I18n}，以 {@link I18n#namespace(String)} 取得。
 * 方法與 {@link I18n} 相同，只是不必傳 namespace。可以存成欄位重複使用，可在任何執行緒呼叫。
 *
 * <pre>{@code
 * Messages msg = EssentialsI18NProvider.get().namespace("myplugin");
 * msg.registerResources(MyPlugin.class, "lang");
 * msg.send(player, "balance", 100);
 * }</pre>
 */
public interface Messages {

    /**
     * The bound namespace.
     * <br>綁定的 namespace。
     *
     * @return the namespace / namespace
     */
    String namespace();

    /**
     * The underlying {@link I18n}.
     * <br>底層的 {@link I18n}。
     *
     * @return the service / 服務
     */
    I18n i18n();

    /**
     * Registers default texts, see {@link I18n#registerDefaults(String, String, Map)}.
     * <br>註冊預設文本，見 {@link I18n#registerDefaults(String, String, Map)}。
     *
     * @param locale the locale, e.g. {@code en_us} / 語言代碼，例如 {@code en_us}
     * @param texts  key → MiniMessage text / key → MiniMessage 文本
     * @return this, for chaining / this，方便串接
     * @throws IllegalArgumentException if the locale or a key is malformed / 語言或 key 格式不正確
     */
    Messages registerDefaults(String locale, Map<String, String> texts);

    /**
     * Registers default texts from a resource folder in the jar: {@code <directory>/<locale>.yml} or {@code .json},
     * e.g. {@code lang/en_us.json}, {@code lang/zh_tw.yml}. For YAML see
     * {@link I18n#registerDefaults(String, String, java.io.InputStream)}; JSON is
     * {@code {"key": "text", "menu.title": "text"}} with flat dotted keys or nested objects, arrays joined with newlines.
     * <br>從 jar 內的資源資料夾註冊預設文本：{@code <directory>/<語言代碼>.yml} 或 {@code .json}，例如
     * {@code lang/en_us.json}、{@code lang/zh_tw.yml}。YAML 格式見 {@link I18n#registerDefaults(String, String, java.io.InputStream)}；
     * JSON 為 {@code {"key": "文本", "menu.title": "文本"}}，可寫平面的點號 key 或巢狀物件，陣列以換行接成一段文本。
     *
     * <p>Every {@code .yml}/{@code .json} in the folder whose file name is a locale code is found automatically;
     * other files are skipped. Having both .yml and .json for the same locale throws.
     * <br>會自動找出資料夾內所有檔名為語言代碼的 {@code .yml}／{@code .json}；檔名不是語言代碼的檔案會略過。
     * 同一語言同時有 .yml 與 .json 時拋出例外。
     *
     * @param anchor    any class in the plugin jar (usually the main class), used to locate the jar and ClassLoader
     *                  / 插件 jar 內的任一類別（通常是主類別），用來找到 jar 與 ClassLoader
     * @param directory the resource folder, e.g. {@code "lang"} / 資源資料夾，例如 {@code "lang"}
     * @return this, for chaining / this，方便串接
     * @throws IllegalArgumentException if no language file is found or a file is invalid / 找不到任何語言檔，或檔案內容不正確
     */
    Messages registerResources(Class<?> anchor, String directory);

    /**
     * Same as {@link #registerResources(Class, String)} but loads only the given locales; throws when any file is missing.
     * <br>同 {@link #registerResources(Class, String)}，但只載入指定的語言；任一語言檔不存在時拋出例外。
     *
     * @param anchor    any class in the plugin jar / 插件 jar 內的任一類別
     * @param directory the resource folder / 資源資料夾
     * @param locales   the locales to load, e.g. {@code "en_us", "zh_tw"} / 要載入的語言，例如 {@code "en_us", "zh_tw"}
     * @return this, for chaining / this，方便串接
     * @throws IllegalArgumentException if a file is missing or invalid / 語言檔不存在或內容不正確
     */
    Messages registerResources(Class<?> anchor, String directory, String... locales);

    /**
     * See {@link I18n#raw(String, String, String)}.
     * <br>見 {@link I18n#raw(String, String, String)}。
     *
     * @param locale the locale / 語言代碼
     * @param key    the key / key
     * @return the raw text, or empty / 原始文本；沒有時為空
     */
    Optional<String> raw(String locale, String key);

    /**
     * See {@link I18n#text(String, String, String, Object...)}.
     * <br>見 {@link I18n#text(String, String, String, Object...)}。
     *
     * @param locale the locale / 語言代碼
     * @param key    the key / key
     * @param args   positional values and/or {@link Arg} / 位置參數與／或 {@link Arg}
     * @return the plain text / 純文字
     */
    String text(String locale, String key, Object... args);

    /**
     * See {@link I18n#component(String, String, String, Object...)}.
     * <br>見 {@link I18n#component(String, String, String, Object...)}。
     *
     * @param locale the locale / 語言代碼
     * @param key    the key / key
     * @param args   positional values and/or {@link Arg} / 位置參數與／或 {@link Arg}
     * @return the component / Component
     */
    Component component(String locale, String key, Object... args);

    /**
     * Plain text in the player's language.
     * <br>以玩家的語言取得純文字。
     *
     * @param playerId the player's UUID / 玩家 UUID
     * @param key      the key / key
     * @param args     positional values and/or {@link Arg} / 位置參數與／或 {@link Arg}
     * @return the plain text / 純文字
     */
    default String text(UUID playerId, String key, Object... args) {
        return text(i18n().localeOf(playerId), key, args);
    }

    /**
     * The Component in the player's language.
     * <br>以玩家的語言取得 Component。
     *
     * @param playerId the player's UUID / 玩家 UUID
     * @param key      the key / key
     * @param args     positional values and/or {@link Arg} / 位置參數與／或 {@link Arg}
     * @return the component / Component
     */
    default Component component(UUID playerId, String key, Object... args) {
        return component(i18n().localeOf(playerId), key, args);
    }

    /**
     * Plain text in the audience's language, see {@link I18n#localeOf(Audience)}.
     * <br>以 audience 的語言取得純文字，見 {@link I18n#localeOf(Audience)}。
     *
     * @param audience a player, console or other audience / 玩家、console 或其他對象
     * @param key      the key / key
     * @param args     positional values and/or {@link Arg} / 位置參數與／或 {@link Arg}
     * @return the plain text / 純文字
     */
    default String text(Audience audience, String key, Object... args) {
        return text(i18n().localeOf(audience), key, args);
    }

    /**
     * The Component in the audience's language, see {@link I18n#localeOf(Audience)}.
     * <br>以 audience 的語言取得 Component，見 {@link I18n#localeOf(Audience)}。
     *
     * @param audience a player, console or other audience / 玩家、console 或其他對象
     * @param key      the key / key
     * @param args     positional values and/or {@link Arg} / 位置參數與／或 {@link Arg}
     * @return the component / Component
     */
    default Component component(Audience audience, String key, Object... args) {
        return component(i18n().localeOf(audience), key, args);
    }

    /**
     * Sends a message in the audience's language; groups are split so every member gets their own language.
     * <br>以 audience 的語言送出訊息；群組會拆開，每個成員各自收到自己語言的版本。
     *
     * @param audience a player, console or group / 玩家、console 或群組
     * @param key      the key / key
     * @param args     positional values and/or {@link Arg} / 位置參數與／或 {@link Arg}
     */
    default void send(Audience audience, String key, Object... args) {
        audience.forEachAudience(member -> member.sendMessage(component(member, key, args)));
    }
}

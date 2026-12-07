package com.sparxilium.essentialsi18n.api;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;

/**
 * 綁定單一 namespace 的 {@link I18n}，以 {@link I18n#namespace(String)} 取得。
 * 方法與 {@link I18n} 相同，只是不必傳 namespace。可以存成欄位重複使用，可在任何執行緒呼叫。
 *
 * <pre>{@code
 * Messages msg = EssentialsI18NProvider.get().namespace("myplugin");
 * msg.registerResources(MyPlugin.class, "lang");
 * msg.send(player, "balance", 100);
 * }</pre>
 */
public interface Messages {

    /** 綁定的 namespace。 */
    String namespace();

    /** 底層的 {@link I18n}。 */
    I18n i18n();

    /**
     * 註冊預設文本，見 {@link I18n#registerDefaults(String, String, Map)}。
     *
     * @return this，方便串接
     */
    Messages registerDefaults(String locale, Map<String, String> texts);

    /**
     * 從 jar 內的資源資料夾註冊預設文本：{@code <directory>/<語言代碼>.yml} 或 {@code .json}，例如
     * {@code lang/en_us.json}、{@code lang/zh_tw.yml}。YAML 格式見 {@link I18n#registerDefaults(String, String, java.io.InputStream)}；
     * JSON 為 {@code {"key": "文本", "menu.title": "文本"}}，可寫平面的點號 key 或巢狀物件，陣列以換行接成一段文本。
     *
     * <p>會自動找出資料夾內所有檔名為語言代碼的 {@code .yml}／{@code .json}；檔名不是語言代碼的檔案會略過。
     * 同一語言同時有 .yml 與 .json 時拋出例外。
     *
     * @param anchor    插件 jar 內的任一類別（通常是主類別），用來找到 jar 與 ClassLoader
     * @param directory 資源資料夾，例如 {@code "lang"}
     * @return this，方便串接
     * @throws IllegalArgumentException 找不到任何語言檔，或檔案內容不正確
     */
    Messages registerResources(Class<?> anchor, String directory);

    /**
     * 同 {@link #registerResources(Class, String)}，但只載入指定的語言；任一語言檔不存在時拋出例外。
     */
    Messages registerResources(Class<?> anchor, String directory, String... locales);

    /** 見 {@link I18n#raw(String, String, String)}。 */
    Optional<String> raw(String locale, String key);

    /** 見 {@link I18n#text(String, String, String, Object...)}。 */
    String text(String locale, String key, Object... args);

    /** 見 {@link I18n#component(String, String, String, Object...)}。 */
    Component component(String locale, String key, Object... args);

    /** 以玩家的語言取得純文字。 */
    default String text(UUID playerId, String key, Object... args) {
        return text(i18n().localeOf(playerId), key, args);
    }

    /** 以玩家的語言取得 Component。 */
    default Component component(UUID playerId, String key, Object... args) {
        return component(i18n().localeOf(playerId), key, args);
    }

    /** 以 audience 的語言取得純文字，見 {@link I18n#localeOf(Audience)}。 */
    default String text(Audience audience, String key, Object... args) {
        return text(i18n().localeOf(audience), key, args);
    }

    /** 以 audience 的語言取得 Component，見 {@link I18n#localeOf(Audience)}。 */
    default Component component(Audience audience, String key, Object... args) {
        return component(i18n().localeOf(audience), key, args);
    }

    /** 以 audience 的語言送出訊息；群組會拆開，每個成員各自收到自己語言的版本。 */
    default void send(Audience audience, String key, Object... args) {
        audience.forEachAudience(member -> member.sendMessage(component(member, key, args)));
    }
}

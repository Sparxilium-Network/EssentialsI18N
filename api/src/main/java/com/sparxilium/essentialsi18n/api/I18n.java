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
 * EssentialsI18N 對外提供的多語系服務。透過 {@link EssentialsI18NProvider#get()} 取得。
 *
 * <p>文本以 namespace（建議用插件名稱小寫）＋ key ＋ 語言代碼識別，內容使用
 * <a href="https://docs.papermc.io/adventure/minimessage/format">MiniMessage</a> 格式，
 * 參數以位置 {@code {0}}、{@code {1}}…，或以 {@link Arg} 具名代入 {@code {player}} 這類參數，兩者可混用。
 * 參數會當成純文字（或 {@link Component}）插入，不會被解析成格式標籤，因此可以放心代入玩家輸入的內容。
 *
 * <p>語言代碼一律正規化為小寫底線格式，例如 {@code en_us}、{@code zh_tw}。
 *
 * <p>所有查詢都只讀記憶體快取，可在任何執行緒呼叫。
 *
 * <p>一般插件建議用 {@link #namespace(String)} 取得 {@link Messages}，之後不必每次傳 namespace：
 * <pre>{@code
 * Messages msg = EssentialsI18NProvider.get().namespace("myplugin");
 * msg.registerResources(MyPlugin.class, "lang");   // jar 內的 lang/en_us.json、lang/zh_tw.yml…
 * msg.send(sender, "welcome", Arg.of("player", sender.getName()));   // 以 sender 的語言送出
 * }</pre>
 */
public interface I18n {

    /** 伺服器預設語言，查不到玩家語言的文本時使用。 */
    String defaultLocale();

    /** 目前任何文本有使用到的語言代碼（含預設語言）。 */
    Set<String> availableLocales();

    /**
     * 註冊插件自己的預設文本，通常在 onEnable 呼叫。
     *
     * <p>只會寫入「預設」文本；管理員覆寫過的文本不受影響。內容與資料庫相同時不會寫入資料庫。
     *
     * @param namespace 小寫英數與 {@code _ - .}，最長 64 字元
     * @param locale    語言代碼，例如 {@code en_us}
     * @param texts     key → MiniMessage 文本；key 為英數與 {@code _ - .}，最長 191 字元
     * @throws IllegalArgumentException namespace、語言或 key 格式不正確
     */
    void registerDefaults(String namespace, String locale, Map<String, String> texts);

    /**
     * 從 YAML（UTF-8）註冊預設文本，效果同 {@link #registerDefaults(String, String, Map)}。
     *
     * <p>格式為 {@code key: "<gold>文本"}；巢狀的對應會以 {@code .} 接成 key（{@code menu: {title: …}} →
     * {@code menu.title}）；清單會以換行接成一段文本。不會關閉 {@code yaml}。
     *
     * @throws IllegalArgumentException YAML 格式、namespace、語言或 key 不正確
     */
    void registerDefaults(String namespace, String locale, InputStream yaml);

    /**
     * 取得綁定 namespace 的 {@link Messages}，之後的註冊與查詢都不必再傳 namespace。
     *
     * @throws IllegalArgumentException namespace 格式不正確
     */
    Messages namespace(String namespace);

    /**
     * 玩家實際使用的語言：玩家自選 → 客戶端語言 → 伺服器預設。
     */
    String localeOf(UUID playerId);

    /**
     * 任何 {@link Audience}（玩家、console…）的語言：帶有 {@link Identity#UUID} 的（玩家）用
     * {@link #localeOf(UUID)}，其他（console 等）用伺服器預設語言。
     */
    default String localeOf(Audience audience) {
        return audience.get(Identity.UUID).map(this::localeOf).orElseGet(this::defaultLocale);
    }

    /** 玩家用 /lang 自選的語言；沒選過時為空。 */
    Optional<String> chosenLocale(UUID playerId);

    /**
     * 設定玩家自選語言；{@code null} 表示清除，改用客戶端語言。立即生效，資料庫在背景更新；
     * 語言沒變時不寫入，短時間內多次變更會合併成一次寫入。
     */
    CompletableFuture<Void> setChosenLocale(UUID playerId, String locale);

    /**
     * 取得未代入參數的原始文本。依序嘗試指定語言、預設語言；都沒有時為空。
     */
    Optional<String> raw(String locale, String namespace, String key);

    /** 指定語言的純文字（已移除格式）。查不到時回傳 {@code namespace:key}。 */
    String text(String locale, String namespace, String key, Object... args);

    /** 指定語言的 Component。查不到時回傳內容為 {@code namespace:key} 的文字。 */
    Component component(String locale, String namespace, String key, Object... args);

    /** 以玩家的語言（見 {@link #localeOf(UUID)}）取得純文字。 */
    default String text(UUID playerId, String namespace, String key, Object... args) {
        return text(localeOf(playerId), namespace, key, args);
    }

    /** 以玩家的語言（見 {@link #localeOf(UUID)}）取得 Component。 */
    default Component component(UUID playerId, String namespace, String key, Object... args) {
        return component(localeOf(playerId), namespace, key, args);
    }

    /** 以 audience 的語言（見 {@link #localeOf(Audience)}）取得純文字。 */
    default String text(Audience audience, String namespace, String key, Object... args) {
        return text(localeOf(audience), namespace, key, args);
    }

    /** 以 audience 的語言（見 {@link #localeOf(Audience)}）取得 Component。 */
    default Component component(Audience audience, String namespace, String key, Object... args) {
        return component(localeOf(audience), namespace, key, args);
    }

    /**
     * 以 audience 的語言送出訊息。群組（例如 Paper 的 {@code Server}、{@code World}，或
     * {@link Audience#audience(Audience...)}）會拆開，每個成員各自收到自己語言的版本。
     */
    default void send(Audience audience, String namespace, String key, Object... args) {
        audience.forEachAudience(member -> member.sendMessage(component(member, namespace, key, args)));
    }
}

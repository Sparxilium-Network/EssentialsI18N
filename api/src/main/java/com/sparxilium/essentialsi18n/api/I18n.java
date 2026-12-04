package com.sparxilium.essentialsi18n.api;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.kyori.adventure.text.Component;

/**
 * EssentialsI18N 對外提供的多語系服務。透過 {@link EssentialsI18NProvider#get()} 取得。
 *
 * <p>文本以 namespace（建議用插件名稱小寫）＋ key ＋ 語言代碼識別，內容使用
 * <a href="https://docs.papermc.io/adventure/minimessage/format">MiniMessage</a> 格式，
 * 參數以 {@code {0}}、{@code {1}}… 代入。參數會當成純文字（或 {@link Component}）插入，
 * 不會被解析成格式標籤，因此可以放心代入玩家輸入的內容。
 *
 * <p>語言代碼一律正規化為小寫底線格式，例如 {@code en_us}、{@code zh_tw}。
 *
 * <p>所有查詢都只讀記憶體快取，可在任何執行緒呼叫。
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
     * 玩家實際使用的語言：玩家自選 → 客戶端語言 → 伺服器預設。
     */
    String localeOf(UUID playerId);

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
}

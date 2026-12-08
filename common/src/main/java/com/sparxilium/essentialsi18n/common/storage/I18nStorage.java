package com.sparxilium.essentialsi18n.common.storage;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Persistent storage of texts and player languages. Every method is blocking I/O and may only be called from a
 * background thread or during startup.
 * <br>文本與玩家語言的持久化儲存。所有方法都是阻塞 I/O，只能在背景執行緒或啟動流程中呼叫。
 */
public interface I18nStorage extends AutoCloseable {

    /** Where a text comes from: a plugin default or an administrator override. <br>文本來源：插件註冊的預設值，或管理員覆寫。 */
    enum Source {
        /** Registered by a plugin. <br>插件註冊。 */
        DEFAULT("default"),
        /** Set with /i18n set. <br>以 /i18n set 設定。 */
        CUSTOM("custom");

        private final String id;

        Source(String id) {
            this.id = id;
        }

        /**
         * The value stored in the {@code source} column.
         * <br>存在 {@code source} 欄位的值。
         *
         * @return the id / id
         */
        public String id() {
            return id;
        }

        /**
         * Looks up a source by its column value.
         * <br>依欄位值找出來源。
         *
         * @param id the column value / 欄位值
         * @return the source, or null for unknown values / 來源；不認得的值回傳 null
         */
        public static Source of(String id) {
            for (Source s : values()) {
                if (s.id.equals(id)) {
                    return s;
                }
            }
            return null;
        }
    }

    /**
     * One row of the texts table.
     * <br>texts 資料表的一列。
     *
     * @param namespace the namespace / namespace
     * @param key       the key / key
     * @param locale    the locale / 語言代碼
     * @param source    default or custom / default 或 custom
     * @param content   the MiniMessage text / MiniMessage 文本
     */
    record TextRow(String namespace, String key, String locale, Source source, String content) {
    }

    /**
     * Everything loaded at startup or on reload.
     * <br>啟動或 reload 時載入的全部資料。
     *
     * @param texts         the text rows / 文本列
     * @param playerLocales player UUID → chosen locale / 玩家 UUID → 自選語言
     */
    record Snapshot(List<TextRow> texts, Map<UUID, String> playerLocales) {
    }

    /**
     * Loads all texts and player languages.
     * <br>載入所有文本與玩家語言。
     *
     * @param includeDefaults when false only administrator overrides ({@link Source#CUSTOM}) are loaded
     *                        / false 時只載入管理員覆寫（{@link Source#CUSTOM}）的文本
     * @return the snapshot / 快照
     * @throws Exception on database errors / 資料庫錯誤
     */
    Snapshot loadAll(boolean includeDefaults) throws Exception;

    /**
     * Inserts or updates several default texts of one namespace and locale.
     * <br>新增或更新同一 namespace、同一語言的多筆預設文本。
     *
     * @param namespace the namespace / namespace
     * @param locale    the locale / 語言代碼
     * @param texts     key → text / key → 文本
     * @throws Exception on database errors / 資料庫錯誤
     */
    void upsertDefaults(String namespace, String locale, Map<String, String> texts) throws Exception;

    /**
     * Inserts or updates an administrator override.
     * <br>新增或更新管理員覆寫。
     *
     * @param namespace the namespace / namespace
     * @param key       the key / key
     * @param locale    the locale / 語言代碼
     * @param content   the text / 文本
     * @throws Exception on database errors / 資料庫錯誤
     */
    void setCustom(String namespace, String key, String locale, String content) throws Exception;

    /**
     * Deletes an administrator override.
     * <br>刪除管理員覆寫。
     *
     * @param namespace the namespace / namespace
     * @param key       the key / key
     * @param locale    the locale / 語言代碼
     * @return whether a row was actually deleted / 是否真的刪除了一筆
     * @throws Exception on database errors / 資料庫錯誤
     */
    boolean deleteCustom(String namespace, String key, String locale) throws Exception;

    /**
     * Loads one player's chosen language (used on login).
     * <br>載入單一玩家的自選語言（登入時使用）。
     *
     * @param playerId the player's UUID / 玩家 UUID
     * @return the chosen locale, or null when none / 玩家自選語言；沒有時為 null
     * @throws Exception on database errors / 資料庫錯誤
     */
    String loadPlayerLocale(UUID playerId) throws Exception;

    /**
     * Saves a player's chosen language; deletes the row when {@code locale} is null.
     * <br>儲存玩家自選語言；{@code locale} 為 null 時刪除。
     *
     * @param playerId the player's UUID / 玩家 UUID
     * @param locale   the locale, or null / 語言代碼，或 null
     * @throws Exception on database errors / 資料庫錯誤
     */
    void setPlayerLocale(UUID playerId, String locale) throws Exception;

    /**
     * Closes connections; does not throw.
     * <br>關閉連線；不拋出例外。
     */
    @Override
    void close();
}

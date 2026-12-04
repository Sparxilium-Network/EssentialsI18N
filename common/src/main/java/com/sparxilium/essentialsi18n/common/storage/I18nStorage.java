package com.sparxilium.essentialsi18n.common.storage;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 文本與玩家語言的持久化儲存。所有方法都是阻塞 I/O，只能在背景執行緒或啟動流程中呼叫。
 */
public interface I18nStorage extends AutoCloseable {

    /** 文本來源：插件註冊的預設值，或管理員覆寫。 */
    enum Source {
        DEFAULT("default"),
        CUSTOM("custom");

        private final String id;

        Source(String id) {
            this.id = id;
        }

        public String id() {
            return id;
        }

        public static Source of(String id) {
            for (Source s : values()) {
                if (s.id.equals(id)) {
                    return s;
                }
            }
            return null;
        }
    }

    record TextRow(String namespace, String key, String locale, Source source, String content) {
    }

    record Snapshot(List<TextRow> texts, Map<UUID, String> playerLocales) {
    }

    /** @param includeDefaults false 時只載入管理員覆寫（{@link Source#CUSTOM}）的文本 */
    Snapshot loadAll(boolean includeDefaults) throws Exception;

    /** 新增或更新同一 namespace、同一語言的多筆預設文本。 */
    void upsertDefaults(String namespace, String locale, Map<String, String> texts) throws Exception;

    void setCustom(String namespace, String key, String locale, String content) throws Exception;

    /** @return 是否真的刪除了一筆 */
    boolean deleteCustom(String namespace, String key, String locale) throws Exception;

    /** @return 玩家自選語言；沒有時為 null */
    String loadPlayerLocale(UUID playerId) throws Exception;

    /** {@code locale} 為 null 時刪除。 */
    void setPlayerLocale(UUID playerId, String locale) throws Exception;

    @Override
    void close();
}

package com.sparxilium.essentialsi18n.common;

import com.sparxilium.essentialsi18n.api.I18n;
import java.util.Map;

/**
 * This plugin's own texts, namespace {@value #NAMESPACE}. Registered through the API like any other plugin,
 * so administrators can override them with /i18n set.
 * <br>本插件自己的文本，namespace 為 {@value #NAMESPACE}。和其他插件一樣透過 API 註冊，管理員可用 /i18n set 覆寫。
 */
public final class BuiltinTexts {
    /** Namespace of the built-in texts. <br>內建文本的 namespace。 */
    public static final String NAMESPACE = "essentialsi18n";

    private BuiltinTexts() {
    }

    /**
     * Registers the English and Traditional Chinese texts. Arguments: {0}, {1}… are positional (see each text).
     * <br>註冊英文與繁體中文文本。參數 {0}、{1}… 依位置代入（見各文本）。
     *
     * @param i18n the service / 服務
     */
    public static void register(I18n i18n) {
        // lang.current: {0} = locale, {1} = lang.source.chosen/auto; lang.available: {0} = locale list, {1} = command name
        // admin.reloaded: {0} = text count, {1} = player count; admin.get*: {0} = namespace:key, {1} = locale, {2} = text
        // lang.current：{0} = 語言、{1} = lang.source.chosen／auto；lang.available：{0} = 語言清單、{1} = 指令名稱
        // admin.reloaded：{0} = 文本筆數、{1} = 玩家數；admin.get*：{0} = namespace:key、{1} = 語言、{2} = 文本
        i18n.registerDefaults(NAMESPACE, "en_us", Map.ofEntries(
            Map.entry("lang.current", "<yellow>Your language: <white>{0}</white> ({1})"),
            Map.entry("lang.current-fallback", "<yellow>Your language: <white>{0}</white> (no texts in this language, showing <white>{1}</white>)"),
            Map.entry("lang.source.chosen", "chosen"),
            Map.entry("lang.source.auto", "automatic"),
            Map.entry("lang.available", "<yellow>Available: <white>{0}</white>. Use <white>/{1} <language></white> or <white>/{1} auto</white>."),
            Map.entry("lang.set", "<green>Language set to <white>{0}</white>."),
            Map.entry("lang.cleared", "<green>Language choice cleared; your client language will be used."),
            Map.entry("lang.unknown", "<red>Unknown language: {0}. Available: {1}"),
            Map.entry("lang.console", "<red>Only players can choose a language."),
            Map.entry("admin.reloaded", "<green>Reloaded {0} texts and {1} player languages from the database."),
            Map.entry("admin.reload-memory", "<yellow>Database is disabled; nothing to reload."),
            Map.entry("admin.failed", "<red>Operation failed: {0}"),
            Map.entry("admin.get", "<yellow>{0} [{1}] = <white>{2}"),
            Map.entry("admin.get-none", "<red>No text for {0} [{1}]."),
            Map.entry("admin.set", "<green>Custom text saved for {0} [{1}]."),
            Map.entry("admin.reset", "<green>Custom text removed for {0} [{1}]."),
            Map.entry("admin.reset-none", "<yellow>No custom text for {0} [{1}]."),
            Map.entry("admin.invalid", "<red>Invalid namespace, key or language.")));
        i18n.registerDefaults(NAMESPACE, "zh_tw", Map.ofEntries(
            Map.entry("lang.current", "<yellow>你的語言：<white>{0}</white>（{1}）"),
            Map.entry("lang.current-fallback", "<yellow>你的語言：<white>{0}</white>（沒有此語言的文本，改用 <white>{1}</white>）"),
            Map.entry("lang.source.chosen", "自選"),
            Map.entry("lang.source.auto", "自動"),
            Map.entry("lang.available", "<yellow>可用語言：<white>{0}</white>。使用 <white>/{1} <語言></white> 選擇，或 <white>/{1} auto</white> 改回自動。"),
            Map.entry("lang.set", "<green>語言已設為 <white>{0}</white>。"),
            Map.entry("lang.cleared", "<green>已清除語言選擇，將使用客戶端語言。"),
            Map.entry("lang.unknown", "<red>不支援的語言：{0}。可用語言：{1}"),
            Map.entry("lang.console", "<red>只有玩家可以選擇語言。"),
            Map.entry("admin.reloaded", "<green>已從資料庫重新載入 {0} 筆文本與 {1} 位玩家的語言。"),
            Map.entry("admin.reload-memory", "<yellow>未啟用資料庫，沒有可重新載入的內容。"),
            Map.entry("admin.failed", "<red>操作失敗：{0}"),
            Map.entry("admin.get", "<yellow>{0} [{1}] = <white>{2}"),
            Map.entry("admin.get-none", "<red>{0} [{1}] 沒有文本。"),
            Map.entry("admin.set", "<green>已儲存 {0} [{1}] 的自訂文本。"),
            Map.entry("admin.reset", "<green>已移除 {0} [{1}] 的自訂文本。"),
            Map.entry("admin.reset-none", "<yellow>{0} [{1}] 沒有自訂文本。"),
            Map.entry("admin.invalid", "<red>namespace、key 或語言格式不正確。")));
    }
}

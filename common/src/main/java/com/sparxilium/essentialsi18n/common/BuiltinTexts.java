package com.sparxilium.essentialsi18n.common;

import com.sparxilium.essentialsi18n.api.I18n;
import java.util.Map;

/** 本插件自己的文本，namespace 為 {@value #NAMESPACE}。和其他插件一樣透過 API 註冊。 */
public final class BuiltinTexts {
    public static final String NAMESPACE = "essentialsi18n";

    private BuiltinTexts() {
    }

    public static void register(I18n i18n) {
        i18n.registerDefaults(NAMESPACE, "en_us", Map.ofEntries(
            Map.entry("hello", "<green>Hello, {0}!"),
            Map.entry("vhello", "<aqua>Hello from Velocity, {0}!"),
            Map.entry("lang.current", "<yellow>Your language: <white>{0}</white> ({1})"),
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
            Map.entry("hello", "<green>哈囉，{0}！"),
            Map.entry("vhello", "<aqua>來自 Velocity 的問候，{0}！"),
            Map.entry("lang.current", "<yellow>你的語言：<white>{0}</white>（{1}）"),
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

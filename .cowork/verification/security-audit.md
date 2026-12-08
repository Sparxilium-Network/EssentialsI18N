# 權限與 SQL 注入稽核（2026-12-04）

## SQL 注入（程式碼審查）
- `SqlStorage` 所有值（namespace、key、locale、文本、UUID）都以 `PreparedStatement ?` 綁定。
- 字串拼接只有：表名（`table-prefix`，設定檔 regex `[A-Za-z0-9_]{0,32}`）與 MySQL JDBC URL（host／database 有 regex 驗證），都不來自玩家。
- `/lang <語言>`：Brigadier `word()`（不允許空白、引號）→ `Locales` regex `[a-z]{2,3}(_[a-z0-9]{2,8})?` → 必須在 `availableLocales()` 內 → 參數化寫入。客戶端語言只用於查詢，不寫入資料庫。
- 錯誤訊息回顯玩家輸入時用 `Placeholder.unparsed`，不會被當成 MiniMessage 標籤。
- 寫入合併：同一玩家在寫入執行前多次 `/lang` 只寫最後一次，避免洗指令讓寫入佇列無限增長。

## Bot 實測（proxy `essentialsi18n-proxy` + `essentialsi18n-b`，MySQL）
- `/lang '; DROP TABLE ...`、`/lang ' OR '1'='1`、`/lang en_us';DELETE ...`、`/lang <red>x` → Brigadier 判定多餘參數，未執行。
- `/lang zh_tw--` → 「Unknown language」。
- console `i18n set i18ntest echo en_us x'); DROP TABLE essentialsi18n_texts;-- {0}` → 原樣儲存、原樣顯示；proxy `vi18n reload` 讀到 1 筆文本，資料表完好。測試後已 `i18n reset` 移除。
- 連續 `/lang zh_tw` / `en_us` / `zh_tw` / `auto` / `zh_tw` 後重連，proxy `/vlang` 顯示 `zh_tw（自選）`：最後一次寫入有正確落庫。

## 權限實測
- （`/i18ntest`、`i18ntest.use` 是當時的測試插件指令與權限，現已改為 `i18ntest.json.*`／`i18ntest.enum.*`。）
- 未授權：`/lang`、`/vlang`、`/i18ntest`、`/i18n` 全部 Unknown command；`op` 後仍然 Unknown（之後已 deop）。
- `lp user EI18N_Bot_1 permission set essentialsi18n.lang true`、`i18ntest.use true` 後 `/lang`、`/vlang`、`/i18ntest` 可用，`/i18n` 仍被拒。
- 後端 console `i18n set` 可用（修正前因 `default: false` 而被拒）。
- 測試後已移除 bot 的兩個權限與 bot 本身。

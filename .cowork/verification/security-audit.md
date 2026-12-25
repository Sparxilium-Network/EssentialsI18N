# 權限與 SQL 注入稽核（2026-12-04）

## SQL 注入（程式碼審查）
- `SqlStorage` 所有值（namespace、key、locale、文本、UUID）都以 `PreparedStatement ?` 綁定。
- 字串拼接只有：表名（`table-prefix`，設定檔 regex `[A-Za-z0-9_]{0,32}`）與 MySQL JDBC URL（host／database 有 regex 驗證），都不來自玩家。
- `/lang <語言>`：Brigadier `word()`（不允許空白、引號）→ `Locales` regex `[a-z]{2,4}(_[a-z0-9]{2,8})?` → 必須在 `availableLocales()` 內 → 參數化寫入。客戶端語言只用於查詢，不寫入資料庫。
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

## 一般玩家攻擊測試與修正（2026-12-25，1.1.0）
- 做法：以沒有特殊權限的玩家能做到的操作嘗試注入、越權、洗指令、跨伺服器切換與資料庫故障，修正後重跑同一組測試。
- 注入（SQLite／MySQL）與越權（含 OP 無權限節點）都沒有成功；連續切換語言 200,001 次只產生 7 次寫入。
- 已修正並重測：proxy 與後端交替改語言後沒存到、寫入失敗後遺失、登入或 reload 蓋掉較新的變更、關機遺失寫入時沒有記錄、`/help` 對沒有權限的玩家顯示指令、含文字系統的客戶端語言（`zlm_arab`）無法辨識。
- 資料庫卡死（本機模擬不回應的 MySQL）：10 人同時登入最多等 10.0 秒，恢復後自動補存。
- 實機（proxy＋`essentialsi18n-b`，MySQL）：`/vlang en_us` → `/lang zh_tw` → `/vlang en_us` → 重連，兩邊都是 `en_us`；沒有權限時 `/help i18n`、`/help essentialsi18n:lang`、`/help EssentialsI18N` 都查不到，有 `essentialsi18n.lang` 時只看得到 `/lang`。
- 沒有測到：真正的 MySQL 斷線、多台後端同時運作、`store-default-texts: true` 的實機行為、大量玩家同時登入。

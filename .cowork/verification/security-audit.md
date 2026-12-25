# 安全稽核與攻擊測試（2026-12-04，更新 2026-12-25）

## SQL 注入
- 所有值（namespace、key、locale、文本、UUID）都以 `PreparedStatement ?` 綁定。
- 字串拼接只有表名前綴與 JDBC URL（host、database 有 regex 驗證，`ssl-mode` 用白名單），都來自設定檔，不來自玩家。
- `/lang <語言>`：Brigadier `word()` → `Locales` 格式檢查 → 必須在 `availableLocales()` 內 → 參數化寫入。客戶端語言只用於查詢。
- 實測：`/lang` 帶引號、SQL、標籤都被拒絕；console 用 `i18n set` 存入 SQL 字串時原樣儲存、原樣顯示，資料表完好。

## 權限
- 沒有權限時，所有指令都是 Unknown command，OP 也一樣；給 `essentialsi18n.lang` 後只能用 `/lang`、`/vlang`，`/i18n` 仍被擋。
- 沒有權限時 `/help i18n`、`/help essentialsi18n:lang`、`/help EssentialsI18N` 都查不到；有 `essentialsi18n.lang` 時只看得到 `/lang`。
- 後端 console 與 RCON 可以執行管理指令。

## 一般玩家攻擊測試（2026-12-25，1.1.0）
以沒有特殊權限的玩家能做到的操作攻擊，修正後重跑同一組測試：
- 注入與越權都沒有成功。
- 連續切換語言 200,001 次只產生 7 次寫入。
- 已修正並重測：proxy 與後端交替改語言後沒存到、寫入失敗後遺失、登入或 reload 蓋掉較新的變更、關機遺失寫入時沒有記錄、`/help` 顯示沒有權限的指令、`zlm_arab` 這類客戶端語言無法辨識。
- 資料庫卡死（本機模擬不回應的 MySQL）：10 人同時登入最多等約 10 秒，恢復後自動補存。
- 實機：`/vlang en_us` → `/lang zh_tw` → `/vlang en_us` → 重連，兩邊都是 `en_us`。

## 未驗證
真正的 MySQL 斷線、多台後端同時運作、`store-default-texts: true` 的實機行為、大量玩家同時登入。

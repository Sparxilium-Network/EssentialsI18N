# 儲存模式驗證（2026-12-04）

- `mvn clean package` 成功。Paper jar 不含 `org/sqlite`（用伺服器的）；Velocity jar 含 `org/sqlite/JDBC.class`，`META-INF/services/java.sql.Driver` 同時列出 relocate 後的 MariaDB driver 與 `org.sqlite.JDBC`。
- SQLite／Paper（`essentialsi18n`，全新預設設定）：log `Using SQLite storage plugins/EssentialsI18N/data.db`，Hikari 連線為伺服器提供的 `org.sqlite.jdbc4.JDBC4Connection`。
  - bot `/lang zh_tw` + console `i18n set` → 重開後兩者都在。
  - 下載 `data.db` 用 python sqlite3 檢查：只有 `custom` 1 列、players 1 列，**沒有任何 default 列**。
- SQLite／Velocity（proxy 沿用舊格式設定）：log 出現舊 `database` 區段警告並改用 SQLite；`/vlang zh_tw` → 重開 proxy 後仍為 zh_tw（內附 driver 與原生程式庫可正常載入）。
- MySQL（proxy＋`essentialsi18n-b` 改新格式 `type: mysql`）：兩台 `Using MySQL storage`；後端 `/lang zh_tw` → proxy `vi18n reload`（0 筆文本、1 位玩家）→ `/vlang` 顯示 zh_tw（自選）。proxy `vi18n get i18ntest welcome zh_tw` → No text（預設文本不入庫的預期代價）。
- 未在本輪實測：`store-default-texts: true`（行為同前一版，前一版已驗證）。

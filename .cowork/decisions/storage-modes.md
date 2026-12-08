# 儲存模式（2026-12-04）

## 使用者決定
- 插件註冊的預設文本**預設不寫入資料庫**，設定 `storage.store-default-texts: true` 才寫。
- 本地模式用 **SQLite**（取代原本「沒設資料庫就只存記憶體」）。

## 實作決定
- 設定改為 `storage.type: sqlite|mysql`（預設 sqlite），MySQL 參數移到 `storage.mysql`。舊 `database:` 區段不再讀取，偵測到時警告並用 SQLite（0.1.0 尚未發佈，不做自動遷移）。
- `store-default-texts: false` 時不寫入、也不載入 default 列（`loadAll(false)` 只 SELECT custom）。資料庫中舊的 default 列會被忽略，不自動刪除。
  - 代價：proxy 查不到只在後端註冊的文本（已實測 `vi18n get` → No text）。文件已說明「文本要在使用它的伺服器上註冊」。
- SQLite driver：Folia 26.2 的 `META-INF/libraries.list` 內含 `org.xerial:sqlite-jdbc:3.49.1.0`（也有 mysql-connector-j 9.2.0），Paper 外掛直接用；Velocity 沒有 → 只在 velocity 模組 shade 同版本，不 relocate（JNI 綁定套件名）。Velocity jar 約 15 MB。
- SQLite：WAL、`busy_timeout = 5000`、Hikari pool size 1（寫入本來就在單一背景執行緒）。upsert 用 `ON CONFLICT ... DO UPDATE`（需 SQLite 3.24+）。
- `SqlStorage` 用 `Dialect` enum 區分 MySQL／SQLite 的建表與 upsert，其餘 SQL 共用。

## 驗證（2026-12-04）
- `mvn clean package` 成功。Paper jar 不含 `org/sqlite`（用伺服器的）；Velocity jar 含 `org/sqlite/JDBC.class`，`META-INF/services/java.sql.Driver` 同時列出 relocate 後的 MariaDB driver 與 `org.sqlite.JDBC`。
- SQLite／Paper（`essentialsi18n`，全新預設設定）：log `Using SQLite storage plugins/EssentialsI18N/data.db`，Hikari 連線為伺服器提供的 `org.sqlite.jdbc4.JDBC4Connection`。
  - bot `/lang zh_tw` + console `i18n set` → 重開後兩者都在。
  - 下載 `data.db` 用 python sqlite3 檢查：只有 `custom` 1 列、players 1 列，**沒有任何 default 列**。
- SQLite／Velocity（proxy 沿用舊格式設定）：log 出現舊 `database` 區段警告並改用 SQLite；`/vlang zh_tw` → 重開 proxy 後仍為 zh_tw（內附 driver 與原生程式庫可正常載入）。
- MySQL（proxy＋`essentialsi18n-b` 改新格式 `type: mysql`）：兩台 `Using MySQL storage`；後端 `/lang zh_tw` → proxy `vi18n reload`（0 筆文本、1 位玩家）→ `/vlang` 顯示 zh_tw（自選）。proxy `vi18n get i18ntest welcome zh_tw` → No text（預設文本不入庫的預期代價）。
- 未在本輪實測：`store-default-texts: true`（行為同前一版，前一版已驗證）。

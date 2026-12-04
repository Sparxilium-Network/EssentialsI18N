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

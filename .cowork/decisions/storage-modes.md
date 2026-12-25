# 儲存模式（2026-12-04，更新 2026-12-25）

## 使用者決定
- 插件註冊的預設文本**預設不寫入資料庫**，`storage.store-default-texts: true` 才寫。
- 本地模式用 **SQLite**（預設），多台伺服器共用時用 MySQL。
- MySQL 連線**預設加密**（2026-12-25）。
- **確定資料庫不支援加密就停用插件並顯示紅字錯誤；暫時連不上時不停用**（2026-12-25）。

## 實作決定
- `store-default-texts: false` 時不寫入、也不載入 default 列；資料庫裡舊的 default 列會被忽略，不自動刪除。代價：proxy 查不到只在後端註冊的文本。
- 舊的 `database:` 區段不再讀取，出現時警告並改用 SQLite。
- SQLite driver：Paper／Folia 26.2 內附 `sqlite-jdbc` 3.49.1.0；Velocity 沒有 → 只在 velocity 模組打包同版本，不 relocate（JNI 綁定套件名），jar 因此約 15 MB。
- SQLite：WAL、`busy_timeout = 5000`、連線池 1（寫入本來就在單一執行緒）。
- `SqlStorage` 用 `Dialect` enum 區分建表與 upsert 語法，其餘 SQL 共用。

## MySQL 加密（1.1.0）
- driver 3.5.11 → 4.0.0。`ssl-mode` 取代 `use-ssl`，預設 `verify-full`，沒寫也一樣；白名單 `verify-full`／`verify-ca`／`trust`／`disable`，其他值拒絕載入。舊的 `use-ssl` 不再讀取，出現時警告。
- 不提供「先試加密、不行就明文」（driver 的 `allow`）：中間人可以藉此迫使連線降級，管理員也不會發現。
- 憑證無法驗證也算「不支援」：重試沒有用，而且管理員必須處理。密碼錯誤不算。
- driver 4.0.0 先完成帳密驗證才判斷自簽憑證，所以密碼錯誤時只會看到密碼錯誤。
- 停用後，必要相依的插件會以 `NoClassDefFoundError` 啟用失敗，原因要看前面本插件的錯誤。
- 啟動時以 `SHOW SESSION STATUS LIKE 'Ssl_cipher'` 記錄實際狀態，沒加密時是 WARN。
- 逾時：連線 4 秒、回應 10 秒、取得連線池連線 5 秒。沒設時，資料庫卡死會一直卡住登入。

## 驗證
- 2026-12-04：SQLite 在 Paper 與 Velocity 重開後，玩家語言與覆寫都還在；`data.db` 內沒有 default 列。MySQL 由 proxy 與後端共用正常。
- 2026-12-25（MariaDB 11.8.6，TLS 1.3）：後端寫 `ssl-mode: verify-full`、proxy 不寫，兩邊日誌都是已加密；語言儲存、重連正常，proxy `vi18n reload` 後讀到後端剛改的語言。
- 2026-12-25（1.2.0 的停用規則）：
  - 本機以假資料庫測 14 種情況都符合預期：沒有 TLS、自簽憑證無法驗證、交握被拒 → 停用；拒絕連線、逾時、中途斷線、密碼錯誤 → 繼續運作。
  - Folia（測試伺服器）與 Velocity（本機）各實測「沒有 TLS → 停用」「連不上 → memory-only」；driver 在送出帳密前就中止。
  - 兩端連真正的測試資料庫仍正常加密啟動。
- 資料庫卡死的結果見 `verification/security-audit.md`。
- **未驗證**：Oracle MySQL、MariaDB 11.4 之前的版本（自簽憑證可能無法通過驗證）；目前版本的 `store-default-texts: true`。

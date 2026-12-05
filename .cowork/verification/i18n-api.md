# I18N API 驗證（2026-12-04）

環境：`essentialsi18n-proxy` + `essentialsi18n-b`（含 I18NTest），同一 MySQL、prefix `essentialsi18n_`。
當時 `store-default-texts` 尚未存在（行為等同 `true`），權限也還是預設允許；這兩點之後的行為見 `storage-modes.md`、`security-audit.md`。

## 建置
- 兩個 jar 都沒有未 relocate 的 `com/zaxxer`、`org/mariadb`；`META-INF/services/java.sql.Driver` 指向 relocate 後的類別。
- Velocity jar 含 `velocity-plugin.json`（id `essentialsi18n`）。

## 功能（bot `EI18N_Bot_1` 經 proxy）
- 載入順序 EssentialsI18N → I18NTest，`EssentialsI18NProvider.get()` 成功，0 error。
- 客戶端 en_us → 英文；`/lang zh_tw` → 中文；`/lang auto` → 回到客戶端語言。
- 只有 en_us 的 key → 回退預設語言；不存在的 key → `i18ntest:no-such-key`。
- `/i18ntest echo <red>injected</red> {0} <click:run_command:/op x>hi` → 原樣顯示，未被解析成標籤。
- 覆寫：console `i18n set` 立即生效；重開後端（I18NTest 重新註冊預設）後覆寫與玩家語言都還在。
- 不自動同步：proxy 在 `vi18n reload` 前看到舊文本，reload 後看到覆寫。
- 登入重讀：後端設定的語言，bot 重連後 proxy 立即套用。
- `i18n reset` → 恢復插件預設。
- 移除 hello 後重新部署：`/hello`、`/vhello` → Unknown command，其餘正常。

## 未驗證
- 「預設內容相同時不重寫 DB」只從程式邏輯確認，未查 DB 寫入紀錄。

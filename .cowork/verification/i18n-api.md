# I18N API 驗證（2026-12-04）

環境：`essentialsi18n-proxy`（Velocity）+ `essentialsi18n-b`（Folia，含 I18NTest），兩者 `database.enabled: true`、同一 DB、prefix `essentialsi18n_`。

- `mvn clean package` 成功；兩個 jar 中沒有未 relocate 的 `com/zaxxer`、`org/mariadb`；driver 類別名稱字串也已 relocate；`META-INF/services/java.sql.Driver` 指向 relocate 後的類別。
- 啟動順序：EssentialsI18N → I18NTest，`EssentialsI18NProvider.get()` 成功；兩台都 `Connected to database`，0 error。
- bot `EI18N_Bot_1` 經 proxy：
  - `/i18ntest`（客戶端 en_us）→ 英文；`/lang` 顯示 `en_us (automatic)` 與可用語言 `en_us, zh_tw`。
  - `/lang zh_tw` → 中文回覆；`/i18ntest` → 中文；`/hello` → 中文。
  - `/i18ntest only-english`（只有 en_us）→ 回退英文。
  - `/i18ntest no-such-key` → `i18ntest:no-such-key`。
  - `/i18ntest echo <red>injected</red> {0} <click:run_command:/op x>hi` → 原樣顯示，未被解析（注入防護有效）。
  - 一般玩家 `/i18n reload` → Unknown command（權限有效）。
  - `/lang auto` → 清除，回到英文。
- 覆寫：console `i18n set i18ntest welcome zh_tw ...` → 立即生效；重開後端（I18NTest 重新註冊預設）→ 覆寫仍在、玩家 zh_tw 仍在（持久化 OK，預設未蓋掉覆寫）。
- 不自動同步：proxy `vi18n get` 仍是舊的預設；`vi18n reload`（44 筆文本、1 位玩家）後顯示覆寫。
- 登入重讀：後端設的 zh_tw，bot 重新連線後 proxy `/vhello` 顯示中文。
- `i18n reset` → 恢復插件預設。
- 未驗證：「預設內容相同時不重寫 DB」只從程式邏輯確認，未查 DB 寫入紀錄。

## 移除 hello 後（2026-12-04）
- 重新部署兩台，0 error；bot 經 proxy：`/hello`、`/vhello` → Unknown command；`/lang`、`/vlang`、`/i18ntest` 正常。

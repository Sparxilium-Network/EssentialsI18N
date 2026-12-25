# I18N API 設計（2026-12-04，更新 2026-12-06）

## 使用者確認的選擇
- 語言來源：指令自選（存 SQL）→ 客戶端語言 → 伺服器預設。
- 文本來源：其他插件啟動時註冊預設；管理員可用指令或 SQL 覆寫，插件不會蓋回去。
- 跨伺服器同步：**不自動同步**，靠 `/i18n reload`、`/vi18n reload`。
- 回傳格式：String 與 Adventure Component，文本為 MiniMessage，`{0}` 參數。2026-12-07 起另有具名參數 `{name}`（`Arg`）、`Messages`／`Audience` 便利層與 jar 內語言檔，見 `api-usability.md`。

## 自行決定（已告知使用者）
- 玩家語言在登入時重讀該玩家一列（一次主鍵查詢）。理由：proxy 與後端共用玩家語言，完全不同步會讓 /lang 在 proxy 端要等重開才生效。
- `source` 放進主鍵，default 與 custom 兩列並存：插件更新預設文本不影響覆寫；reset 只要刪 custom 列。
- 查找層：custom → 本次 registered → DB 中的 default。最後一層只在 `store-default-texts: true` 時存在（見 `storage-modes.md`）；開啟時沒裝該插件的伺服器（例如 proxy）也查得到其文本。
- 註冊預設時與 DB 已存內容比對，相同不寫入（每次開機不會重寫）。
- 玩家語言寫入會合併：同一玩家在背景寫入前多次變更，只寫最後一次。
- 2026-12-25：寫入改由 `PendingWrites` 保留到資料庫確認為止，失敗會重試，登入與 reload 以未存的值為準；玩家語言與記憶體相同時也寫入（proxy 與後端各有快取，不能用自己的快取判斷資料庫內容）。
- 參數用 MiniMessage `Placeholder.unparsed`／`component` 代入，不拼字串，防止玩家輸入被解析成標籤（如 click/run_command）。
- API 獨立 `api` 模組、不 relocate；Provider 為 static holder，只允許註冊一次。
- Velocity 在建構子完成初始化與 API 註冊（相依插件的 ProxyInitializeEvent 順序不保證時仍可取得）。
- 資料庫：MariaDB Connector/J 3.5.11（2026-12-25 升 4.0.0）+ HikariCP 7.1.0（relocate）；後來加入 SQLite 並設為預設（見 `storage-modes.md`）。連不上 → memory-only，不中止插件。
- 設定檔用 SnakeYAML 讀（兩平台都有提供），兩平台同一格式；預設檔放在 jar 的 `essentialsi18n/config.yml`，避免與其他 jar 的 `config.yml` 撞名。

## 踩到的問題
- maven-shade-plugin 3.6.0 的 ASM 不支援 class 版本 69 → 升 3.6.2 並指定 ASM 9.11.1。
- 插件資料夾在第一次啟動才建立，ABMPT `file_write` 不會建父資料夾 → 先開機一次（memory-only）再寫設定、重開。

## 驗證（2026-12-04，第一版 API）
環境：`essentialsi18n-proxy` + `essentialsi18n-b`（含 I18NTest），同一 MySQL、prefix `essentialsi18n_`。
當時 `store-default-texts` 尚未存在（行為等同 `true`），權限也還是預設允許；這兩點之後的行為見 `storage-modes.md`、`security-audit.md`。

### 建置
- 兩個 jar 都沒有未 relocate 的 `com/zaxxer`、`org/mariadb`；`META-INF/services/java.sql.Driver` 指向 relocate 後的類別。
- Velocity jar 含 `velocity-plugin.json`（id `essentialsi18n`）。

### 功能（bot `EI18N_Bot_1` 經 proxy）
- 載入順序 EssentialsI18N → I18NTest，`EssentialsI18NProvider.get()` 成功，0 error。
- 客戶端 en_us → 英文；`/lang zh_tw` → 中文；`/lang auto` → 回到客戶端語言。
- 只有 en_us 的 key → 回退預設語言；不存在的 key → `i18ntest:no-such-key`。
- （當時的測試指令，現已移除）`/i18ntest echo <red>injected</red> {0} <click:run_command:/op x>hi` → 原樣顯示，未被解析成標籤。
- 覆寫：console `i18n set` 立即生效；重開後端（I18NTest 重新註冊預設）後覆寫與玩家語言都還在。
- 不自動同步：proxy 在 `vi18n reload` 前看到舊文本，reload 後看到覆寫。
- 登入重讀：後端設定的語言，bot 重連後 proxy 立即套用。
- `i18n reset` → 恢復插件預設。
- 移除 hello 後重新部署：`/hello`、`/vhello` → Unknown command，其餘正常。

### 未驗證
- 「預設內容相同時不重寫 DB」只從程式邏輯確認，未查 DB 寫入紀錄。

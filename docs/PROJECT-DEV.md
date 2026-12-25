# EssentialsI18N 開發說明

> 最後修改：2026-12-25 ｜ 基於 commit：`a2c14b3`

## 環境
- JDK 25、Maven 3.x
- Paper：`io.papermc.paper:paper-api:26.2.build.135-stable`（`provided`）。Folia 沒有 26.2 的 `folia-api`，以 paper-api 搭配 `folia-supported: true`。
- Velocity：`com.velocitypowered:velocity-api:4.3.1`（`provided`）。
- 平台提供（`provided`）：Adventure／MiniMessage 5.2.0、SnakeYAML、Gson、slf4j。
- 打包進 jar 並 relocate 到 `com.sparxilium.essentialsi18n.libs`：HikariCP、MariaDB Connector/J 4.0.0。
- SQLite driver（`org.xerial:sqlite-jdbc` 3.49.1.0）：Paper／Folia 由伺服器提供；**只有 Velocity jar 內附**（jar 因此約 15 MB；不可 relocate，因為原生程式庫的 JNI 名稱綁定 `org.sqlite`）。

## 建置
```
mvn package
```
| 產出 | 用途 |
|------|------|
| `paper/target/EssentialsI18N-Paper-<version>.jar` | Folia／Paper 插件 |
| `velocity/target/EssentialsI18N-Velocity-<version>.jar` | Velocity 插件 |
| `api/target/essentialsi18n-api-<version>.jar` | 給其他插件編譯用 |
| `testplugins/<json\|enum\|replace>/target/I18NTest-<Json\|Enum\|Replace>-<version>.jar` | 三個 API 範例插件（Paper），不隨正式版發佈 |

## 模組
| 模組 | 說明 |
|------|------|
| `api` | 公開 API：`EssentialsI18NProvider`、`I18n`、`Messages`、`Arg`。**套件不可 relocate**，其他插件以原名稱呼叫；修改需維持相容 |
| `common` | 與平台無關的實作：`I18nService`（快取與查找）、`storage/SqlStorage`、`PendingWrites`（未儲存的寫入）、`PluginConfig`、`command/CommandLogic`、`BuiltinTexts`。不得引用任何平台 API |
| `paper` | Folia／Paper 進入點 `EssentialsI18NPaper`：建立 Brigadier 指令樹、登入事件 |
| `velocity` | Velocity 進入點 `EssentialsI18NVelocity`：同上；`velocity-plugin.json` 由 `@Plugin` 產生 |
| `testplugins` | 三個範例插件 I18NTest-Json、I18NTest-Enum、I18NTest-Replace，同樣功能各用一種寫法（見下方「範例插件」） |

## I18N 架構
- **啟動**（`Bootstrap.start`）：讀 `config.yml` → 開啟儲存（SQLite 或 MySQL）→ 一次載入文本與玩家語言到記憶體 → 註冊內建文本 → `EssentialsI18NProvider.register`。
  - Paper 在 `onEnable`；相依插件以 `load: BEFORE` 確保之後才啟用。
  - Velocity 在**建構子**，讓相依插件的建構子或 `ProxyInitializeEvent` 都能取得 API。
- **查詢**只讀記憶體（`ConcurrentHashMap`），任何執行緒皆可呼叫。
  - 文本查找：指定語言 → 預設語言；每個語言依序看「管理員覆寫 → 本次執行註冊的預設 → 資料庫中的預設」。最後一層只在 `store-default-texts: true` 時才讀寫。
  - 玩家語言：自選 → 客戶端語言（平台以 `Function<UUID, Locale>` 提供）→ 預設語言。
- **同步**：不自動同步其他伺服器的快取，需 `/i18n reload`。例外：玩家登入時（Paper `AsyncPlayerPreLoginEvent`、Velocity `LoginEvent`）重新讀取該玩家的語言。
- **參數格式化**（`TextFormatter`）：`{n}` 轉成 `<argN>` 標籤，`{name}` 只在有傳入同名 `Arg` 時轉成 `<ph_name>`，再以 MiniMessage placeholder 代入（字串用 `unparsed`），避免標籤注入。不可改成字串拼接。
- **便利層**：`I18n.namespace(ns)` 回傳 `Messages`（`NamespacedMessages`，只是帶入 namespace 轉呼叫）。`Audience` 版本是 API 的 default method，以 `Identity.UUID` 判斷玩家，沒有的（console）用預設語言；`send` 用 `forEachAudience` 拆開群組。
- **語言檔**（`LangResources`）：直接開啟 anchor 類別所在的 jar 讀取，不經 ClassLoader，避免 `join-classpath` 時讀到其他插件的同名檔。`YamlTexts` 用 `SafeConstructor`、別名上限 10；`JsonTexts` 用 Gson 嚴格模式、深度上限 32；兩者都禁止重複 key，共用 `YamlTexts.flatten`。

### 寫入
- 交給單一背景執行緒（`EssentialsI18N-DB`）依序執行，不阻塞遊戲執行緒。
- 尚未存進資料庫的內容放在 `PendingWrites`，同一個對象只留最新的值，洗指令不會讓佇列變長。
- 寫入失敗會保留並重試（間隔 5 到 60 秒）；資料庫正常卻連續 5 次拒絕同一筆時才放棄並記錄。
- 登入重讀與 `reload` 以尚未存的內容為準，不會被資料庫的舊資料蓋掉。
- 玩家語言即使和記憶體相同也要寫入，因為資料庫那一列可能已被其他伺服器改掉。
- 關機時最多等 10 秒寫完，沒存到的筆數會記錄在日誌。

## 範例插件（I18NTest-Json／Enum／Replace）
- 說明與三種寫法的比較在 [I18N-API.md](I18N-API.md) 第 5 節。只部署到測試伺服器，不發佈到 Releases 或 Maven。
- `testplugins/` 是聚合 pom（`i18ntest-parent`），`json`、`enum`、`replace` 各是一個獨立插件；resource filtering、LICENSE 打包、相依都繼承自聚合 pom。
- 插件內的指令可以共用類別與文本；三個插件之間不共用任何東西。
- 新增範例時，三個插件各加：指令類別、文本、`paper-plugin.yml` 的 `default: false` 權限（掛到父權限）、`Permissions` 常數，`.requires` 用 `Permissions.allowed`，最後在主類別註冊。

## 儲存
- `storage.type`：`sqlite`（預設，`<資料夾>/data.db`，WAL 模式、單一連線）或 `mysql`。兩者共用 `SqlStorage`，差異集中在 `Dialect`（建表與 upsert 語法）。
- `storage.store-default-texts`（預設 `false`）：false 時不寫入、也不載入 `source = 'default'` 的列；資料庫只有 `custom` 與玩家語言。
- 舊版的 `database:` 區段已不再讀取，偵測到時記錄警告並使用 SQLite。
- 開啟失敗時以 memory-only 模式繼續運作並記錄錯誤，直到重啟。例外：確定資料庫無法提供要求的加密時不啟動（見下）。
- **MySQL 加密**：`ssl-mode` 預設 `verify-full`（加密並驗證憑證），設定檔沒寫時也是；只接受 `verify-full`、`verify-ca`、`trust`、`disable`，其他值拒絕載入。不提供 driver 的 `allow`，因為它會退回明文。啟動日誌會寫出資料庫回報的加密狀態。
- **無法加密就停用**：`TlsUnavailableException.matches` 判斷失敗原因。伺服器沒有 TLS、憑證無法驗證、TLS 交握被拒絕 → 記錄 ERROR 並停用（Paper `disablePlugin`；Velocity 從建構子拋出，不載入）。逾時、拒絕連線、交握中途斷線、密碼錯誤 → memory-only。其中兩種只能比對 driver 的訊息文字，升級 MariaDB Connector/J 時要重新確認。
- **MySQL 逾時**：連線 4 秒、等待回應 10 秒、取得連線池連線 5 秒。資料庫卡死時，登入最多等約 10 秒，之後沿用記憶體中的語言。

## 資料表（prefix 預設 `essentialsi18n_`）
| 資料表 | 欄位 | 說明 |
|--------|------|------|
| `<prefix>texts` | `namespace, text_key, locale, source, content, updated_at`；PK 為前四欄 | `source` 為 `default`（插件註冊）或 `custom`（管理員覆寫），兩者並存，`reset` 只刪 `custom` |
| `<prefix>players` | `uuid, locale, updated_at` | 玩家自選語言；選 `auto` 時刪除該列 |

- MySQL：字元集 `utf8mb4`、定序 `utf8mb4_bin`（key 區分大小寫）。SQLite：預設 BINARY 定序，同樣區分大小寫。
- table prefix 會直接拼進 SQL，`PluginConfig` 限制只能用英數與底線；其他值一律用 PreparedStatement。

## 慣例
- 權限命名 `essentialsi18n.<功能>`，常數集中在 `common` 的 `Permissions`。
- 新增或修改指令、權限時，要一起更新 [PERMISSIONS.md](PERMISSIONS.md)。
- Paper：每個指令用 `.requires(...)` 檢查，並在 `paper-plugin.yml` 宣告、加入 `essentialsi18n.*` 的 `children`。
- **所有權限預設不給（含 OP）**：`paper-plugin.yml` 一律 `default: false`；給了才能用。
- Paper 的 console／RCON 只算 OP，拿不到 `default: false` 的權限，因此 `.requires` 統一走 `allowed(src, perm)`：console 與 RCON 放行，其他（玩家、指令方塊）看 `hasPermission`。
- Velocity：一律 `hasPermission(...)`（UNDEFINED 視為沒有）；不要再用 `getPermissionValue(...) != Tristate.FALSE`。
- 資料庫：所有值一律用 `PreparedStatement` 的 `?` 綁定；SQL 字串只能拼接來自設定檔、且經過 regex 驗證的識別字（表名 prefix、JDBC URL 的 host／database）或白名單值（`ssl-mode`）。玩家輸入的語言代碼須通過 `Locales` 格式檢查，`/lang` 另外只接受 `availableLocales()` 內的語言。
- proxy 與後端的指令不可同名，否則 proxy 會攔截，後端收不到（因此 Velocity 指令加 `v` 前綴）。
- 本插件自己的訊息也透過 I18N（namespace `essentialsi18n`，見 `BuiltinTexts`）；新增訊息時 `en_us` 與 `zh_tw` 都要加。
- Folia 不可使用 `BukkitScheduler`。資料庫 I/O 一律走 `I18nService` 的背景執行緒，或可阻塞的登入事件。
- **註釋一律中英雙語**（全部模組，含 testplugins）：
  - 每個類別、方法、建構子、事件處理器都寫 javadoc；`@param`／`@return`／`@throws` 寫成「English / 中文」。
  - 說明段落先寫英文，`<br>` 後接中文；行內 `//` 與 YAML 的 `#` 註解也是英文一行、中文一行。
  - 覆寫介面的方法寫「See {@link I18n}. / 見 …」，參數說明沿用介面。
  - `javadoc -Xdoclint:all`（預設可見度）不可有錯誤或缺少 `@param`／`@return` 的警告。
  - 會被 Maven filtering 的檔案（`paper-plugin.yml`、`java-templates/BuildConstants.java`）註解裡不可出現 `${…}`。
  - `api` 的 javadoc 會打包成 javadoc jar 發佈到 Maven 倉庫，其他插件開發者在 IDE 看得到。

## 建置注意
- `common/src/main/java-templates/` 由 templating-maven-plugin 產生 `BuildConstants`，供 Velocity 的 `@Plugin` 使用。
- JDK 23 起預設不執行 annotation processor，velocity 模組以 `<proc>full</proc>` 開啟；移除會導致 jar 缺少 `velocity-plugin.json`。
- 編譯一律開 `-Xlint:deprecation`（parent pom），建置不應出現 deprecation 警告；不要用 `@Deprecated` API，也不要用 `@SuppressWarnings("deprecation")` 蓋掉。
- maven-shade-plugin 搭配 ASM 9.11.1，才能 relocate Java 25（class 版本 69）的類別。
- 授權 AGPL-3.0-or-later：根目錄 `LICENSE` 由 `api`（shade 進兩個插件 jar）與 `testplugins` 的三個範例插件打包成 `META-INF/LICENSE`。新增要打包的相依前，先確認授權與 AGPL-3.0 相容。

## 版本、CI 與發佈
版本號規則、GitHub Actions、Maven 倉庫與發佈正式版的方式見 [RELEASING.md](RELEASING.md)。

## Git
- repo 使用 SHA-256 object format，需 Git 2.29 以上；新 clone 會沿用。
- 主分支 `main`。

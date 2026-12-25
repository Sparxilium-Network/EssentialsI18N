# EssentialsI18N 開發說明

> 最後修改：2026-12-25 ｜ 基於 commit：`a7f5136`

## 環境
- JDK 25、Maven 3.x
- Paper：`io.papermc.paper:paper-api:26.2.build.135-stable`（`provided`）。Folia 沒有 26.2 的 `folia-api`，以 paper-api 搭配 `folia-supported: true`。
- Velocity：`com.velocitypowered:velocity-api:4.3.1`（`provided`）。
- 平台提供（`provided`）：Adventure／MiniMessage 5.2.0、SnakeYAML、slf4j。
- 打包進 jar 並 relocate 到 `com.sparxilium.essentialsi18n.libs`：HikariCP、MariaDB Connector/J 4.0.0。
- SQLite driver（`org.xerial:sqlite-jdbc` 3.49.1.0）：Paper／Folia 由伺服器提供；**只有 Velocity jar 內附**（約 13 MB，不可 relocate，因為原生程式庫的 JNI 名稱綁定 `org.sqlite`）。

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
| `api` | 公開 API：`I18n`、`EssentialsI18NProvider`。**套件不可 relocate**，其他插件以原名稱呼叫；修改需維持相容 |
| `common` | 與平台無關的實作：`I18nService`（快取與查找）、`storage/SqlStorage`、`PluginConfig`、`command/CommandLogic`、`BuiltinTexts`。不得引用任何平台 API |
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
- **寫入**交給單一背景執行緒（`EssentialsI18N-DB`）依序執行，不阻塞遊戲執行緒；關機時最多等 10 秒寫完，沒存到的筆數會記錄在日誌。
  - 尚未存進資料庫的內容放在 `PendingWrites`，同一個對象只留最新的值。寫入失敗會保留並重試（間隔 5 到 60 秒）；資料庫正常卻連續 5 次拒絕同一筆時才放棄並記錄。
  - 登入重讀與 `reload` 以尚未存的內容為準，不會被資料庫的舊資料蓋掉。
  - 玩家語言即使和記憶體相同也要寫入，因為資料庫那一列可能已被其他伺服器改掉。
- **加密**（MySQL）：`ssl-mode` 預設 `verify-full`（加密並驗證憑證），設定檔沒寫時也是；只接受 `verify-full`、`verify-ca`、`trust`、`disable`，其他值拒絕載入。不提供 driver 的 `allow`，因為它會退回明文。做不到就連線失敗並以 memory-only 運作，不會自動改用明文。啟動日誌會寫出資料庫回報的加密狀態。
- **逾時**（MySQL）：連線 4 秒、等待回應 10 秒、取得連線池連線 5 秒。資料庫卡死時，登入最多等約 10 秒，之後沿用記憶體中的語言。
- **同步**：不自動同步其他伺服器的快取，需 `/i18n reload`。例外：玩家登入時（Paper `AsyncPlayerPreLoginEvent`、Velocity `LoginEvent`）重新讀取該玩家的語言。
- **參數格式化**（`TextFormatter`）：`{n}` 轉成 `<argN>` 標籤；具名參數 `{name}`（API 的 `Arg`）只在有傳入時轉成 `<ph_name>`。兩者都以 MiniMessage placeholder 代入（字串用 `unparsed`），避免標籤注入。不可改成字串拼接。
- 儲存開啟失敗時以 memory-only 模式繼續運作並記錄錯誤。
- **給插件用的便利層**：`I18n.namespace(ns)` 回傳 `Messages`（`NamespacedMessages`，只是帶入 namespace 轉呼叫）。`Audience` 版本的方法寫成 API 的 default method：以 `Identity.UUID` pointer 判斷玩家（Paper `Player`、Velocity `ConnectedPlayer` 都有；console 沒有 → 預設語言），`send` 用 `forEachAudience` 拆開群組。
- **語言檔**：`LangResources` 直接開啟 anchor 類別所在的 jar（`CodeSource`）列出並讀取 `<dir>/<locale>.yml` 或 `.json`（同一語言兩者並存會報錯），不經 ClassLoader（避免 `join-classpath` 時讀到其他插件的同名檔）。`YamlTexts` 用 `SafeConstructor`、禁止重複 key、別名上限 10。`JsonTexts` 用 Gson `JsonReader`（STRICT）、禁止重複 key、深度上限 32；兩者共用 `YamlTexts.flatten`。Gson 由 Paper／Velocity 提供（provided，不 shade）。

## 範例插件（I18NTest-Json／Enum／Replace）
- 使用者看到的說明在 `docs/I18N-API.md` 第 5 節；決策與演變在 `.cowork/decisions/testplugin-examples.md`。
- `testplugins/` 是聚合 pom（`i18ntest-parent`，`maven.deploy.skip`），底下 `json`、`enum`、`replace` 三個模組各是一個獨立插件
  （`I18NTest-Json`、`I18NTest-Enum`、`I18NTest-Replace`），resource filtering、LICENSE 打包、相依都繼承自聚合 pom。
- 三個插件結構相同：主類別 `XxxExamplePlugin`、`KillCommand`／`HealCommand`／`PingCommand`／`MenuCommand`、共用邏輯 `Actions`，
  加上各寫法的文本工具（JSON 共用 `Messages`、enum 的 `Msg`、replace 的 `Texts`）。**插件內的指令可以共用**類別與文本；
  三個插件之間不共用任何東西（各自一個 namespace、一組 `lang/`、一組權限 `i18ntest.<json|enum|replace>.*`）。
- 指令名稱帶寫法前綴（`/json-kill`…），三個插件可以同時裝在同一台伺服器。
- 新增範例時：三個插件各加一個指令類別與文本，在各自的 `paper-plugin.yml` 加 `default: false` 權限並掛到父權限、常數加到各自的 `Permissions`，`.requires` 用 `Permissions.allowed`（console 與 RCON 放行），在主類別註冊。
- 註釋慣例與主插件相同（見「慣例」）；JSON 語言檔不能寫註解。
- 只在測試伺服器部署，不發佈到 Releases 或 Maven。

## 儲存
- `storage.type`：`sqlite`（預設，`<資料夾>/data.db`，WAL 模式、單一連線）或 `mysql`。兩者共用 `SqlStorage`，差異集中在 `Dialect`（建表與 upsert 語法）。
- `storage.store-default-texts`（預設 `false`）：false 時不寫入、也不載入 `source = 'default'` 的列；資料庫只有 `custom` 與玩家語言。
- 舊版的 `database:` 區段已不再讀取，偵測到時記錄警告並使用 SQLite。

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
- 資料庫：所有值一律用 `PreparedStatement` 的 `?` 綁定；SQL 字串只能拼接來自設定檔、且經過 regex 驗證的識別字（表名 prefix、JDBC URL 的 host／database）。玩家輸入的語言代碼須通過 `Locales` 格式檢查，`/lang` 另外只接受 `availableLocales()` 內的語言。
- 玩家語言寫入會合併：同一玩家在寫入執行前的多次變更只寫最後一次（`PendingWrites`），避免洗指令灌爆寫入佇列。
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

## 版本號
- 格式 `主版本.中版本.小版本`，只寫在 parent `pom.xml`（子模組的 `<parent><version>` 要一起改）；描述檔與 `BuildConstants` 由建置帶入。不加 `-SNAPSHOT`。
- 主版本只有專案擁有者能改；新功能、新指令、設定或資料表／API 變動升中版本（小版本歸零）；修 bug、文件、重構升小版本。一輪工作只升一次。
- 目前 pom 版本 `1.1.0`，CI 發佈 `1.1.0-SNAPSHOT` 與 `1.1.0-dev.N`。
- pom 的版本代表**下一個要發佈的正式版**。CI 的開發版自動加上 `-dev.N`（N = GitHub Actions run_number），依 SemVer：`1.0.0` < `1.0.1-dev.9` < `1.0.1-dev.10` < `1.0.1`，新舊不會混在一起。
- 正式版由專案擁有者決定何時發佈：推送 tag `X.Y.Z`（必須等於 pom 版本）即觸發 `release.yml`。發佈後 pom 要升到下一個版本，否則之後的開發版會排在已發佈的正式版之前，snapshot 也會變成已發佈版本的 `-SNAPSHOT`。
- Maven 倉庫只放正式版 `X.Y.Z` 與 `X.Y.Z-SNAPSHOT`，**不放 `-dev.N`**：Maven 不認得 `dev`，會把 `1.0.1-dev.3` 排在 `1.0.1` 之後。

## Git
- repo 使用 SHA-256 object format（`git rev-parse --show-object-format` 為 `sha256`），需 Git 2.29 以上；新 clone 會沿用。GitHub 上的 repo 同為 SHA-256。
- 主分支 `main`，remote `origin` = `https://github.com/Sparxilium-Network/EssentialsI18N.git`。

## CI（GitHub Actions）
`.github/workflows/build.yml`：
- 每次 push（任何分支，不含 tag）：JDK 25（Temurin）`mvn -B clean package`，把 Paper、Velocity、API jar 與 `SHA256SUMS` 上傳成 workflow artifact（保留 14 天）。
- 推到 `main` 時另外發佈 **pre-release**：tag `<version>-dev.<run_number>`（例如 `1.0.0-dev.7`），標題附台灣日期（例如 `1.0.0-dev.7 (2026-12-06)`），附上同一批 jar。pom 版本不是純 `X.Y.Z` 時 workflow 會失敗。範例插件不發佈。
- 發佈後自動刪除較舊的 dev pre-release（連同 tag），只保留 N 最大的 10 個；只比對 `X.Y.Z-dev.N` 格式的 pre-release，正式 release 不會被刪。
- run_number 依 workflow 計算：**不要改 workflow 檔名**，否則 N 會從 1 重新開始，新版會被當成舊版清掉。
- 推到 `main` 時另有 `snapshot` job：用 versions-maven-plugin 把版本暫時改成 `<version>-SNAPSHOT`，`mvn deploy` 到 Reposilite 的 `snapshots`。secret 沒設定時只會略過、不會失敗。

`.github/workflows/release.yml`（推送 tag `X.Y.Z`）：
- 檢查 tag 等於 pom 版本，`mvn deploy` 到 Reposilite 的 `releases`，再建立正式 GitHub Release（標為 Latest），附 Paper、Velocity、API jar 與 `SHA256SUMS`。secret 沒設定時失敗。

Maven 倉庫（Reposilite，`https://m1-repo.sparxilium.com/`）：
- parent pom 的 `<distributionManagement>` 指向 `releases`／`snapshots`，server id `sparxilium`。只發佈 parent pom 與 `essentialsi18n-api`（含 sources、javadoc）；`common`、`paper`、`velocity`、`testplugins`（含三個子模組）設 `maven.deploy.skip`。
- 帳密只放在 GitHub repo 的 environment `maven` 的 secret：`REPOSILITE_USERNAME`、`REPOSILITE_TOKEN`。token 要在 Reposilite 建 CI 專用的，只給 `releases`、`snapshots` 寫入權限。setup-java 產生的 `settings.xml` 只寫 `${env.MAVEN_USERNAME}`／`${env.MAVEN_PASSWORD}` 參照，帳密只在 deploy 那一步的環境變數中。
- 本機測試發佈用 `mvn deploy -DaltDeploymentRepository=local::file:///<資料夾>`，不要從本機直接 deploy 到 Reposilite。

安全：
- GitHub Release 只用自動提供的 `GITHUB_TOKEN`；Reposilite 帳密之外不加入其他 secret。建置 job 只有 `contents: read`，只有建立 Release 的 job 有 `contents: write`；帶 Reposilite 帳密的 job 也只有 `contents: read`。第三方 action 釘選 commit SHA（註解標版本），升級時一併更新 SHA。commit 訊息等外部值只經由 `env` 傳入 shell，不直接寫 `${{ }}` 在 `run` 裡。
- actions/checkout 需 v6.0.3 以上才支援 SHA-256 repo。

## 測試伺服器（ABMPT）
| instance | 說明 |
|----------|------|
| `essentialsi18n-proxy` | Velocity 4.3.1 proxy，玩家從這裡連線；MySQL |
| `essentialsi18n-b` | proxy 後面的 Folia 後端，含三個範例插件；MySQL |
| `essentialsi18n` | 獨立 Folia 後端，含 I18NTest，使用 SQLite（預設設定） |

- 測試 bot 名稱前綴：`EI18N_`。
- proxy 的 LuckPerms 指令是 `lpv`；proxy console 指令走 Velocircon。

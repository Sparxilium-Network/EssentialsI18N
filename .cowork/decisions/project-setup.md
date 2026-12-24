# 專案設定（2026-12-04，更新 2026-12-06）

## 命名與平台（使用者確認）
- name `EssentialsI18N`、groupId `com.sparxilium`、package `com.sparxilium.essentialsi18n`、權限前綴 `essentialsi18n.`。
- 平台：Folia 26.2（`reference-only/folia-26.2-7.jar`）。folia-api 沒有 26.2 → 相依 paper-api `26.2.build.135-stable` + `folia-supported: true`。另支援 Velocity 4.3.1（見 `velocity-support.md`）。
- 建置：Maven（本機沒有 Gradle），Java 25。

## 授權與 Git（使用者要求，2026-12-06）
- 授權 **AGPL-3.0**。使用者只說 AGPL3，採 `AGPL-3.0-or-later`（GNU 建議寫法，也與同組織的 ABMPT-TestDummy 一致）。根目錄 `LICENSE` 沿用 GitHub 建立 repo 時的 AGPL-3.0 全文（與 gnu.org 原文只差附錄範例的一處換行），pom 有 `<licenses>`，jar 內附 `META-INF/LICENSE`。
- 相依授權皆與 AGPL-3.0 相容：HikariCP、sqlite-jdbc（Apache-2.0）、MariaDB Connector/J（LGPL-2.1-or-later）；Paper／Velocity API 不打包。
- Git 改用 **SHA-256** object format。原本 SHA-1 的 6 個 commit 以 `git fast-export | fast-import` 轉入新 repo：檔案內容、commit 訊息、作者與時間都相同，只有 hash 改變（例 `6351910` → `dd7d270`）。2026-12-04 的 `.cowork`／文件裡若提到舊 hash，對照：

  | SHA-1 | SHA-256 | commit |
  |-------|---------|--------|
  | `8f6d104` | `d157535` | Initialize EssentialsI18N Hello World plugin |
  | `4e32ec9` | `84ccf74` | Add Velocity support with multi-module build |
  | `c247919` | `b439ffb` | Add shared I18N API with SQL-backed cache |
  | `7fad076` | `930d6d3` | Remove example hello commands |
  | `39e6bb0` | `ad19ef3` | Add SQLite storage and make default-text persistence opt-in |
  | `6351910` | `dd7d270` | Make permissions default-deny and coalesce language writes |

- 舊 SHA-1 repo 備份：`C:\code\EssentialsI18N-sha1-backup.git`（bare mirror，確認無誤後可刪）。
- Remote：`origin` = `https://github.com/Sparxilium-Network/EssentialsI18N.git`（GitHub 上已是 SHA-256 repo），主分支 `main`。遠端原本只有 GitHub 建立時的 `Initial commit`（只有 LICENSE），以 `--allow-unrelated-histories` 合併；LICENSE 衝突只差一處換行，採遠端版本。本機分支 `master` 已改名為 `main`。push 一律等使用者明確要求。

## 測試環境（ABMPT）
| instance | 用途 | 儲存 |
|----------|------|------|
| `essentialsi18n` | 獨立 Folia 後端，含舊版 I18NTest（未更新） | SQLite（預設設定） |
| `essentialsi18n-proxy` | Velocity 4.3.1 proxy | MySQL |
| `essentialsi18n-b` | proxy 後的 Folia 後端，含 I18NTest-Json／Enum／Replace（2026-12-13 起） | MySQL（與 proxy 共用） |

- 插件以 `reference-only/` 為準，除 core jar 外全部必裝：abmbt-uuid-convert、FreedomChat、LuckPerms、NextEco、VaultUnlocked、ViaVersion、ViaBackwards。建立 instance 時 `default_plugins: []`。
- `reference-only/.env` 有資料庫設定 → LuckPerms（prefix `luckperms_`）、NextEco（`nexteco_`）用 MySQL；proxy 與後端共用 LuckPerms 資料庫，權限全網一致（proxy 端指令 `lpv`）。密碼一律以腳本經 MCP 寫入，不進對話。
- 測試 bot 一律用 `EI18N_` 前綴（早期 `EI18N_Bot_1`；之後 `EI18N_En`＝en_us、`EI18N_Tw`＝zh_tw），只操作自己的 bot，測完移除。
- 只操作本專案的 instance（`essentialsi18n*`），不碰其他專案的 instance。
- ABMPT `file_write` 不建父資料夾：插件資料夾要先開機一次才存在，再寫設定、重開。

## 註釋語言（2026-12-08）
- 使用者要求「整個插件都做中英雙語註釋，加上 javadoc @param，javadoc 也做雙語」，追問後確認範圍是「整個插件包含測試全部都要」。
- 全部模組（api、common、paper、velocity、testplugin）的 javadoc 與 `//`／`#` 註解都是英文＋繁體中文，
  規則見 `docs/PROJECT-DEV.md`「慣例」。`config.yml`、`paper-plugin.yml` 的註解也是雙語（伺服器管理者會看到 config.yml）。
- 驗證：以腳本比對 22 個 Java 檔去除註解與空白後和修改前完全相同（只改註解）；`mvn clean package` 通過；
  `javadoc -Xdoclint:all` 在預設可見度只剩 2 個「use of default constructor」警告（Paper 主類別、I18NTest 主類別，
  補上需要新增程式碼，未處理）；`-Dshow=private` 時另有私有欄位／私有建構子「no comment」警告（私有欄位用 `//` 雙語註解）。
- 只改註解，未重新部署到測試伺服器。

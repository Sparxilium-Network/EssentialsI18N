# 專案設定（更新 2026-12-25）

## 命名與平台（使用者確認）
- name `EssentialsI18N`、groupId `com.sparxilium`、package `com.sparxilium.essentialsi18n`、權限前綴 `essentialsi18n.`。
- 平台：Folia 26.2 與 Velocity 4.3.1（見 `velocity-support.md`）。folia-api 沒有 26.2 → 相依 paper-api `26.2.build.135-stable`＋`folia-supported: true`。
- 建置：Maven、Java 25。

## 授權（使用者要求）
- 使用者只說 AGPL3，採 `AGPL-3.0-or-later`（GNU 建議寫法）。`LICENSE` 為 AGPL-3.0 全文，pom 有 `<licenses>`，jar 內附 `META-INF/LICENSE`。
- 打包的相依皆與 AGPL-3.0 相容：HikariCP、sqlite-jdbc（Apache-2.0）、MariaDB Connector/J（LGPL-2.1-or-later）。Paper／Velocity API 不打包。

## Git（使用者要求）
- SHA-256 object format。最早 6 個 commit 是從 SHA-1 repo 轉入，內容、訊息、作者、時間都相同，只有 hash 不同。
- 主分支 `main`；push 一律等使用者明確要求。

## 本機參考資料
- 位置是 `.reference-only/`（2026-12-25 使用者確認以此為準；舊名 `reference-only/` 已不使用，`.gitignore` 仍保留舊名以防誤加）。不進 Git。
- 內容：測試伺服器的 core jar、要安裝的第三方插件 jar（與 core 放在同一層，沒有 `plugin/` 子資料夾）、資料庫設定 `.env`。要裝哪些插件、用哪個版本，以資料夾當時的內容為準，不在這裡列清單。

## 測試環境（ABMPT）
| instance | 用途 | 儲存 |
|----------|------|------|
| `essentialsi18n` | 獨立 Folia 後端（2026-12-25 仍是 1.0.2） | SQLite |
| `essentialsi18n-proxy` | Velocity proxy | MySQL，TLS |
| `essentialsi18n-b` | proxy 後的 Folia 後端，含三個範例插件 | MySQL，TLS，與 proxy 共用 |

- 建立 instance 時 `default_plugins: []`，插件改由 `.reference-only/` 部署，除 core jar 外全部安裝。
- 有 `.env` → 支援 SQL 的插件都用 MySQL；proxy 與後端的 LuckPerms 共用資料庫，權限全網一致。密碼以腳本經 MCP 寫入，不進對話。
- 測試 bot 用 `EI18N_` 前綴，測完移除 bot 與權限。只操作 `essentialsi18n*` 的 instance；資料庫與其他專案共用，不可執行破壞性語句。
- 插件資料夾第一次開機才會建立，之後才能用 `file_write` 寫設定。

## 註釋（使用者要求，2026-12-08）
- 全部模組（含 testplugins）的 javadoc 與註解都是中英雙語，規則見 `docs/PROJECT-DEV.md`「慣例」。

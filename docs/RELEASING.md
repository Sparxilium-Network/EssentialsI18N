# 版本與發佈

> 最後修改：2026-12-25 ｜ 基於 commit：`a2c14b3`

版本號規則、CI 做了什麼，以及如何發佈正式版。開發說明見 [PROJECT-DEV.md](PROJECT-DEV.md)。

## 版本號
- 格式 `主版本.中版本.小版本`，寫在 parent `pom.xml`（子模組的 `<parent><version>` 要一起改），不加 `-SNAPSHOT`；描述檔與 `BuildConstants` 由建置帶入。
- 主版本只有專案擁有者能改；新功能、新指令、設定或資料表／API 變動升中版本（小版本歸零）；修 bug、文件、重構升小版本。一輪工作只升一次。
- pom 的版本代表**下一個要發佈的正式版**，後綴由 CI 加上：

| 版本 | 例子 | 位置 |
|------|------|------|
| 正式版 `X.Y.Z` | `1.2.0` | GitHub Release、Maven `releases` |
| 開發版 `X.Y.Z-dev.N`（N = GitHub Actions run_number） | `1.2.0-dev.3` | GitHub pre-release |
| 快照 `X.Y.Z-SNAPSHOT` | `1.2.0-SNAPSHOT` | Maven `snapshots` |

- 依 SemVer：`1.0.0` < `1.0.1-dev.9` < `1.0.1-dev.10` < `1.0.1`。Maven 不認得 `dev`，會把它排在正式版之後，所以 Maven 倉庫**不放 `-dev.N`**。

## 發佈正式版
由專案擁有者決定何時發佈：
1. 確認 pom 版本就是要發佈的版本，而且已推送到 `main`。
2. 推送 tag `X.Y.Z`（必須等於 pom 版本），觸發 `release.yml`。
3. 發佈後把 pom 升到下一個版本。不升的話，之後的開發版會排在已發佈的正式版之前。

## CI（GitHub Actions）
`.github/workflows/build.yml`（每次 push，任何分支，不含 tag）：
- `mvn clean package`，把 Paper、Velocity、API jar 與 `SHA256SUMS` 上傳成 artifact（保留 14 天）。範例插件不包含在內。
- 推到 `main` 時：
  - 發佈 pre-release `X.Y.Z-dev.N`，標題附台灣日期。只保留 N 最大的 10 個，較舊的連同 tag 刪除；正式 release 不會被刪。
  - 發佈 `X.Y.Z-SNAPSHOT` 到 Maven `snapshots`；secret 沒設定時略過。
- pom 版本不是純 `X.Y.Z` 時，發佈會失敗。
- **不要改 workflow 檔名**：run_number 依 workflow 計算，改名後 N 會從 1 開始，新版會被當成舊版清掉。

`.github/workflows/release.yml`（推送 tag `X.Y.Z`）：
- 檢查 tag 等於 pom 版本 → 發佈到 Maven `releases` → 建立 GitHub Release（標為 Latest）。secret 沒設定時失敗。

## Maven 倉庫
- Reposilite：`https://m1-repo.sparxilium.com/`，server id `sparxilium`，位置寫在 parent pom 的 `<distributionManagement>`。
- 只發佈 parent pom 與 `essentialsi18n-api`（含 sources、javadoc）；其他模組設 `maven.deploy.skip`。
- 帳密只放在 GitHub environment `maven` 的 secret：`REPOSILITE_USERNAME`、`REPOSILITE_TOKEN`。token 要用 CI 專用的，只給 `releases`、`snapshots` 寫入權限。不從本機發佈。

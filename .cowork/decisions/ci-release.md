# CI、版本與 pre-release（2026-12-06，更新 2026-12-08）

## 使用者要求
- GitHub Actions：push 時建置並發佈 pre-release。

## 實作決定
- 觸發：所有分支的 push 都建置（tag push 不觸發）；**只有 `main` 發佈 pre-release**，避免功能分支產生大量 release。使用者若要每個分支都發佈，改掉 `prerelease` job 的 `if` 即可。
- tag：**`X.Y.Z-dev.N`**（使用者選定，2026-12-06）。`X.Y.Z` = pom 版本（下一個正式版），`N` = `github.run_number`；標題 `X.Y.Z-dev.N (YYYY-MM-DD)`，日期為台灣時間。附檔：Paper、Velocity、API jar 與 `SHA256SUMS`；I18NTest 不發佈。
  - 演變：`v<version>-build.<run_number>` → 使用者要求「版本-YYYY-MM-DD」→ 討論後改為 `X.Y.Z-dev.N`。
  - 捨棄「版本-日期」的原因：依 SemVer 它是 `X.Y.Z` 的 pre-release，排在正式版之前；正式版發佈後若版本沒升，之後的 dev build 會被 Modrinth、Hangar、更新檢查視為比正式版舊。同一天多次推送還得刪除重建 release，下載過的人追不回版本。
  - 參考其他插件（2026-12-06 以 `gh api` 查 release）：Multiverse-Core `5.8.2-pre.1`／`pre.2`、Towny 第 4 位遞增、Plan `5.9.<build>`、ProtocolLib 單一 `dev-build`、LuckPerms patch = commit 數；共通點是開發版帶單調遞增的數字、不用日期當版本、不刪除重建。
  - GitHub 文件沒有說明 Releases 頁面的排序方式；「Latest」只會是最新的非 pre-release。因此正確排序靠版本號本身。
  - 數字用 `.` 分隔，SemVer 以數字比較（dev.9 < dev.10）。Maven 不認得 `dev`，會排在正式版之後；因此 Maven 倉庫只放正式版與 `-SNAPSHOT`（見 `maven-repo.md`）。
- 清理：每次發佈後只保留 N 最大的 10 個 `X.Y.Z-dev.N` pre-release（`gh release delete --cleanup-tag`）。jq 篩選用 `[.]` 而不是 `\.`，避免 YAML／shell／jq 三層跳脫出錯。
- pom 版本必須是純 `X.Y.Z`，否則 workflow 失敗（避免出現 `1.0.0-SNAPSHOT-dev.3`）。
- 正式版：推送 tag `X.Y.Z` 觸發 `release.yml`（發佈到 Maven releases ＋ GitHub Release，見 `maven-repo.md`）；何時發佈由使用者決定。發佈後 pom 要升版。
- 安全（開發指引：建立 CI 當下就處理安全）：
  - 建立 pre-release 不新增 secret，只用 `GITHUB_TOKEN`（Maven 倉庫的帳密見 `maven-repo.md`）；workflow 預設 `contents: read`，只有發佈 job `contents: write`，建置（會執行 Maven plugin）的 job 拿不到寫入權限。
  - 第三方 action 釘選 commit SHA：checkout v7.0.1 `3d3c42e5…`、setup-java v6.3.0 `d1374f8a…`、upload-artifact v7.0.2 `cf430e03…`、download-artifact v8.0.2 `9000827c…`（2026-12-06 以 `gh api` 查詢 tag 對應的 commit）。
  - `persist-credentials: false`，checkout 後不留 token。
  - commit 訊息只經由 `env` 傳入，避免 `${{ }}` 直接展開造成指令注入。
- repo 是 SHA-256：actions/checkout 在 v6.0.3 修正了 SHA-256 repo 的 init（release notes「Fix checkout init for SHA-256 repositories」），因此用 v7.0.1。
- repo 為 PUBLIC，pre-release 對所有人可見。

## 依開發指引 v4 一併調整
- 版本 `0.1.0-SNAPSHOT` → `1.0.0`（0.5：新專案初始版本 1.0.0、不加 SNAPSHOT；尚未發佈過，所以直接定為初始版本）。
- parent pom 編譯開 `-Xlint:deprecation`（D.7）；目前建置沒有 deprecation 警告，原始碼沒有 `ChatColor`、`§`、`BukkitScheduler` 等舊 API。
- README 權限預設欄改為「無（需授權）」（D.3）。

## 驗證
- 本機 `mvn -B -ntp clean package` 成功，產出 `*-1.0.0.jar`；effective-pom 確認五個模組都帶 `-Xlint:deprecation`，velocity 仍有 `<proc>full</proc>`。
- workflow YAML 以 SnakeYAML 解析成功；本機模擬 Collect jars 步驟，`dist/` 只有三個 jar（不含 `original-*`）與 `SHA256SUMS`。
- tag 與版本檢查以 bash 實測：`1.0.0` 通過、`1.0.0-SNAPSHOT`／`1.0` 被拒；tag `1.0.0-dev.7 (2026-12-06)`。
- jq 篩選以 `gh release list --jq` 對真實 repo 實測：Multiverse-Core 換成 `-pre` 時只選出 `X.Y.Z-pre.N`（不含正式版與無編號的 `5.8.3-pre`）；Towny 的 4 位數版本不會被選中。清理排序以亂序的 1–14（跨 1.0.0／1.0.1、跨過 9→10）模擬，刪除的是 1–4。
- GitHub 實際執行（2026-12-07 查 `gh run list`）：run `47712007263`（push `main`）成功，建立 pre-release `1.0.0-dev.1 (2026-12-07)`。
- **未驗證**：保留 10 個的清理（尚未超過 10 個）、`release.yml`（尚未推送正式版 tag）。

## 版本號
- 2026-12-06 依開發指引 v4 定為 `1.0.0`（見上節）。
- 2026-12-08 使用者要求「版號 1.0.1-快照」：pom 改為 `1.0.1`，CI 推到 `main` 時自動發佈 `1.0.1-SNAPSHOT`（Maven snapshots）與 `1.0.1-dev.N`（GitHub pre-release）。
  pom 本身不寫 `-SNAPSHOT`，因為 workflow 要求 pom 是純 `X.Y.Z`，`-SNAPSHOT` 由 CI 加上。
  1.0.0 從未發佈正式版。
- 2026-12-14 升 `1.0.2`（小版本：範例插件拆成三個、修正範例指令的 console／RCON 權限）。使用者確認依開發指引 0.5「每輪工作升一次版」，即使 1.0.1 從未發佈正式版也照升（1.0.1 只留下 snapshot 與 dev pre-release）。之後第一個正式版是當時的 pom 版本。
- 2026-12-25 升 `1.1.0`（中版本：MySQL 連線改為預設加密、MariaDB driver 4.0.0；同一輪也修正玩家語言與覆寫的儲存問題、資料庫逾時、`/help` 顯示）

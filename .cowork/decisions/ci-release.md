# CI 與 pre-release（2026-12-06）

## 使用者要求
- GitHub Actions：push 時建置並發佈 pre-release。

## 實作決定
- 觸發：所有分支的 push 都建置（tag push 不觸發）；**只有 `main` 發佈 pre-release**，避免功能分支產生大量 release。使用者若要每個分支都發佈，改掉 `prerelease` job 的 `if` 即可。
- tag 與名稱：使用者指定「版本-YYYY-MM-DD」，例如 `1.0.0-2026-12-06`（不加 `v`），日期用台灣時間（`TZ=Asia/Taipei`），`--target` 為該次 commit。
  - 同一天多次推送：自行決定**以新建置取代**當天的 pre-release（`gh release delete --cleanup-tag` 後重建），維持使用者指定的格式不加後綴；只在既有的是 pre-release 時才刪，正式 release 不動（建立會失敗）。`prerelease` job 有全域 concurrency group，避免同時刪除重建。
  - 最初版本為 `v<version>-build.<run_number>`，已依使用者要求改掉。附檔：Paper、Velocity、API jar 與 `SHA256SUMS`；I18NTest 只是測試用，不發佈。
- 安全（開發指引：建立 CI 當下就處理安全）：
  - 不新增任何 secret，只用 `GITHUB_TOKEN`；workflow 預設 `contents: read`，只有發佈 job `contents: write`，建置（會執行 Maven plugin）的 job 拿不到寫入權限。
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
- tag 計算以 bash 實測：`VERSION=1.0.0` → `1.0.0-2026-12-06`。
- **未驗證**：實際在 GitHub 上執行（尚未 push）。第一次 push 後要確認兩個 job 都成功、release 標為 pre-release。

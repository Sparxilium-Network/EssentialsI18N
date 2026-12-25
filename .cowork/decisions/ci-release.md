# CI、版本與 pre-release（2026-12-06，更新 2026-12-25）

操作方式見 `docs/RELEASING.md`；這裡只記決策與理由。Maven 倉庫見 `maven-repo.md`。

## 決策
- 所有分支的 push 都建置；**只有 `main` 發佈 pre-release**，避免功能分支產生大量 release。
- tag 為 **`X.Y.Z-dev.N`**（使用者選定）：`X.Y.Z` 是 pom 版本（下一個正式版），`N` 是 `github.run_number`。
  - 不用「版本-日期」：依 SemVer 它排在正式版之前，正式版發佈後沒升版的話，之後的開發版會被當成較舊；同一天多次推送還得刪除重建 release。
  - 查過 Multiverse-Core、Towny、Plan、ProtocolLib、LuckPerms：共通點是單調遞增的數字、不用日期、不刪除重建。
  - `.` 分隔時 SemVer 以數字比較（dev.9 < dev.10）。
- 只保留 N 最大的 10 個 dev pre-release。jq 篩選用 `[.]` 而不是 `\.`，避免 YAML／shell／jq 三層跳脫出錯。
- pom 必須是純 `X.Y.Z`，否則 workflow 失敗。
- 正式版由使用者推送 tag `X.Y.Z` 觸發，發佈後 pom 要升版。

## 安全
- workflow 預設 `contents: read`；只有發佈 job 有 `contents: write`，執行 Maven 的 job 拿不到。
- 第三方 action 釘選 commit SHA；`persist-credentials: false`；commit 訊息只經 `env` 傳入，避免指令注入。
- repo 是 SHA-256：actions/checkout 在 v6.0.3 才修正 init，因此用 v7.0.1。

## 版本紀錄
依開發指引 0.5，每輪工作升一次，未發佈過的版本也照升（使用者確認）。目前沒有任何正式版。

| 版本 | 日期 | 級別與原因 |
|------|------|------------|
| `1.0.0` | 2026-12-06 | 初始版本 |
| `1.0.1` | 2026-12-08 | 使用者指定 |
| `1.0.2` | 2026-12-14 | 小：範例插件拆成三個 |
| `1.1.0` | 2026-12-25 | 中：MySQL 預設加密、`ssl-mode`；同輪修正儲存、逾時、`/help` |
| `1.2.0` | 2026-12-25 | 中：確定資料庫不支援加密時停用插件 |

## 驗證
- GitHub 實際執行：2026-12-07 的 `1.0.0-dev.1` 與 2026-12-08 的 `1.0.1-dev.2` 都成功（2026-12-25 以 `gh run list` 確認）。1.0.2 起的版本還沒經過 GitHub CI。
- 清理規則以模擬資料測過（跨版本、跨 9→10）。
- **未驗證**：實際清理（還沒超過 10 個）、`release.yml`（還沒推送正式版 tag）。

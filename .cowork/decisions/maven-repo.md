# Maven 倉庫（2026-12-07，更新 2026-12-25）

操作方式見 `docs/RELEASING.md`；這裡只記決策與理由。

- 使用者提供自架的 Reposilite（`https://m1-repo.sparxilium.com/`），`releases` 與 `snapshots` 可匿名讀取。因此不用 GitHub Pages（每次部署整站替換，保留舊版要另外維護）。
- 只發佈 **parent pom 與 `essentialsi18n-api`**（含 sources、javadoc）：其他插件只需要 API，而 api 的 pom 繼承 parent。其他模組 `maven.deploy.skip=true`。
- 版本：`releases` 只放 `X.Y.Z`；`snapshots` 放 `X.Y.Z-SNAPSHOT`。**不放 `-dev.N`**：Maven 不認得 `dev`，會排在正式版之後。
- 帳密：
  - 只放在 GitHub environment `maven` 的 secret，不寫進專案，也不從本機 deploy。
  - 用 CI 專用 token，只給兩個倉庫的寫入權限；`releases` 建議關閉 redeploy。
  - 帶帳密的 job 只有 `contents: read`，建立 GitHub Release 的 job 拿不到帳密。
  - secret 沒設定時，snapshot job 略過、release job 失敗。

## 驗證
- 本機 deploy 到檔案倉庫：只產生 parent 與 api；另一個專案可以從那裡解析 API。
- 2026-12-25 匿名查詢：`snapshots` 有 `1.0.0-SNAPSHOT`、`1.0.1-SNAPSHOT`、`1.1.0-SNAPSHOT`；`releases` 還沒有這個 API。
- **未驗證**：`release.yml` 上傳到 `releases`。

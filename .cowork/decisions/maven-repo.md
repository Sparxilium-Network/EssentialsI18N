# Maven 倉庫（Reposilite）（2026-12-07）

## 使用者要求
- 先問能否用 GitHub Pages 當 Maven repo；之後提供自架倉庫 `https://m1-repo.sparxilium.com/<repository>`（id `sparxilium`，名稱「M1 Repository」）。

## 實作決定
- 倉庫：Reposilite。2026-12-07 以匿名 GET 確認 `/api/maven/details` 列出 `releases`、`snapshots`，兩者可匿名讀取；`private` 回 401（不使用）。
- 只發佈 **parent pom 與 `essentialsi18n-api`**：其他插件只需要 API；api 的 pom 繼承 parent（adventure-api 版本與 scope 來自 parent 的 dependencyManagement），所以 parent pom 也要發佈。`common`、`paper`、`velocity`、`testplugins`（2026-12-13 前為 `testplugin`）設 `maven.deploy.skip=true`。api 附 sources 與 javadoc jar。
- 版本：
  - `releases`：只放正式版 `X.Y.Z`，由推送 tag `X.Y.Z` 觸發 `release.yml`（tag 必須等於 pom 版本）。
  - `snapshots`：推到 `main` 時以 `X.Y.Z-SNAPSHOT` 發佈（CI 內用 versions-maven-plugin 2.26.0 暫改版本，不 commit）。pom 版本代表下一個正式版，所以 `1.0.2-SNAPSHOT` 正好在 `1.0.1` 之後、`1.0.2` 之前。
  - **不放 `-dev.N`**：Maven 不認得 `dev`，會排在正式版之後。`-dev.N` 只用於 GitHub pre-release。
- GitHub Pages 方案捨棄：使用者已有自架倉庫；Pages 每次部署整站替換，保留舊版要另外維護分支。
- 外掛版本釘選：maven-deploy-plugin 3.1.4、maven-source-plugin 3.4.0、maven-javadoc-plugin 3.12.0（2026-12-07 查 Maven Central 的最新穩定版，不用 4.0.0-beta）。
- 安全：
  - 帳密只放在 GitHub repo 的 environment `maven` 的 secret（`REPOSILITE_USERNAME`、`REPOSILITE_TOKEN`），可加保護規則（例如限制只有 `main` 與 tag 能用）。不寫進專案、不從本機 deploy。
  - Reposilite 端建立 CI 專用 token，只給 `releases`、`snapshots` 寫入權限，不用管理員帳號。releases 建議保持不可覆寫（redeploy 關閉），已發佈版本不會被改掉。
  - setup-java 的 `server-username`／`server-password` 填環境變數名稱，產生的 `settings.xml` 只有 `${env.…}` 參照；帳密只在 deploy 步驟的 env。帶帳密的 job 只有 `contents: read`；建立 GitHub Release 的 job 才有 `contents: write`，但拿不到 Reposilite 帳密。
  - snapshot job 在 secret 未設定時略過（不讓還沒設定的 repo 每次 push 都失敗）；release job 在 secret 未設定時失敗。
- 使用端：倉庫公開讀取；文件建議 Gradle 加 `content { includeGroup("com.sparxilium") }`，只從此倉庫找 `com.sparxilium`。

## 驗證
- 本機 `mvn clean deploy -DaltDeploymentRepository=local::file:///…`：只產生 `essentialsi18n-parent-1.0.0.pom` 與 api 的 jar／sources／javadoc／pom，其他模組未發佈；沒有 javadoc 警告。
- 另建測試用 consumer 專案（獨立的 local repo）從該資料夾解析 `com.sparxilium:essentialsi18n-api:1.0.0`，`dependency:tree` 成功。
- 在專案副本上執行 versions:set `1.0.0-SNAPSHOT`：六個 pom 都改到；deploy 產生時間戳記版本 `1.0.0-<timestamp>-1`。
- 兩個 workflow 以 SnakeYAML 解析成功。
- GitHub 上的 snapshot job（2026-12-07 push `ae7cfac` 那次）成功：2026-12-08 以匿名 GET
  `snapshots/com/sparxilium/essentialsi18n-api/maven-metadata.xml` 確認有 `1.0.0-SNAPSHOT`（lastUpdated `20261206224613`）。
- **未驗證**：`release.yml` 上傳到 `releases`（尚未推送正式版 tag）。

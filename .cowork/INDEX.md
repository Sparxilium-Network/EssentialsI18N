# .cowork 索引

| 檔案 | 摘要 | 關鍵字 |
|------|------|--------|
| `decisions/project-setup.md` | 命名、平台、授權、Git、`.reference-only/`、ABMPT 測試環境 | setup, license, agpl, git, sha256, reference-only, instance, bot |
| `decisions/velocity-support.md` | 多模組兩個 jar、`<proc>full</proc>`、指令 v 前綴 | velocity, module, proxy, command |
| `decisions/i18n-design.md` | 核心設計：語言與文本來源、查找層、不自動同步、`PendingWrites` 寫入與重試 | i18n, cache, sync, write, retry, override, reload |
| `decisions/storage-modes.md` | SQLite／MySQL、預設文本不入庫、MySQL 預設加密（`ssl-mode`）、不支援加密就停用、逾時 | storage, sqlite, mysql, tls, ssl-mode, timeout, store-default-texts |
| `decisions/permissions-default-deny.md` | 權限預設不給（含 OP）、console／RCON 例外、`/help` 隱藏 | permission, default-deny, console, rcon, help |
| `decisions/ci-release.md` | `X.Y.Z-dev.N` 的理由、workflow 安全、各版本紀錄、CI 驗證狀態 | ci, github-actions, release, version |
| `decisions/maven-repo.md` | Reposilite 只發佈 parent 與 api、不放 `-dev.N`、帳密處理、目前倉庫內容 | maven, reposilite, deploy, snapshot, secret |
| `decisions/api-usability.md` | `Messages`／`Audience`／語言檔／`Arg` 的設計，沒採用的寫法與原因 | api, messages, audience, arg, lang, yaml, json, usability |
| `decisions/testplugin-examples.md` | 三個範例插件的決定與設計重點、已刪除寫法的 commit | testplugins, i18ntest, example, json, enum, replace |
| `verification/security-audit.md` | SQL 注入、權限、一般玩家攻擊測試的結果與未驗證項目 | security, sql-injection, permission, redteam |

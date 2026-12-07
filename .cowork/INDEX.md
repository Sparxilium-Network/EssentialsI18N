# .cowork 索引

| 檔案 | 摘要 | 關鍵字 |
|------|------|--------|
| `decisions/project-setup.md` | 命名、平台、AGPL-3.0 授權、Git SHA-256 遷移（含新舊 hash 對照）、ABMPT 測試環境 | setup, license, agpl, git, sha256, instance, bot |
| `decisions/velocity-support.md` | 多模組兩個 jar、Velocity 版本與 `<proc>full</proc>`、指令 v 前綴 | velocity, module, proxy, command |
| `decisions/i18n-design.md` | I18N API 設計：語言來源、default/custom、不自動同步、格式化與注入防護 | i18n, api, cache, sync, minimessage |
| `decisions/storage-modes.md` | SQLite 預設、MySQL 多台共用、預設文本選擇性入庫 | storage, sqlite, mysql, store-default-texts |
| `decisions/permissions-default-deny.md` | 所有權限預設不給（含 OP），Paper console／RCON 例外，Velocity 一律 hasPermission | permission, default-deny, console, rcon |
| `decisions/ci-release.md` | GitHub Actions 建置、main 發佈 `X.Y.Z-dev.N` pre-release（版本號方案與其他插件比較）、權限與 action 釘選、升版 1.0.0 | ci, github-actions, release, version, deprecation |
| `decisions/api-usability.md` | `Messages`（綁定 namespace）、`Audience` 送訊息與群組拆分、jar 內 YAML 語言檔；E 具名參數 `Arg` 與 JSON 語言檔（已實作）；I18NTest 範例：kill／heal／ping／menu 各有 json-xxx 與 enum-xxx 兩種寫法，每個指令一個檔案、不共用；B enum／C fluent／D Proxy／F LuckPerms 型別化常數的比較（後三者已移除，留說明）；其他開源插件做法比較 | api, messages, audience, yaml, json, arg, lang, usability, luckperms, killfeed, menu |
| `decisions/maven-repo.md` | API 發佈到 Reposilite（releases／snapshots）、只發佈 parent 與 api、不放 `-dev.N`、secret 與 token 權限、tag 觸發正式版 | maven, reposilite, deploy, snapshot, release, secret |
| `verification/i18n-api.md` | I18N API 與 I18NTest 在 proxy 網路上的功能測試 | i18n, bot, override, reload, fallback |
| `verification/storage-modes.md` | SQLite（Paper／Velocity）與 MySQL、預設文本不入庫的測試 | sqlite, mysql, persistence |
| `verification/security-audit.md` | 權限預設拒絕與 SQL 注入稽核、bot 實測、寫入合併驗證 | security, sql-injection, permission |

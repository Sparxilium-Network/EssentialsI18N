# .cowork 索引

| 檔案 | 摘要 | 關鍵字 |
|------|------|--------|
| `decisions/project-setup.md` | 命名、平台、AGPL-3.0 授權、Git SHA-256 遷移（含新舊 hash 對照）、ABMPT 測試環境、全專案中英雙語註釋與 javadoc | setup, license, agpl, git, sha256, instance, bot, javadoc, bilingual, comment |
| `decisions/velocity-support.md` | 多模組兩個 jar、Velocity 版本與 `<proc>full</proc>`、指令 v 前綴 | velocity, module, proxy, command |
| `decisions/i18n-design.md` | I18N API 設計：語言來源、default/custom、不自動同步、格式化與注入防護；第一版 API 的實測 | i18n, api, cache, sync, minimessage, bot, override, reload, fallback |
| `decisions/storage-modes.md` | SQLite 預設、MySQL 多台共用、預設文本選擇性入庫；SQLite／MySQL 實測；2026-12-25 MySQL 預設加密 | storage, sqlite, mysql, store-default-texts, persistence |
| `decisions/permissions-default-deny.md` | 所有權限預設不給（含 OP），Paper console／RCON 例外，Velocity 一律 hasPermission | permission, default-deny, console, rcon |
| `decisions/ci-release.md` | GitHub Actions 建置、main 發佈 `X.Y.Z-dev.N` pre-release（版本號方案與其他插件比較）、權限與 action 釘選、版本號（1.0.0 → 1.0.1 → 2026-12-14 升 1.0.2 → 2026-12-25 升 1.1.0；每輪升一次，未發佈的版本也照升）；GitHub 實際執行結果 | ci, github-actions, release, version, deprecation |
| `decisions/api-usability.md` | API 易用性結論：A `Messages`（綁定 namespace）＋`Audience`（群組拆分）＋jar 內 YAML／JSON 語言檔、E 具名參數 `Arg`；B enum／C fluent／D Proxy／F LuckPerms 型別化常數的比較與不進 API 的理由；其他開源插件做法 | api, messages, audience, yaml, json, arg, lang, usability, luckperms |
| `decisions/testplugin-examples.md` | 範例插件：I18NTest-Json／Enum／Replace 三個獨立插件（testplugins/），各用一種寫法做 kill／heal／ping／menu，插件內共用 Actions 與文本工具；權限；中英雙語註釋與 javadoc 慣例；演變與可取回的 commit；實測 | testplugin, testplugins, i18ntest, example, json, enum, replace, raw, javadoc, bilingual, killfeed, menu |
| `decisions/maven-repo.md` | API 發佈到 Reposilite（releases／snapshots）、只發佈 parent 與 api、不放 `-dev.N`、secret 與 token 權限、tag 觸發正式版；snapshot 已實際上傳 | maven, reposilite, deploy, snapshot, release, secret |
| `verification/security-audit.md` | 權限預設拒絕與 SQL 注入稽核、bot 實測、寫入合併驗證；2026-12-25 一般玩家攻擊測試與修正結果 | security, sql-injection, permission |

# .cowork 索引

| 檔案 | 摘要 | 關鍵字 |
|------|------|--------|
| `decisions/project-setup.md` | 插件命名、平台、測試 instance 與 bot 名稱的決定 | setup, folia, naming, instance |
| `decisions/velocity-support.md` | Velocity 支援採多模組兩個 jar、/vhello 命名與預設權限判斷 | velocity, module, shade, permission |
| `decisions/i18n-design.md` | I18N API 設計：語言來源、default/custom 兩種來源、不自動同步、格式化與注入防護 | i18n, api, cache, sql, sync, minimessage |
| `decisions/storage-modes.md` | SQLite 為預設本地儲存、MySQL 給多台共用；預設文本改為選擇性寫入 | storage, sqlite, mysql, store-default-texts |
| `decisions/permissions-default-deny.md` | 所有權限預設不給（含 OP），Paper console／RCON 例外，Velocity 一律 hasPermission | permission, default-deny, console, rcon |
| `verification/hello-world.md` | Hello World 建置、部署與 bot 權限測試結果 | build, deploy, bot, permission, mysql |
| `verification/velocity-hello.md` | Velocity proxy + Folia 後端網路的部署與 bot 測試結果 | velocity, proxy, bot, lpv, mysql |
| `verification/i18n-api.md` | I18N API 與 I18NTest 在 proxy 網路上的測試結果 | i18n, bot, override, persistence, reload, injection |
| `verification/storage-modes.md` | SQLite（Paper／Velocity）與 MySQL 模式、預設文本不入庫的測試結果 | sqlite, mysql, persistence, store-default-texts |
| `verification/security-audit.md` | 權限預設拒絕與 SQL 注入稽核、bot 實測、寫入合併驗證 | security, sql-injection, permission, lang, coalesce |

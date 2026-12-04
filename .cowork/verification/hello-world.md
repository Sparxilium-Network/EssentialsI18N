# Hello World 驗證（2026-12-04）

- `mvn package` 成功，產出 `target/EssentialsI18N-0.1.0-SNAPSHOT.jar`。
- 部署至 `essentialsi18n`（game port 65001）啟動成功，0 error。log：`[EssentialsI18N] Hello, world!`。
- LuckPerms：`Loading storage provider... [MYSQL]`；NextEco：`資料庫連線初始化成功！`。
- 首次 `instance_initialize` 時 NextEco 用預設 host 連線逾時，屬預期（設定 MySQL 前）。
- bot `EI18N_Bot_1`：
  - 預設權限 `/hello` → `Hello, EI18N_Bot_1!`
  - `lp user ... permission set essentialsi18n.hello false` → `Unknown or incomplete command`（`.requires` 生效）
  - `unset` 後恢復正常。測完已 `bot-remove`。

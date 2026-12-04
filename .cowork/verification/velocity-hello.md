# Velocity Hello 驗證（2026-12-04）

- `mvn clean package` 成功；兩個 jar 都含 common 類別；Velocity jar 含 `velocity-plugin.json`（id `essentialsi18n`）。
- `essentialsi18n-proxy`（Velocity 4.3.1，port 65002）：預設插件 LuckPerms／Velocircon／ViaVersion／ViaBackwards + 本插件；log `Loaded plugin essentialsi18n 0.1.0-SNAPSHOT`、`[essentialsi18n]: Hello, world!`；LuckPerms `[MYSQL]`。
- `essentialsi18n-b`（Folia 26.2，proxy 後端）：reference-only 全部插件 + Paper jar；LuckPerms `[MYSQL]`、NextEco `資料庫連線初始化成功！`；啟動 0 error。
- bot `EI18N_Bot_1` 經 proxy 連線：
  - `/vhello` → `Hello from Velocity, EI18N_Bot_1!`
  - `/hello`（轉到後端）→ `Hello, EI18N_Bot_1!`
  - `lpv user ... permission set essentialsi18n.vhello false` → `/vhello` 回 `Unknown or incomplete command`
  - `unset` 後恢復。

# 權限預設全部不給（2026-12-04，更新 2026-12-25）

- 依開發指引「預設都沒權限，給了才能用」，**OP 也不例外**。完整的指令與權限表在 `docs/PERMISSIONS.md`（使用者要求），有變動時一起更新。
- Paper：`paper-plugin.yml` 一律 `default: false`。例外是 console 與 RCON：Bukkit 只把它們當 OP，拿不到 `default: false` 的權限，會連伺服器管理端都無法用 `/i18n`，所以 `allowed()` 直接放行。指令方塊不放行。
- Velocity：一律 `hasPermission`。不要用 `getPermissionValue(...) != Tristate.FALSE`，那會讓沒設定的人也能用。Velocity console 本來就有全部權限。
- `/help`：Bukkit 的說明不會檢查 Brigadier 的 `requires`，沒有權限的玩家也看得到指令 → 在 `ServerLoadEvent` 用 `HelpTopic.amendCanSee` 限制（2026-12-25）。
- 範例插件也照同一規則，常數與 `allowed()` 在各插件的 `Permissions`。

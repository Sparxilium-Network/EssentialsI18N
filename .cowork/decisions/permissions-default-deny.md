# 權限預設全部不給（2026-12-04）

依開發指引「預設都沒權限，給了才能用」，原本的設定不符：

| 項目 | 原本 | 現在 |
|------|------|------|
| `essentialsi18n.lang`（`/lang`） | `default: true` | `default: false` |
| `essentialsi18n.admin`（`/i18n`） | `default: op` | `default: false` |
| `essentialsi18n.*` | `default: op` | `default: false` |
| `/vlang` | `Tristate != FALSE`（未設定也允許） | `hasPermission` |
| I18NTest `i18ntest.use`（2026-12-08 改為每個指令一個：`i18ntest.json.*`、`i18ntest.enum.*`） | `default: true` | `default: false` |

- OP 也不會自動擁有，必須用權限插件授權。要讓所有玩家可選語言，把 `essentialsi18n.lang` 給 default 群組。
- 例外：Paper 的 console／RCON。Bukkit console 只算 OP，拿不到 `default: false` 的權限，會導致伺服器管理端無法 `/i18n`；因此 `allowed()` 對 `ConsoleCommandSender`、`RemoteConsoleCommandSender` 放行。指令方塊不放行。Velocity console 本來就擁有所有權限，不需處理。
- 取代早期 `/vhello` 用 `Tristate != FALSE`「預設允許」的做法，以後不要再用。
- 2026-12-24：完整的指令與權限表在 `docs/PERMISSIONS.md`（使用者要求），指令或權限有變動時要一起更新。

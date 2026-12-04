# EssentialsI18N

> 最後修改：2026-12-04 ｜ 基於 commit：`4e32ec9`

讓其他插件共用的多語系（I18N）服務，支援 Folia／Paper 26.2 與 Velocity 4.3。
玩家可以選擇自己的語言；其他插件只要呼叫 API，就會拿到該玩家語言的文本。

## 安裝
| 平台 | jar | 放置位置 |
|------|-----|----------|
| Folia／Paper | `EssentialsI18N-Paper-<version>.jar` | 後端伺服器的 `plugins/` |
| Velocity | `EssentialsI18N-Velocity-<version>.jar` | proxy 的 `plugins/` |

第一次啟動會產生 `config.yml`（Paper：`plugins/EssentialsI18N/`；Velocity：`plugins/essentialsi18n/`）。
填入 MySQL／MariaDB 連線資訊並把 `database.enabled` 設為 `true` 後重新啟動。
proxy 與所有後端請連到**同一個資料庫、同一個 `table-prefix`**，才會共用文本與玩家的語言選擇。
沒有啟用資料庫時只存在記憶體，重開後玩家的選擇與自訂文本會消失。

## 指令與權限
| 後端指令 | Velocity 指令 | 權限 | 預設 | 說明 |
|----------|---------------|------|------|------|
| `/lang [語言\|auto]` | `/vlang [語言\|auto]` | `essentialsi18n.lang` | 所有人 | 查看或選擇自己的語言；`auto` 改回使用客戶端語言 |
| `/i18n reload` | `/vi18n reload` | `essentialsi18n.admin` | OP | 從資料庫重新載入 |
| `/i18n get <namespace> <key> <語言>` | `/vi18n get ...` | `essentialsi18n.admin` | OP | 查看文本 |
| `/i18n set <namespace> <key> <語言> <文本>` | `/vi18n set ...` | `essentialsi18n.admin` | OP | 覆寫文本（MiniMessage 格式） |
| `/i18n reset <namespace> <key> <語言>` | `/vi18n reset ...` | `essentialsi18n.admin` | OP | 移除覆寫，恢復插件預設 |
| `/hello` | `/vhello` | `essentialsi18n.hello`／`essentialsi18n.vhello` | 所有人 | 範例指令 |

- 修改過的文本與玩家語言會立即寫入資料庫，但**其他伺服器不會自動更新**；請在其他伺服器執行 `reload`。玩家的語言選擇例外，玩家下次登入時會自動套用。
- Velocity 上「所有人」的權限只有在明確設為 `false` 時才會禁止。

## 給插件開發者
見 [docs/I18N-API.md](docs/I18N-API.md)。

開發說明見 [docs/PROJECT-DEV.md](docs/PROJECT-DEV.md)。

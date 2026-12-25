# EssentialsI18N

> 最後修改：2026-12-25 ｜ 基於 commit：`a7f5136`

讓其他插件共用的多語系（I18N）服務，支援 Folia／Paper 26.2 與 Velocity 4.3。
玩家可以選擇自己的語言；其他插件只要呼叫 API，就會拿到該玩家語言的文本。

## 下載
到 [Releases](https://github.com/Sparxilium-Network/EssentialsI18N/releases) 下載 Paper／Velocity jar，`SHA256SUMS` 可用來核對檔案。
- 正式版：`X.Y.Z`，例如 `1.0.0`。
- 開發版（pre-release）：`X.Y.Z-dev.N`，每次推送到 `main` 自動發佈；`X.Y.Z` 是下一個正式版的版本，`N` 越大越新，例如 `1.0.1-dev.12` 比 `1.0.0` 新、比 `1.0.1` 舊。只保留最新 10 個。
- 插件開發者：API 發佈在 Maven 倉庫 `https://m1-repo.sparxilium.com/releases`，用法見 [docs/I18N-API.md](docs/I18N-API.md)。

## 安裝
| 平台 | jar | 放置位置 |
|------|-----|----------|
| Folia／Paper | `EssentialsI18N-Paper-<version>.jar` | 後端伺服器的 `plugins/` |
| Velocity | `EssentialsI18N-Velocity-<version>.jar` | proxy 的 `plugins/` |

第一次啟動會產生 `config.yml`（Paper：`plugins/EssentialsI18N/`；Velocity：`plugins/essentialsi18n/`）。

| `storage.type` | 適合 | 說明 |
|----------------|------|------|
| `sqlite`（預設） | 單台伺服器 | 存在插件資料夾的 `data.db`，不需要另外設定 |
| `mysql` | proxy＋多台後端 | 填入 `storage.mysql` 的連線資訊。所有伺服器請連**同一個資料庫、同一個 `table-prefix`**，才會共用玩家的語言選擇與自訂文本 |

MySQL 連線**預設加密並驗證憑證**（`storage.mysql.ssl-mode: verify-full`）；1.1.0 之前預設不加密。
- 資料庫沒有 TLS 或憑證無法驗證時會連不上，插件改以不儲存資料的模式運作，日誌會說明原因。請先在資料庫啟用 TLS；只有資料庫在同一台機器或可信任的網路時，才改成 `ssl-mode: disable`（不加密）。
- 舊的 `use-ssl` 設定已不再讀取，更新後一律依 `ssl-mode`，沒寫就是 `verify-full`。
- 自簽憑證在 MariaDB 11.4 以上可直接使用，但資料庫帳號必須有密碼。
- 啟動日誌出現 `The MySQL connection is encrypted` 就表示已加密。

`storage.store-default-texts`（預設 `false`）：資料庫只存管理員覆寫的文本與玩家語言。
設為 `true` 時，插件註冊的預設文本也會寫入資料庫，可以直接在資料庫查看、編輯所有文本，proxy 也能顯示只裝在後端的插件文本。

## 指令與權限
完整的指令、參數格式、權限與授權範例見 [docs/PERMISSIONS.md](docs/PERMISSIONS.md)。

| 後端指令 | Velocity 指令 | 權限 | 預設 | 說明 |
|----------|---------------|------|------|------|
| `/lang [語言\|auto]` | `/vlang [語言\|auto]` | `essentialsi18n.lang` | 無（需授權） | 查看或選擇自己的語言；`auto` 改回使用客戶端語言 |
| `/i18n reload` | `/vi18n reload` | `essentialsi18n.admin` | 無（需授權） | 從資料庫重新載入 |
| `/i18n get <namespace> <key> <語言>` | `/vi18n get ...` | `essentialsi18n.admin` | 無（需授權） | 查看文本 |
| `/i18n set <namespace> <key> <語言> <文本>` | `/vi18n set ...` | `essentialsi18n.admin` | 無（需授權） | 覆寫文本（MiniMessage 格式） |
| `/i18n reset <namespace> <key> <語言>` | `/vi18n reset ...` | `essentialsi18n.admin` | 無（需授權） | 移除覆寫，恢復插件預設 |

- 修改過的文本與玩家語言會立即寫入資料庫，但**其他伺服器不會自動更新**；請在其他伺服器執行 `reload`。玩家的語言選擇例外，玩家下次登入時會自動套用。
- **所有權限預設都不給（OP 也沒有）**，需用 LuckPerms 等權限插件授權，例如 `lp user <玩家> permission set essentialsi18n.lang true`；想讓所有玩家都能選語言，就把 `essentialsi18n.lang` 給 default 群組。
- 後端的 console 與 RCON 不受限制，可直接使用 `/i18n`。Velocity 的 console 本來就擁有所有權限。

## 給插件開發者
見 [docs/I18N-API.md](docs/I18N-API.md)。

開發說明見 [docs/PROJECT-DEV.md](docs/PROJECT-DEV.md)。

## 授權
本專案以 [GNU Affero General Public License v3.0 or later](LICENSE)（AGPL-3.0-or-later）授權。
修改後散布，或在網路上提供修改後的版本給他人使用時，須依 AGPL 提供對應的原始碼。

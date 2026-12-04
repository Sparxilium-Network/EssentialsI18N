# EssentialsI18N

> 最後修改：2026-12-04 ｜ 基於 commit：`8f6d104`

支援多語系的 Essentials 類指令插件，適用於 Folia／Paper 26.2 與 Velocity 4.3。

## 安裝
| 平台 | jar | 放置位置 |
|------|-----|----------|
| Folia／Paper | `EssentialsI18N-Paper-<version>.jar` | 後端伺服器的 `plugins/` |
| Velocity | `EssentialsI18N-Velocity-<version>.jar` | proxy 的 `plugins/` |

放入後重新啟動即可。

## 指令與權限
| 平台 | 指令 | 權限 | 預設 |
|------|------|------|------|
| Folia／Paper | `/hello` | `essentialsi18n.hello` | 所有人 |
| Velocity | `/vhello` | `essentialsi18n.vhello` | 所有人（明確設為 false 才禁止） |

`essentialsi18n.*` 包含後端的全部權限（預設 OP）。

開發說明見 [docs/PROJECT-DEV.md](docs/PROJECT-DEV.md)。

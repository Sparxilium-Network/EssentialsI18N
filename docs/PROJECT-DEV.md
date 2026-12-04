# EssentialsI18N 開發說明

> 最後修改：2026-12-04 ｜ 基於 commit：`8f6d104`

## 環境
- JDK 25、Maven 3.x
- Paper：`io.papermc.paper:paper-api:26.2.build.135-stable`（`provided`）。Folia 沒有 26.2 的 `folia-api`，以 paper-api 搭配 `folia-supported: true`。
- Velocity：`com.velocitypowered:velocity-api:4.3.1`（`provided`）。

## 建置
```
mvn package
```
產出 `paper/target/EssentialsI18N-Paper-<version>.jar` 與 `velocity/target/EssentialsI18N-Velocity-<version>.jar`。

## 模組
| 模組 | 說明 |
|------|------|
| `common` | 與平台無關的程式（權限常數、訊息、`BuildConstants`）。不得引用任何平台 API；由 shade 打包進各平台 jar |
| `paper` | Folia／Paper 進入點 `EssentialsI18NPaper`，描述檔 `paper-plugin.yml` |
| `velocity` | Velocity 進入點 `EssentialsI18NVelocity`，`velocity-plugin.json` 由 `@Plugin` 經 annotation processor 產生 |

- `common/src/main/java-templates/` 由 templating-maven-plugin 帶入 Maven 屬性（`plugin.id`、`plugin.name`、`project.version`），產生 `BuildConstants`，供 Velocity 的 `@Plugin` 使用。
- JDK 23 起預設不執行 classpath 上的 annotation processor，velocity 模組以 `<proc>full</proc>` 開啟；移除會導致 jar 缺少 `velocity-plugin.json`。

## 慣例
- 權限命名 `essentialsi18n.<功能>`，常數集中在 `common` 的 `Permissions`。
- Paper：每個指令用 `.requires(...)` 檢查，並在 `paper-plugin.yml` 宣告、加入 `essentialsi18n.*` 的 `children`。
- Velocity：沒有描述檔的 `default`；預設允許的指令用 `getPermissionValue(...) != Tristate.FALSE`，預設禁止的用 `hasPermission(...)`。
- proxy 與後端的指令不可同名，否則 proxy 會攔截，後端收不到（因此 Velocity 用 `/vhello`）。
- Folia 不可使用 `BukkitScheduler`，依對象使用 Region／Entity／GlobalRegion／Async scheduler。

## 測試伺服器（ABMPT）
| instance | 說明 | game port |
|----------|------|-----------|
| `essentialsi18n` | 獨立 Folia 後端 | 65001 |
| `essentialsi18n-proxy` | Velocity 4.3.1 proxy，玩家從這裡連線 | 65002 |
| `essentialsi18n-b` | proxy 後面的 Folia 後端（只聽 127.0.0.1） | — |

- 測試 bot 名稱前綴：`EI18N_`。
- proxy 的 LuckPerms 指令是 `lpv`。

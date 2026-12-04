# EssentialsI18N 開發說明

> 最後修改：2026-12-04 ｜ 基於 commit：`(initial)`

## 環境
- JDK 25、Maven 3.x
- 相依 `io.papermc.paper:paper-api:26.2.build.135-stable`（`provided`）；Folia 沒有 26.2 的 `folia-api`，故以 paper-api 搭配 `folia-supported: true`。

## 建置
```
mvn package
```
產出 `target/EssentialsI18N-<version>.jar`。

## 結構
| 路徑 | 說明 |
|------|------|
| `src/main/resources/paper-plugin.yml` | 插件描述檔與權限宣告；指令不在此宣告 |
| `src/main/java/com/sparxilium/essentialsi18n/EssentialsI18N.java` | 主類別，用 Brigadier（`LifecycleEvents.COMMANDS`）註冊指令 |

## 慣例
- 權限命名 `essentialsi18n.<功能>`，每個指令都用 `.requires(...)` 檢查，並在 `paper-plugin.yml` 宣告、加入 `essentialsi18n.*` 的 `children`。
- Folia 不可使用 `BukkitScheduler`，依對象使用 Region／Entity／GlobalRegion／Async scheduler。

## 測試伺服器
- ABMPT instance：`essentialsi18n`（core `folia-26_2-7`）。
- 測試 bot 名稱前綴：`EI18N_`。

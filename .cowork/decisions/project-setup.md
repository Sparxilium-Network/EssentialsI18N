# 專案初始設定決策（2026-12-04）

- 使用者確認：name `EssentialsI18N`、groupId `com.sparxilium`、package `com.sparxilium.essentialsi18n`、權限前綴 `essentialsi18n.`。
- 平台：Folia 26.2（`reference-only/folia-26.2-7.jar`）。folia-api 無 26.2 → 相依 paper-api `26.2.build.135-stable` + `folia-supported: true`。
- 建置工具：Maven（本機無 Gradle）。
- ABMPT instance `essentialsi18n`，建立時 `default_plugins: []`，插件以 `reference-only/` 為準。
- `reference-only/` 沒有 `plugin/` 子資料夾，插件 jar 直接放在根目錄；除 core jar 外全部視為必裝：abmbt-uuid-convert、FreedomChat、LuckPerms、NextEco、VaultUnlocked、ViaVersion、ViaBackwards。
- 有 `reference-only/.env` → LuckPerms、NextEco 改用 MySQL（密碼以腳本經 MCP `file_edit` 寫入，未進對話）。table prefix：`luckperms_`、`nexteco_`。
- 測試 bot 名稱：`EI18N_Bot_1`。

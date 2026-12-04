# Velocity 支援（2026-12-04）

- 使用者選擇：Maven 多模組（common／paper／velocity），產出兩個 jar。理由：平台 API 互不引用；ABMPT `plugin_deploy` 依描述檔判斷平台，單一 jar 可能誤判。
- Velocity 本體：使用者提供 `reference-only/velocity-4.3.1-45.jar`，ABMPT core 名稱 `velocity-4_3_1-45`；velocity-api 用 4.3.1（class 版本 69 = Java 25，全專案維持 release 25）。
- velocity-api 4.3.1 的 API 與 3.x 相同（`@Plugin`、`ProxyInitializeEvent`、`BrigadierCommand`）。
- JDK 25 預設 `-proc` 不執行 annotation processor → 必須 `<proc>full</proc>`，否則沒有 `velocity-plugin.json`（實際踩到）。
- proxy 指令取名 `/vhello`，避免與後端 `/hello` 同名被 proxy 攔截。
- ~~Velocity 沒有 `default: true`：`/vhello` 以 `Tristate != FALSE` 判斷~~（已由 `permissions-default-deny.md` 取代：所有權限預設不給，一律 `hasPermission`）。
- 原本的獨立 instance `essentialsi18n` 無法掛到 proxy 後（backend 必須建立時指定 proxy），另建 `essentialsi18n-b`；`essentialsi18n` 已停機保留。
- proxy 與後端的 LuckPerms 共用同一資料庫與 `luckperms_` prefix，權限全網一致。

## 更新（2026-12-04）
- 使用者要求移除範例指令 `/hello`、`/vhello` 與權限 `essentialsi18n.hello`、`essentialsi18n.vhello`。「proxy 指令加 v 前綴」的原則保留（現為 `/vlang`、`/vi18n`）。
- 資料庫裡已存在的 `essentialsi18n:hello`、`essentialsi18n:vhello` 預設文本列未刪除（無害，只會出現在 `/i18n get`）；需要時可手動 `DELETE ... WHERE namespace='essentialsi18n' AND text_key IN ('hello','vhello')`。

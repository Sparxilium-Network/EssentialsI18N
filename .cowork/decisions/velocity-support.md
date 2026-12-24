# Velocity 支援（2026-12-04）

- 使用者選擇：Maven 多模組（api／common／paper／velocity／testplugin），產出 Paper 與 Velocity 兩個 jar。理由：平台 API 互不引用；ABMPT `plugin_deploy` 依描述檔判斷平台，單一 jar 可能誤判。
- Velocity 本體：使用者提供 `.reference-only/velocity-4.3.1-45.jar`（ABMPT core `velocity-4_3_1-45`）；velocity-api 4.3.1 的 class 版本 69（Java 25），全專案 release 25。API 與 3.x 相同（`@Plugin`、`BrigadierCommand`、`EventTask`）。
- JDK 23 起預設不執行 annotation processor → velocity 模組必須 `<proc>full</proc>`，否則 jar 沒有 `velocity-plugin.json`（實際踩到）。
- proxy 指令加 `v` 前綴（`/vlang`、`/vi18n`），避免與後端 `/lang`、`/i18n` 同名被 proxy 攔截。
- 權限一律 `hasPermission`（見 `permissions-default-deny.md`）。
- 在建構子完成初始化與 API 註冊，相依本插件的插件在建構子或 `ProxyInitializeEvent` 都拿得到。
- 獨立 instance 無法事後掛到 proxy 後（backend 須建立時指定 proxy），所以另建 `essentialsi18n-b`。
- 範例指令 `/hello`、`/vhello` 已依使用者要求移除；舊 MySQL 資料庫可能還有 `essentialsi18n:hello`／`vhello` 的 default 列，無害，可手動刪除。

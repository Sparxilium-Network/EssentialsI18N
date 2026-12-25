# Velocity 支援（2026-12-04，更新 2026-12-25）

- 使用者選擇 Maven 多模組，產出 Paper 與 Velocity 兩個 jar。理由：平台 API 互不引用；ABMPT `plugin_deploy` 依描述檔判斷平台，單一 jar 可能誤判。
- velocity-api 4.3.1 的 class 版本是 69（Java 25），所以全專案 release 25。API 與 3.x 相同。
- JDK 23 起預設不執行 annotation processor → velocity 模組必須 `<proc>full</proc>`，否則 jar 沒有 `velocity-plugin.json`（實際踩到）。
- proxy 指令加 `v` 前綴（`/vlang`、`/vi18n`），否則同名指令會被 proxy 攔截，後端收不到。
- 在建構子完成初始化與 API 註冊：相依插件在建構子或 `ProxyInitializeEvent` 都拿得到。
- SQLite driver 只有 Velocity 需要自己打包（見 `storage-modes.md`）。
- ABMPT 的獨立 instance 無法事後掛到 proxy 後，後端要在建立時就指定 proxy。

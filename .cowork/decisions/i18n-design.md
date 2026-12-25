# I18N 核心設計（2026-12-04，更新 2026-12-25）

API 的便利層（`Messages`、`Audience`、`Arg`、語言檔）見 `api-usability.md`；儲存見 `storage-modes.md`。

## 使用者確認
- 語言來源：指令自選（存資料庫）→ 客戶端語言 → 伺服器預設。
- 文本來源：其他插件啟動時註冊預設；管理員用指令或 SQL 覆寫，插件不會蓋回去。
- 跨伺服器**不自動同步**，靠 `/i18n reload`、`/vi18n reload`。
- 文本為 MiniMessage，可取得純文字或 Adventure Component。

## 自行決定
- 查找層：custom → 本次註冊的預設 → 資料庫中的預設（最後一層只在 `store-default-texts: true`）。
- `source` 放進主鍵，default 與 custom 兩列並存：插件更新預設文本不影響覆寫，`reset` 只刪 custom。
- 註冊預設時與資料庫內容比對，相同就不寫入。
- 參數一律用 MiniMessage placeholder 代入，不拼字串，避免玩家輸入變成標籤。
- 玩家登入時重讀該玩家的語言：proxy 與後端共用玩家語言，不重讀的話，在一邊改了另一邊要重開才生效。
- API 是獨立的 `api` 模組、不 relocate；Provider 為 static holder，只允許註冊一次。
- 設定檔用 SnakeYAML（兩平台都有提供）；預設檔放在 jar 的 `essentialsi18n/config.yml`，避免與其他 jar 的 `config.yml` 撞名。
- 資料庫連不上 → memory-only，不中止插件；確定無法加密則停用（見 `storage-modes.md`）。

## 寫入（2026-12-25 改寫，`PendingWrites`）
- 變更保留到資料庫確認為止；失敗會重試。同一對象只留最新的值，洗指令不會讓佇列變長。
- 登入重讀與 `reload` 以尚未儲存的值為準。
- 玩家語言與記憶體相同時也要寫入：proxy 與後端各有快取，不能用自己的快取判斷資料庫的內容。
- 重試只在記憶體中，重試成功前關機仍會遺失；日誌會寫出筆數。

## 踩到的問題
- maven-shade-plugin 3.6.0 的 ASM 不支援 class 版本 69 → 3.6.2 並指定 ASM 9.11.1。

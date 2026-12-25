# 範例插件：三種 API 寫法各一個插件（2026-12-08，更新 2026-12-25）

`testplugins/` 給其他插件開發者參考，不發佈到 Releases 或 Maven。結構、指令與三種寫法的比較見 `docs/I18N-API.md` 第 5 節。

## 使用者決定
- 拆成三個獨立插件（2026-12-13）：「更完整分開檢視邏輯」。**插件內可以共用**，插件之間完全不共用。
- 三種寫法：JSON＋具名參數、enum＋YAML、replace（取字串 → 代入 → 送出）。
- 範例的**遊戲邏輯問題不處理，只要 API 用法正確**（2026-12-25）。

## 設計重點
- 四個功能相同：kill、heal、ping、menu；指令名稱帶寫法前綴，三個可以同時安裝。
- 指令與選單按鈕共用 `Actions` 和同一則文本；選單以 `InventoryHolder` 辨識，不比對標題。
- enum 的 `Msg.init` 在啟動時檢查預設語言有每個 key。
- 廣播：JSON／enum 一行 `send(Bukkit.getServer(), …)`；replace 要用 `forEachAudience` 逐一處理，刻意留著對照。
- replace 用 `Texts.value`（`Placeholder.unparsed`）代入，不用 `String.replace`＋`escapeTags`：值可以用半個標籤或下一個佔位符繞過跳脫（2026-12-25 修正）。
- `testplugins/pom.xml` 只對 `paper-plugin.yml` 做 resource filtering，語言檔不替換。

## 已刪除的寫法
| 內容 | commit |
|------|--------|
| C fluent、D 介面 | `7a575fe` |
| F 型別化常數（`/i18ntyped`） | `4473c8d` |
| 單一 testplugin（拆分前） | `9c30462` |

2026-12-11 另外試做過 9 種 JSON 寫法，使用者不滿意，未 commit。

## 驗證
- 2026-12-13（三個插件，兩個不同語言的 bot 經 proxy）：kill、heal、ping、menu 都以各自的語言顯示，原版死亡訊息沒有出現；沒有權限與 OP 都被擋，只給 `i18ntest.json.ping` 時其他指令仍被擋；RCON 可以執行。
- 2026-12-25（replace 改用 placeholder 後）：四個指令正常；本機以 5 組惡意值測試，都只顯示為文字。
- **未驗證**：缺 key 時插件啟用失敗的實機行為；Velocity 端沒有範例插件。

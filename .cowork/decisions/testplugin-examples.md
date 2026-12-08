# I18NTest：兩種 API 用法的範例（2026-12-08）

I18NTest（`testplugin/`）是給其他插件開發者參考的範例插件，不隨正式版發佈、不上傳 Maven。
API 本身的設計見 `api-usability.md`。

## 目前的樣子
同一個功能各有 **JSON** 與 **enum** 兩種寫法，每個指令一個檔案，彼此不共用任何東西
（各自的類別、語言檔資料夾、namespace、權限），打開一個檔案就能看到那個指令的完整寫法。

| 功能 | JSON 寫法（`json/`） | enum 寫法（`enums/`） |
|------|------|------|
| 殺死玩家＋每人各自語言的死亡公告（只換掉自己指令造成的死亡） | `/json-kill <玩家>` `JsonKill.java` | `/enum-kill <玩家>` `EnumKill.java` |
| 治療自己或別人（雙方各自語言） | `/json-heal [玩家]` `JsonHeal.java` | `/enum-heal [玩家]` `EnumHeal.java` |
| 延遲，依高低選不同文本 | `/json-ping [玩家]`：字串組 key `"ping." + quality` | `/enum-ping [玩家]`：`Msg.GOOD/OK/BAD` 常數 |
| 箱子選單（回出生點、治療、延遲、語言、關閉） | `/json-menu`：`record Button` 列表＋字串 key | `/enum-menu`：`Button` enum 常數各自實作點擊 |

| | JSON 寫法 | enum 寫法 |
|------|------|------|
| 語言檔 | `lang/json-xxx/<語言>.json` | `lang/enum-xxx/<語言>.yml`（可寫註解） |
| key | 呼叫處直接寫字串 | 檔案內 private 巢狀 `enum Msg`，打錯會編譯失敗；建構子呼叫 `Msg.init` 檢查每個 key 在預設語言都有文本 |
| 參數 | 具名 `{player}`，呼叫端 `Arg.of("player", 值)`；翻譯可自由調換順序 | 位置 `{0}`、`{1}`；每個常數的 javadoc 寫明參數意義 |
| 優點 | 短、直觀，參數名稱就是文件 | IDE 補全、找使用處，漏寫語言檔開服就失敗 |
| 缺點 | key 打錯只在執行時顯示 `ns:key` | key 要在 enum 與 YAML 兩邊維護；參數個數與型別都不檢查 |

- namespace 與指令同名（`json-kill`…）。
- 權限 `i18ntest.json.<功能>`、`i18ntest.enum.<功能>` 共 8 個，父權限 `i18ntest.json`、`i18ntest.enum`，全部 `default: false`。
- 主類別 `I18nTestPlugin` 只建立 8 個指令物件、註冊事件（kill 的死亡公告、menu 的點擊）與 COMMANDS 生命週期事件裡的指令。
- 選單以 `InventoryHolder` 辨識，不比對標題（各語言標題不同）；Folia：傳送用 `teleportAsync`、改血量交給目標玩家的排程器。
- 沒有採用 enum／typed 輔助類別進 API：只當使用端範例（見 `api-usability.md`「結論」）。

## 註釋慣例（2026-12-08，使用者要求「整個插件都做中英雙語註釋，加上 javadoc @param，javadoc 也做雙語」）
- 所有 Java 檔：類別、方法、建構子、事件處理器都有 javadoc，`@param`／`@return` 寫成「English / 中文」；
  說明段落英文一行、`<br>` 後接中文一行。行內 `//` 註解也是英文一行、中文一行。
- enum `Msg` 常數用 javadoc 寫出文本內容與 `{0}`、`{1}` 的意義，IDE 滑過去就看得到。
- `paper-plugin.yml` 與 YAML 語言檔的 `#` 註解中英雙語；JSON 格式不允許註解，維持無註解。
- javadoc 以 doclint=all 檢查無錯誤。之後修改測試插件時維持這個慣例。
- 2026-12-08 使用者追問「EssentialsI18NPaper.java 內為何沒有 @param」並要求「整個插件包含測試全部都要」：
  先前只做了 testplugin，「整個插件」被理解成測試插件。之後主插件（api、common、paper、velocity）也套用同一慣例，
  規則改記在 `docs/PROJECT-DEV.md`「慣例」。

## 演變（程式都可從對應 commit 取回）
| 日期 | 內容 | commit |
|------|------|--------|
| 2026-12-07 | 方案 A／B／C／D 四種指令並排；使用者「只留下 A B LuckPerms」→ 刪 C fluent、D interface | `7a575fe`（C、D 原始碼）、`c9a94dd` |
| 2026-12-07 | 三種指令都只留 hello `<player>` 與 menu；全檔加註解 | `7e99b3a`、`97f86e1` |
| 2026-12-07 | 具名參數 `Arg`＋JSON 語言檔；三種寫法完全分離成 `/i18njson`、`/i18nenum`、`/i18ntyped` | `b98600c`、`4473c8d`（typed 原始碼） |
| 2026-12-08 | 改成實用範例：擊殺公告（JSON）、伺服器選單（enum）；刪除 typed | `2cc2dfe` |
| 2026-12-08 | 每個功能兩種寫法、每個指令一個檔案（目前的樣子） | `36dbbbc` |
| 2026-12-08 | 中英雙語註釋、雙語 javadoc `@param`／`@return` | `e22ca18`、`d3c714d` |

## 驗證
- 2026-12-08，`essentialsi18n-proxy` + `essentialsi18n-b`，bot `EI18N_En`（en_us）、`EI18N_Tw`（zh_tw）經 proxy：
  - 啟動 0 error、編譯無 deprecation 警告。
  - En 執行 json／enum-kill、json／enum-heal 對 Tw → En 收到英文，Tw 收到「EI18N_Tw 被 EI18N_En 制裁了」「EI18N_En 治療了你。」；
    原版死亡訊息沒有出現。
  - Tw 的 json-ping／enum-ping 為中文（良好）。
  - 兩個選單中英文標題（含「（JSON）」「（enum）」）、按鈕、說明參數（延遲、語言）與點擊回饋皆正確，物品無法被拿走。
  - 加上雙語註釋後重新部署，`/enum-kill`、`/json-heal` 正常。javadoc 那次（`d3c714d`）只改註釋，未重新部署。
- bot 的 LuckPerms 權限：`i18ntest.json`、`i18ntest.enum`；舊的 `i18ntest.use`、`.typed`、`killplayer`、`menu` 已 unset。
- **未驗證**：缺 key 時插件啟用失敗（只有 jshell 以假的 `Messages` 測過檢查邏輯）；Velocity 端沒有範例插件。

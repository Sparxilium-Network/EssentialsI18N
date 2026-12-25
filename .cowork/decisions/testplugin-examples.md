# 範例插件：三種 API 寫法各一個插件（2026-12-08 起；2026-12-13 拆成三個插件）

`testplugins/` 是給其他插件開發者參考的範例插件，不隨正式版發佈、不上傳 Maven。
API 本身的設計見 `api-usability.md`。

## 目前的樣子
三個**獨立插件**，各用一種寫法做同樣四個功能（kill、heal、ping、menu）：

| 插件 | 模組 | 套件 | namespace | 語言檔 | 權限 |
|------|------|------|------|------|------|
| I18NTest-Json | `testplugins/json`（`i18ntest-json`） | `com.sparxilium.i18ntest.json` | `i18ntest-json` | `lang/<語言>.json`，巢狀物件依指令分組 | `i18ntest.json.*` |
| I18NTest-Enum | `testplugins/enum`（`i18ntest-enum`） | `com.sparxilium.i18ntest.enums` | `i18ntest-enum` | `lang/<語言>.yml`，註解說明 `{0}` | `i18ntest.enum.*` |
| I18NTest-Replace | `testplugins/replace`（`i18ntest-replace`） | `com.sparxilium.i18ntest.replace` | `i18ntest-replace` | `lang/<語言>.json`，佔位符 `<player_1>` | `i18ntest.replace.*` |

- 使用者要求（2026-12-13）：「把三種寫成三個獨立的插件，來更完整分開檢視邏輯（例如這樣有些部分指令間可以共用，
  而不用考慮到底有多分離）」。所以**插件內可以共用**，插件之間完全不共用。
- 每個插件結構相同：主類別 `JsonExamplePlugin`／`EnumExamplePlugin`／`ReplaceExamplePlugin`；`KillCommand`、`HealCommand`、
  `PingCommand`、`MenuCommand`（kill、menu 是 Listener）；`Actions`（治療、依延遲挑文本）。
- 插件內共用的部分：
  - 治療指令與選單治療按鈕：同一個 `Actions.heal`、同一則 `heal.self`。延遲指令與選單延遲按鈕：同一個 `Actions.pingKey`（enum 為 `pingText` 回傳 `Msg`）與 `ping.*` 文本。
  - `common.players-only`（選單）、`common.name-a-player`（heal、ping 的 console 提示，參數為用法）。
  - 文本工具：JSON 把同一個 `Messages` 傳給每個指令；enum 的 `Msg` 是獨立檔案、所有 key 的 enum（`init` 啟動時檢查）；
    replace 的 `Texts`（`get` = `raw(localeOf(viewer), key).orElse(key)`、`value` = `Placeholder.unparsed`、`parse` = `deserialize`），
    要代入哪些佔位符留在指令裡。2026-12-25 起不再用 `String.replace`＋`escapeTags`：值可用半個標籤或下一個佔位符繞過跳脫。
- 死亡公告：JSON／enum 一行 `send(Bukkit.getServer(), …)`（Server 是所有玩家＋console 的 Audience，API 各自轉語言）；
  replace 要 `forEachAudience` 逐一取文字、replace、送出——這正是 replace 寫法的代價，留著對照。
- 指令名稱保留前綴（`/json-kill`…），三個插件可同時裝。權限各插件 4 個＋父權限，全部 `default: false`；常數在各插件的 `Permissions`，`.requires` 走 `Permissions.allowed`：console 與 RCON 放行，玩家與指令方塊看權限（開發指引 A.5／D.3）。
- `testplugins/pom.xml`（`i18ntest-parent`）放共同的相依、resource filtering（只過濾 `paper-plugin.yml`）、LICENSE 打包、`maven.deploy.skip`；
  子模組 pom 只有 artifactId 與 name（`finalName` = `${project.name}-${project.version}`）。
- 選單以 `InventoryHolder` 辨識，不比對標題；Folia：傳送用 `teleportAsync`、改血量交給目標玩家的排程器，點擊事件已在玩家執行緒。
- replace 寫法源自使用者要求（2026-12-13）：「能做有個範例是 `String msg = getkey("keyname.name"); msg.replace(<player_1>,player)` 給我看嗎」→「做成第三種範例」。
- 沒有採用 enum／typed 輔助類別進 API：只當使用端範例（見 `api-usability.md`「結論」）。

| | JSON | enum | replace |
|------|------|------|------|
| key | 呼叫處直接寫字串 | `Msg` 常數，打錯編譯失敗；`Msg.init` 檢查每個 key 在預設語言都有文本 | 呼叫處直接寫字串 |
| 參數 | 具名 `{player}`＋`Arg.of`；翻譯可自由調換順序；API 自動跳脫 | 位置 `{0}`、`{1}`；常數 javadoc 寫明意義 | `<player_1>`＋`Texts.value`（`Placeholder.unparsed`） |
| 優點 | 短、直觀，參數名稱就是文件 | IDE 補全、找使用處，漏寫語言檔開服就失敗 | 最直覺：取字串 → replace → 送出 |
| 缺點 | key 打錯只在執行時顯示 `ns:key` | key 要在 enum 與 YAML 兩邊維護；參數個數與型別都不檢查 | 改用 `String.replace` 就有標籤注入風險；漏代入會原樣顯示 `<player_1>`；廣播要自己逐一處理 |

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
| 2026-12-11 | 試做：9 個子代理（Opus／Sonnet／Haiku 各 3）在 `styles/` 寫 9 種 JSON 寫法（巢狀、型別包裝、共用 namespace、key 常數、陣列多行、單複數 key、程式內英文預設、title／action bar、廣播）；使用者「都不是很滿意」→ 全部移除，未 commit，程式無法取回 | — |
| 2026-12-13 | 第三種 replace 寫法：`raw()`＋`String.replace("<player_1>", …)`＋`sendRichMessage`（當時在單一 testplugin 內，每個指令一個檔案） | 未單獨 commit |
| 2026-12-13 | 拆成三個獨立插件 `testplugins/{json,enum,replace}`，插件內共用 `Actions`、文本工具與 `common.*`；刪除 `testplugin/` | 本次 |

## 驗證
- 2026-12-08，`essentialsi18n-proxy` + `essentialsi18n-b`，bot `EI18N_En`（en_us）、`EI18N_Tw`（zh_tw）經 proxy：
  - 啟動 0 error、編譯無 deprecation 警告。
  - En 執行 json／enum-kill、json／enum-heal 對 Tw → En 收到英文，Tw 收到「EI18N_Tw 被 EI18N_En 制裁了」「EI18N_En 治療了你。」；
    原版死亡訊息沒有出現。
  - Tw 的 json-ping／enum-ping 為中文（良好）。
  - 兩個選單中英文標題（含「（JSON）」「（enum）」）、按鈕、說明參數（延遲、語言）與點擊回饋皆正確，物品無法被拿走。
  - 加上雙語註釋後重新部署，`/enum-kill`、`/json-heal` 正常。javadoc 那次（`d3c714d`）只改註釋，未重新部署。
- bot 的 LuckPerms 權限：`i18ntest.json`、`i18ntest.enum`；舊的 `i18ntest.use`、`.typed`、`killplayer`、`menu` 已 unset。
- 2026-12-13，同一組伺服器（EssentialsI18N、I18NTest 都換成 1.0.1）：啟動 0 error；bot 權限加 `i18ntest.replace`。
  - En `/replace-kill EI18N_Tw` → En 收到 "You killed EI18N_Tw." 與英文公告，Tw 收到「EI18N_Tw 被 EI18N_En 制裁了」，console 為英文。
  - Tw `/replace-heal EI18N_En` → Tw「你治療了 EI18N_En。」、En "EI18N_Tw healed you."；Tw `/replace-ping` 中文（良好）。
  - `/replace-menu`：Tw 中文標題「伺服器選單（replace）」、延遲與語言說明有代入，點語言按鈕回中文；En 點延遲回英文。顏色標籤皆正確解析。
  - console／RCON 執行 `replace-ping`、`json-ping` 當時是 Unknown command（只用 `hasPermission`，違反開發指引 A.5），2026-12-13 已修正，見下。
- 2026-12-13 三個獨立插件：`essentialsi18n-b` 移除舊 I18NTest、部署 I18NTest-Json／Enum／Replace 1.0.1，重啟 0 error，三個都 Enabling。
  - En 對 Tw 執行 json／enum／replace-kill：En 收到 "You killed EI18N_Tw." 與英文公告，Tw 三次都收到「EI18N_Tw 被 EI18N_En 制裁了」，console 三次英文公告。
  - Tw 對 En 執行三種 heal：Tw「你治療了 EI18N_En。」、En "EI18N_Tw healed you."（各三次）。json／enum-ping 中文、replace-ping（En 查 Tw）英文。
  - enum-menu（Tw）中文；治療按鈕回「已補滿血量與飽食度。」、延遲按鈕回「EI18N_Tw 的延遲：1 毫秒（良好）」（與指令共用的文本）。
    json-menu（Tw）中文、顏色正確，語言按鈕回中文。replace-menu（En）英文、顏色正確，治療／延遲按鈕回英文。
- **未驗證**：缺 key 時插件啟用失敗（只有 jshell 以假的 `Messages` 測過檢查邏輯）；Velocity 端沒有範例插件。
- 2026-12-13 依開發指引 v5 檢查：範例插件的 `.requires` 只用 `hasPermission`，console／RCON 無法執行（違反 A.5）→ 三個插件各加 `Permissions`（常數＋`allowed()`）。依 D.3.7 實測（En 無權限）：
  - 無權限：`/json-ping`、`/enum-kill`、`/replace-menu` 皆 Unknown command。
  - `op` 後：`/json-ping`、`/replace-kill` 仍 Unknown command；測完 `deop`。
  - 只給 `i18ntest.json.ping`：`/json-ping` 可用（"EI18N_En: 1 ms (good)"），`/json-kill` 仍被擋。
  - RCON：`json-ping` 回 "Console must name a player: /json-ping <player>"、`replace-ping EI18N_En` 回英文延遲、`enum-heal EI18N_En` 成功（bot 收到 "Rcon healed you."）。
  - 測完 `permission clear` 兩個 bot、移除 bot。
- 2026-12-25（`essentialsi18n-b`，I18NTest-Replace 1.1.0，改用 `Placeholder.unparsed`）：`/replace-ping`、`/replace-heal`、`/replace-kill`、`/replace-menu` 中文文本與代入值皆正確；RCON 執行 `replace-ping` 時 `<player>` 照字面顯示。本機以半個標籤、`§`、下一個佔位符等 5 組惡意值測試，都只顯示為文字。

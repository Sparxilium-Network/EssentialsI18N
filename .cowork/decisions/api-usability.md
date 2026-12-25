# API 易用性：Messages、Audience、語言檔、具名參數（2026-12-07，更新 2026-12-25）

用法見 `docs/I18N-API.md`；範例插件見 `testplugin-examples.md`。

## 使用者要求
- 改進可讀性與易用性，做幾種版本比較；用平面點號 key 的 JSON 與具名參數重寫；示範「先轉成 `Component` 再送出」。

## 採用
**A：綁定 namespace 的 `Messages`、`Audience` 多載、jar 內語言檔**
- `Audience` 版本是 `I18n` 的 default method。以 `Identity.UUID` 判斷玩家：Paper `Player`、Velocity `ConnectedPlayer` 都有，console 沒有 → 預設語言。
- `send` 用 `forEachAudience` 拆開群組，所以可以直接傳 `Server`、`World`。
- 語言檔直接從 anchor 類別所在的 jar 讀取，不經 ClassLoader：Paper `join-classpath` 時可能讀到其他插件的同名檔。
- YAML 用 `SafeConstructor`、禁止重複 key、別名上限 10（防 billion laughs）；JSON 用 Gson 嚴格模式、深度上限 32。

**E：具名參數 `Arg`**
- 沿用 `Object... args` 傳入，不增加多載。名稱限 `[a-z][a-z0-9_]{0,31}`（MiniMessage 標籤只能小寫）。
- `{name}` 只在有傳入同名 `Arg` 時才轉成 `<ph_name>`，前綴避免和 `<bold>` 等內建標籤衝突。
- 已知限制：標籤屬性裡的 `{name}` 不會代入（例如 `<click:run_command:'/msg {player}'>`）。不改成直接貼上原始值，那會造成標籤注入。

## 沒有放進 API 的寫法
都只用公開 API 就寫得出來，需要時由使用端自己寫。

| 方案 | 寫法 | 沒採用的原因 | 原始碼 |
|------|------|--------------|--------|
| B enum | `Msg.MENU_FOOTER.send(to, 1, 3)` | key 要在 enum 與語言檔兩邊維護 | I18NTest-Enum |
| C fluent | `Message.of(msg, "k").arg(1).sendTo(to)` | 冗長 | `7a575fe` |
| D 介面＋Proxy | `@Key("k") void footer(Audience to, int page)` | 反射，難除錯 | `7a575fe` |
| F 型別化常數（LuckPerms 形式） | `Args2<Integer,Integer> FOOTER = args2("menu.footer")` | 每種參數個數與型別都要寫一次，範例簡化時移除 | `4473c8d` |

- 其他插件的做法：字串 key（EssentialsX）、enum（Multiverse-Core、CoreProtect、ACF）、物件（Towny）、介面＋Proxy（moonshine）、型別化常數（LuckPerms）。
- Adventure 的 `GlobalTranslator` 只看客戶端語言，不知道 `/lang` 自選的語言，不能取代本 API（依設計推論，未實測）。

## 驗證
- 語言檔解析：重複 key、空值、語法錯誤、Java 物件標籤、別名炸彈都被拒絕；`Arg` 的調換順序、漏傳、混用位置參數符合文件。
- 測試伺服器：群組廣播時每人收到自己的語言，console 為預設語言；缺 key 回退英文；參數中的標籤原樣顯示。
- **未驗證**：Velocity 端沒有使用 API 的測試插件，`Audience` 判斷只確認過 `Identity.UUID` pointer 存在。

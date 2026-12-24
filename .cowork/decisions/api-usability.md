# API 易用性：Messages、Audience、語言檔、具名參數（2026-12-07，2026-12-08 整理）

範例插件 I18NTest 的結構、演變與實測見 `testplugin-examples.md`。

## 使用者要求
- 「有沒有辦法改進可讀性和 API 易用性」→「做給我看看，也可以多做不同版本給我參考」。
- 「嘗試用我貼的 JSON 重寫看看」（平面點號 key、`{detail}` 具名參數），並示範「先轉換 `line = component(...)`，
  再 `sendMessage(line)`，不要把轉換直接寫在 sendMessage 裡」。

## 結論（目前的 API）
- **A：namespace 綁定 + Audience + jar 內語言檔**（已實作）。
- **E：具名參數 `Arg` + JSON 語言檔**（已實作）。
- B enum、F 型別化常數**不進 API**，只在 I18NTest 當使用端範例（目前只留 enum 寫法）；C、D 已放棄。
  輔助類別都只用公開 API 就寫得出來，需要時使用端自己寫；之後若要收進 API，從 I18NTest 移入即可。

```java
private Messages msg;

public void onEnable() {
    msg = EssentialsI18NProvider.get().namespace("myplugin").registerResources(getClass(), "lang");
}

msg.send(sender, "welcome", Arg.of("player", sender.getName()));      // 依 sender 的語言
msg.send(getServer(), "broadcast", Arg.of("player", sender.getName())); // 群組：每人收到自己語言的版本
Component line = msg.component(viewer, "kill", Arg.of("killer", k), Arg.of("victim", v)); // 先轉換再送出
```

### A：Messages、Audience、語言檔
- API 新增：`I18n.namespace(ns)` → `Messages`；`I18n.localeOf/text/component/send(Audience, …)`（default method）；
  `I18n.registerDefaults(ns, locale, InputStream yaml)`；`Messages.registerResources(anchor, dir[, locales…])`。
  既有方法不變，舊寫法照常可用。
- 判斷玩家：`audience.get(Identity.UUID)`。Paper `Player` 有；Velocity 4.3.1 的 `ConnectedPlayer` 以
  `PointersSupplier` 提供 `Identity.UUID`（2026-12-07 用 javap 查 `.reference-only/velocity-4.3.1-45.jar` 確認）；console 沒有 → 預設語言。
- `send` 用 `forEachAudience` 拆開群組，所以 `Server`、`World` 也能直接用。
- 語言檔：`<dir>/<語言代碼>.yml` 或 `.json`，巢狀 → `a.b`，清單／陣列 → 以換行連接。直接讀 anchor 類別所在的 jar（`CodeSource`），
  不經 ClassLoader，避免 Paper `join-classpath` 時讀到 EssentialsI18N 或其他插件的同名檔。同一語言兩種檔案並存時拋出例外。
- YAML 解析用 `SafeConstructor`、禁止重複 key、別名上限 10（防 billion laughs），空值或清單中有物件會報錯。
- testplugin 的 resource filtering 只套用在 `paper-plugin.yml`，語言檔不做替換。
- 版本維持 1.0.0：還沒有正式發佈過（GitHub 只有 `1.0.0-dev.N`），第一個正式版直接包含此功能。

### E：具名參數＋JSON 語言檔
- `Arg` record（`Arg.of(name, value)`），透過既有的 `Object... args` 傳入，不新增方法多載。
  名稱限 `[a-z][a-z0-9_]{0,31}`（MiniMessage 標籤名稱只能小寫）。
- `TextFormatter`：`{name}` 只在有傳入同名 `Arg` 時轉成 `<ph_name>` 標籤，用 `Placeholder.unparsed` 代入；
  前綴 `ph_` 避免和 `<bold>` 等內建標籤衝突。沒傳入的 `{name}` 原樣顯示；位置參數只計算非 `Arg` 的參數，漏傳顯示 `<arg0>`。
- `JsonTexts` 用 Gson `JsonReader`（Strictness.STRICT，不用已棄用的 setLenient），自行檢查重複 key、巢狀深度上限 32，
  攤平規則與 YAML 共用 `YamlTexts.flatten`。Gson 2.14.0 由 Paper 與 Velocity 提供（provided）。

## 曾考慮的其他寫法
| 方案 | 寫法 | 呼叫長度 | key 打錯 | 參數檢查 | 狀態 |
|------|------|----------|----------|----------|------|
| A 字串 key | `msg.send(to, "menu.footer", …)` | 短 | 執行時顯示 `ns:key` | 無 | **API** |
| B enum | `Msg.MENU_FOOTER.send(to, 1, 3)` | 最短 | 編譯失敗 | 無 | I18NTest enum 寫法 |
| C fluent | `Message.of(msg, "k").arg(1).arg(3).sendTo(to)` | 長 | 執行時 | 無 | 已刪除（`7a575fe`） |
| D 介面 + Proxy | `@Key("k") void menuFooter(Audience to, int page, int total)` | 短 | 綁定時失敗 | 編譯器 | 已刪除（`7a575fe`） |
| E 具名參數 | `Arg.of("page", 1)` | 中 | 執行時 | 名稱比對 | **API**；I18NTest JSON 寫法 |
| F 型別化常數（LuckPerms） | `Args2<Integer,Integer> MENU_FOOTER = args2("menu.footer")` | 短 | 編譯失敗 | 編譯器 | 已刪除（`4473c8d`） |

- B：key 要在 enum 與語言檔兩邊維護；啟動時檢查預設語言有每個 key。
- D：用反射 Proxy 與 annotation，較難除錯；每則訊息一個方法。
- F：參考 LuckPerms `common/.../locale/Message.java`（MIT，只採用形式、未複製程式碼）。與 LuckPerms 不同，`build` 多一個收件人參數，
  因為語言依收件人（含 `/lang` 自選）決定。注意：介面常數要到第一次使用才會初始化，檢查 key 前要先
  `Class.forName(holder, true, …)` 強制載入，否則清單為空、檢查直接通過（已用 jshell 測試）。

### 其他開源插件的做法（2026-12-07 以 `gh` 讀原始碼）
| 寫法 | 專案 |
|------|------|
| A 字串 key | EssentialsX：`user.sendTl("key", args)` |
| B enum | Multiverse-Core 5 `MVCorei18n`、CoreProtect `Phrase`、ACF `MessageKeys`（都 implements key provider） |
| C 物件 | Towny `Translatable.of("key", args).append(...).locale(resident)` |
| D 介面 + Proxy | KyoriPowered/moonshine：`@Message("key")` 方法、`@Placeholder` 參數 |
| F 型別化常數 | LuckPerms `Message.java`（`Args0`～`Args6`） |
- Adventure 原生的 `Component.translatable` + `GlobalTranslator`（adventure-text-minimessage 5.2.0 內有 `MiniMessageTranslationStore`）
  依客戶端語言翻譯，不知道 `/lang` 自選語言，不能直接取代本 API；只依設計推論，未實測。

## 驗證（API 本身）
- 本機 `mvn clean package` 無警告。
- `YamlTexts`（jshell）：基本型別、巢狀、清單、空檔案正常；重複 key、空值、非對應根節點、語法錯誤、`!!java.io.File` 標籤、
  別名炸彈、清單內含物件都被拒絕。
- `Arg`／`JsonTexts`（javac）：中文調換參數順序、漏傳顯示 `{total}`、混用位置參數、名稱格式錯誤；JSON 重複 key／null／尾逗號／
  非物件／多餘內容皆報錯，`\/` 跳脫可讀。
- 測試伺服器（`essentialsi18n-proxy` + `essentialsi18n-b`，MySQL，bot `EI18N_En`／`EI18N_Tw`）：
  - 各自語言；巢狀 key 與兩個參數；只有英文的 key 回退英文。
  - `echo <red>x</red> {0} <click:…>hi` → 原樣顯示，未被解析。
  - 群組廣播：En、Tw 各看到自己語言，console 為預設語言英文。
  - console `i18n set` 覆寫立即生效，`i18n reset` 後恢復語言檔內容。載入順序 EssentialsI18N → I18NTest，0 error。
  - 具名參數：中文與英文玩家收到參數順序不同的版本。
- **未驗證**：Velocity 端沒有使用 API 的測試插件，`Audience` 判斷只以 bytecode 確認 `Identity.UUID` pointer 存在。

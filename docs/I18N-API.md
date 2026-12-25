# EssentialsI18N API 使用說明

> 最後修改：2026-12-25 ｜ 基於 commit：`a7f5136`

其他插件透過 EssentialsI18N 取得玩家語言的文本。可直接執行的範例見第 5 節（`testplugins/` 的三個範例插件）。

## 1. 加入相依
API 發佈在 Maven 倉庫 `https://m1-repo.sparxilium.com/releases`，公開讀取，不需要帳號。

> 目前還沒有正式版。開發期間請改用 snapshots 倉庫 `https://m1-repo.sparxilium.com/snapshots`，
> 版本寫 `1.0.2-SNAPSHOT`；第一個正式版發佈後再把下面範例的版本換成正式版號。

**Maven**
```xml
<repository>
    <id>sparxilium</id>
    <name>M1 Repository</name>
    <url>https://m1-repo.sparxilium.com/releases</url>
</repository>

<dependency>
    <groupId>com.sparxilium</groupId>
    <artifactId>essentialsi18n-api</artifactId>
    <version>1.0.2</version>
    <scope>provided</scope>
</dependency>
```

**Gradle（Kotlin DSL）**
```kotlin
repositories {
    maven("https://m1-repo.sparxilium.com/releases") {
        name = "sparxilium"
        content { includeGroup("com.sparxilium") }
    }
}
dependencies {
    compileOnly("com.sparxilium:essentialsi18n-api:1.0.2")
}
```
- 開發中的版本在 `https://m1-repo.sparxilium.com/snapshots`，版本寫 `X.Y.Z-SNAPSHOT`（例如 `1.0.2-SNAPSHOT`），每次推送到 `main` 更新；正式插件請用正式版。
- 倉庫附有 sources 與 javadoc jar，IDE 可直接查看說明。
- 不要把 API 打包（shade）進自己的插件。

**Paper（`paper-plugin.yml`）**
```yaml
dependencies:
  server:
    EssentialsI18N:
      load: BEFORE
      required: true
      join-classpath: true
```
傳統 `plugin.yml` 則寫 `depend: [EssentialsI18N]`。

**Velocity**
```java
@Plugin(id = "myplugin", dependencies = {@Dependency(id = "essentialsi18n")})
```

## 2. 註冊預設文本
建議用 `namespace(...)` 取得綁定 namespace 的 `Messages`，存成欄位，之後都不用再傳 namespace。
在 onEnable（Velocity：建構子或 `ProxyInitializeEvent`）註冊：

**語言檔（建議）**：放在 jar 內的 `src/main/resources/lang/<語言代碼>.json` 或 `.yml`，兩種格式可混用，
但同一語言只能有一個檔案。

JSON：key 可直接寫成平面的 `menu.title`，也可以巢狀；陣列以換行接成一段文本。
```json
{
  "welcome": "<gold>Welcome, {player}!",
  "kill": "<red>{killer}</red> killed <red>{victim}</red>",
  "menu.title": "<gold><bold>Menu",
  "menu.footer": "<gray>Page {page} of {total}"
}
```
YAML：可寫註解、巢狀 key 與多行清單。
```yaml
# lang/en_us.yml
welcome: "<gold>Welcome, {0}!"
balance: "<yellow>Balance: <white>{0}"
menu:                 # 巢狀寫法會接成 menu.title、menu.footer
  title: "<gold><bold>Menu"
  footer: "<gray>Page {0} of {1}"
help:                 # 清單會以換行接成一段文本
  - "<gold>/myplugin</gold> <gray>- show help"
  - "<gold>/myplugin balance</gold> <gray>- show balance"
```
```java
private Messages msg;

@Override
public void onEnable() {
    msg = EssentialsI18NProvider.get().namespace("myplugin")
        .registerResources(getClass(), "lang");   // 自動載入 lang/ 內所有 <語言代碼>.json／.yml
}
```
- `registerResources(getClass(), "lang", "en_us", "zh_tw")` 只載入指定語言，缺檔時拋出例外。
- 語言檔直接從你的插件 jar 讀取（`getClass()` 所在的 jar），不會讀到其他插件的同名檔案。
- 檔案用 UTF-8。不允許重複 key、Java 物件標籤，空值（`null`）會報錯；JSON 採嚴格模式（不接受註解、尾逗號）。
- 若 Maven 對 resources 開了 filtering，請把語言檔排除，否則文本中的 `${...}` 會被替換。

**直接寫在程式裡**：
```java
msg.registerDefaults("en_us", Map.of(
    "welcome", "<gold>Welcome, {0}!",
    "balance", "<yellow>Balance: <white>{0}"));
```

規則：
- **namespace**：建議用插件名稱小寫，只能用小寫英數與 `_ - .`。
- **key**：英數與 `_ - .`。
- **語言代碼**：小寫底線格式，如 `en_us`、`zh_tw`、`ja_jp`。
- **文本**：[MiniMessage](https://docs.papermc.io/adventure/minimessage/format) 格式。參數可寫具名的 `{player}`（建議），或位置 `{0}`、`{1}`…。文本裡要顯示 `<…>` 字樣時用 `\<` 跳脫，或改用 `[…]`。
- **參數名稱**：小寫英文字母開頭，只含小寫英文字母、數字與 `_`，最長 32 字元（例如 `player_1`）。
- 每次啟動都要註冊：預設文本只存在記憶體（除非伺服器開了 `storage.store-default-texts`）。管理員用 `/i18n set` 覆寫過的文本不會被蓋掉。
- 文本只在**有註冊它的伺服器**上查得到。Velocity 插件要顯示的文本，請在 Velocity 插件裡註冊。

## 3. 送出與取得文本
```java
import static com.sparxilium.essentialsi18n.api.Arg.of;   // 或寫 Arg.of(...)

msg.send(sender, "welcome", of("player", sender.getName()));        // 以 sender 的語言送出
msg.send(getServer(), "broadcast", of("player", sender.getName())); // 全伺服器：每個人收到自己語言的版本
Component c = msg.component(player, "balance", of("amount", 100));  // 只產生 Component（例如放進物品名稱）
String plain = msg.text(player, "balance", of("amount", 100));      // 純文字（已移除格式）
msg.send(sender, "old.style", "a", "b");                            // 位置參數 {0}、{1} 仍可用
```

**先轉換、再送出**：要對每個收件人加工訊息（加前綴、記錄、放進 GUI）時，先用 `component` 取得該收件人語言的
`Component`，再自己送出。每個人的語言不同，所以轉換要在迴圈裡逐一做：
```java
for (Player viewer : Bukkit.getOnlinePlayers()) {
    Component line = msg.component(viewer, "kill", of("killer", killer), of("victim", victim)); // ① 轉換
    viewer.sendMessage(line);                                                                   // ② 送出
}
```
- 參數可以傳任何 Adventure `Audience`：Paper 的 `CommandSender`／`Player`、Velocity 的 `Player`／`CommandSource`。
  - 玩家（帶有 `Identity.UUID`）用玩家的語言；console 等其他對象用伺服器預設語言。
  - 群組（Paper 的 `Server`、`World`，或 `Audience.audience(...)`）會拆開，每個成員各自收到自己語言的版本。
- 也可以傳 `UUID`（玩家不在線時也能查）或直接指定語言代碼字串。

| `Messages` 方法 | 說明 |
|------|------|
| `send(Audience, key, args...)` | 以對象的語言送出 |
| `component(Audience｜UUID｜String locale, key, args...)` | 回傳 Adventure `Component` |
| `text(Audience｜UUID｜String locale, key, args...)` | 回傳純文字（已移除格式） |
| `raw(locale, key)` | 未代入參數的原始文本 |
| `registerResources(...)`／`registerDefaults(locale, map)` | 註冊預設文本 |
| `i18n()` | 底層的 `I18n` |

`I18n` 本身也有同樣的方法（多一個 namespace 參數），另外還有：

| `I18n` 方法 | 說明 |
|------|------|
| `localeOf(UUID)`／`localeOf(Audience)` | 實際使用的語言 |
| `chosenLocale(UUID)`／`setChosenLocale(UUID, locale)` | 讀取或設定玩家自選語言 |
| `defaultLocale()`／`availableLocales()` | 伺服器預設語言／目前有文本的語言 |
| `registerDefaults(ns, locale, InputStream yaml)` | 從任意 YAML 串流註冊（例如資料夾外的檔案） |

- **語言決定順序**：玩家自選（`/lang`）→ 客戶端語言 → 伺服器預設語言。
- **文本回退**：玩家語言沒有該 key 時用預設語言；都沒有時回傳 `namespace:key`。
- **參數**：字串參數一律當純文字插入，不會被解析成 MiniMessage 標籤，可以直接代入玩家輸入；傳入 `Component` 則原樣插入。
  - 具名參數 `Arg.of(name, value)` 和順序無關，翻譯可以自由調換位置（例如中文「{victim} 被 {killer} 殺死了」）。
  - 位置參數只計算非 `Arg` 的參數，兩者可以混用。同一名稱傳兩次會拋出例外。
  - 文本裡的 `{name}` 沒有傳入對應參數時原樣顯示；位置參數漏傳則顯示 `<arg0>`。
- 所有查詢只讀記憶體，可在任何執行緒呼叫，不會查詢資料庫。

## 4. 選用相依
EssentialsI18N 不是必要相依時，用 `EssentialsI18NProvider.find()` 取得 `Optional<I18n>`，沒有時自行回退。

## 5. 範例插件（I18NTest-Json／Enum／Replace）
`testplugins/` 是三個**獨立的範例插件**，各用一種寫法做同樣四個功能，方便並排比較整個插件的寫法。
三個可以同時裝在同一台伺服器（指令名稱不同）。註釋與 javadoc 皆為中英雙語。

| 插件 | 原始碼 | 寫法 | 語言檔 |
|------|------|------|------|
| I18NTest-Json | `testplugins/json/` | key 寫字串，具名參數 `{player}`＋`Arg.of(...)` | `lang/<語言>.json`（巢狀物件依指令分組） |
| I18NTest-Enum | `testplugins/enum/` | key 全列在 `Msg` enum，位置參數 `{0}`、`{1}` | `lang/<語言>.yml`（可寫註解說明參數） |
| I18NTest-Replace | `testplugins/replace/` | `raw()` 取原始文字，自己代入 `<player_1>` | `lang/<語言>.json` |

| 功能 | JSON | enum | replace |
|------|------|------|------|
| 殺死玩家，每位玩家收到自己語言的死亡公告 | `/json-kill <玩家>` | `/enum-kill <玩家>` | `/replace-kill <玩家>` |
| 治療自己或別人，雙方各自語言 | `/json-heal [玩家]` | `/enum-heal [玩家]` | `/replace-heal [玩家]` |
| 顯示延遲，依高低選不同文本 | `/json-ping [玩家]` | `/enum-ping [玩家]` | `/replace-ping [玩家]` |
| 箱子選單：標題、按鈕、說明依玩家語言 | `/json-menu` | `/enum-menu` | `/replace-menu` |

每個插件的結構相同，方便對照：
- `XxxExamplePlugin`：主類別。`onEnable` 註冊**一個** namespace（`i18ntest-json`／`i18ntest-enum`／`i18ntest-replace`）與 `lang/`，
  建立四個指令並註冊。
- `KillCommand`、`HealCommand`、`PingCommand`、`MenuCommand`：各一個指令。
- `Actions`：共用的遊戲邏輯（治療、依延遲挑文本）。治療指令和選單的治療按鈕用同一段程式、同一則文本；
  延遲指令和選單的延遲按鈕也一樣。`common.*` 文本（只有玩家可用、console 要指定玩家）由多個指令共用。
- 各寫法自己的共用文本工具：JSON 直接共用 `Messages`；enum 是 `Msg`（所有 key 的 enum，啟動時檢查語言檔）；
  replace 是 `Texts`（`get` 取原始文字、`value` 指定佔位符的值、`parse` 轉 Component）。

| | JSON | enum | replace |
|------|------|------|------|
| key | 呼叫處直接寫字串 | `Msg` 常數，打錯會編譯失敗，開服時檢查語言檔有沒有漏寫 | 呼叫處直接寫字串 |
| 參數 | 具名 `{player}`，翻譯可自由調換順序；API 自動跳脫 | 位置 `{0}`、`{1}`；意義寫在 `Msg` 常數的 javadoc | 佔位符 `<player_1>`，程式自己用 `Placeholder.unparsed` 代入 |
| 廣播 | `msg.send(Bukkit.getServer(), key, …)` 一行，API 依每個接收者的語言轉換 | 同 JSON | 要逐一處理每個接收者（各自取文字、replace、送出） |
| 適合 | 訊息少、想寫得短；翻譯人員需要看懂參數名稱 | 訊息多、想讓 IDE 補全與找使用處 | 習慣「取字串 → replace → 送出」、從舊插件改過來 |

以 ping 為例，三種寫法的差別只在 key 與參數怎麼寫：
```java
// JSON（testplugins/json/…/PingCommand.java）
// "ping": { "good": "<white>{player}</white><gray>: <green>{ping} ms</green> (good)" }
msg.send(viewer, Actions.pingKey(ping), Arg.of("player", target.getName()), Arg.of("ping", ping));
```
```java
// enum（testplugins/enum/…/PingCommand.java）
// ping:
//   good: "<white>{0}</white><gray>: <green>{1} ms</green> (good)"
Actions.pingText(ping).send(viewer, target.getName(), ping);   // pingText 回傳 Msg.PING_GOOD／PING_OK／PING_BAD
```
```java
// replace（testplugins/replace/…/PingCommand.java）
// "ping": { "good": "<white><player_1></white><gray>: <green><ping> ms</green> (good)" }
String text = texts.get(viewer, Actions.pingKey(ping));        // = msg.raw(localeOf(viewer), key).orElse(key)
viewer.sendRichMessage(text,
    Texts.value("player_1", target.getName()),                 // value = Placeholder.unparsed(名稱, 字串)
    Texts.value("ping", ping));
```
- 自己代入值時一律用 `Placeholder.unparsed`，**不要用 `String.replace`**，加上 `escapeTags` 也不行：聊天內容、物品名稱、暱稱等
  可自訂的文字能用半個標籤繞過跳脫，讓 `<click:run_command:...>` 生效。JSON／enum 寫法由 API 代入參數，已經處理好。
- 參數不能放在標籤的屬性裡：`<click:run_command:'/msg {player}'>` 不會代入。需要時請在程式裡用 `Component.clickEvent(...)` 組出來。
- 選單的標題、物品名稱與說明要的是 `Component`：JSON／enum 用 `component()`；replace 用 `MiniMessage.deserialize`。
- 權限：`i18ntest.<json|enum|replace>.<kill|heal|ping|menu>`，或父權限 `i18ntest.json`、`i18ntest.enum`、`i18ntest.replace`；console 與 RCON 不需要權限；
  全部預設不給（OP 也沒有）。完整的指令與權限表見 [PERMISSIONS.md](PERMISSIONS.md)。
- 範例插件只用來參考，不隨正式版發佈。

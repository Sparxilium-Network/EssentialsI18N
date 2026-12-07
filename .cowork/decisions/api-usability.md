# API 易用性：Messages、Audience、語言檔（2026-12-07）

## 使用者要求
- 「有沒有辦法改進可讀性和 API 易用性」→「做給我看看，也可以多做不同版本給我參考」。

## 已實作：方案 A（namespace 綁定 + Audience + 語言檔）
```java
private Messages msg;

public void onEnable() {
    msg = EssentialsI18NProvider.get().namespace("myplugin").registerResources(getClass(), "lang");
}

msg.send(sender, "welcome", sender.getName());        // 依 sender 的語言
msg.send(getServer(), "broadcast", sender.getName()); // 群組：每人收到自己語言的版本
Component c = msg.component(player, "menu.footer", 1, 3);
```
- API 新增：`I18n.namespace(ns)` → `Messages`；`I18n.localeOf/text/component/send(Audience, …)`（default method）；
  `I18n.registerDefaults(ns, locale, InputStream yaml)`；`Messages.registerResources(anchor, dir[, locales…])`。
  既有方法不變，舊寫法照常可用。
- 判斷玩家：`audience.get(Identity.UUID)`。Paper `Player` 有；Velocity 4.3.1 的 `ConnectedPlayer` 以
  `PointersSupplier` 提供 `Identity.UUID`（2026-12-07 用 javap 查 `reference-only/velocity-4.3.1-45.jar` 確認）；console 沒有 → 預設語言。
- `send` 用 `forEachAudience` 拆開群組，所以 `Server`、`World` 也能直接用。
- 語言檔：`<dir>/<語言代碼>.yml`，巢狀 → `a.b`，清單 → 以換行連接。直接讀 anchor 類別所在的 jar（`CodeSource`），
  不經 ClassLoader，避免 Paper `join-classpath` 時讀到 EssentialsI18N 或其他插件的同名檔。
  解析用 `SafeConstructor`、禁止重複 key、別名上限 10（防 billion laughs），空值或清單中有物件會報錯。
- 版本維持 1.0.0：還沒有正式發佈過（GitHub 只有 `1.0.0-dev.1`），第一個正式版直接包含此功能。
- I18NTest 改用語言檔（`lang/en_us.yml`、`zh_tw.yml`），新增 `help`（清單）、`menu`（巢狀 key、兩個參數）、
  `broadcast`（群組）。testplugin 的 resource filtering 只套用在 `paper-plugin.yml`，語言檔不做替換。

## 參考方案（建在方案 A 之上，API 未改）
B、C、D 依使用者要求「做出三個版本在測試插件」，實作在 I18NTest，功能相同（無參數＝welcome、`menu`、`echo`、`broadcast`），方便並排比較：
| 方案 | 指令 | 程式位置（`testplugin/src/main/java/com/sparxilium/i18ntest/`） |
|------|------|------|
| B enum | `/i18nenum` | `enumstyle/Msg.java`、`EnumStyleCommand.java` |
| F 型別化常數（LuckPerms） | `/i18ntyped` | `typed/Args0～2.java`、`TypedTexts.java`、`TypedMessage.java`（原 `TestMessage.java`）、`TypedStyleCommand.java` |

這些輔助類別都只用公開 API 寫在使用端；若決定採用，可以把對應的類別移進 API。

2026-12-07 使用者決定「只留下 A、B、LuckPerms 三種給我參考，其他先移除」：C（`/i18nfluent`）與 D（`/i18ninterface`）已從 I18NTest 刪除，
程式可從 commit `7a575fe` 取回；下面保留它們的說明供比較。目前 I18NTest 有 `/i18ntest`（A）、`/i18nenum`（B）、`/i18ntyped`（F）。
同日使用者要求「指令都先做成只有 hello world <player>，還有一 menu 方便參考」：三個指令都只剩
無參數（`hello`：「Hello world, 玩家!」）與 `menu`（`menu.title` + `menu.footer` 兩個參數）；語言檔只剩這三個 key。
先前的 help、echo、broadcast、`<key>`、only-english 等測試項目已移除（實測紀錄仍保留在下方）。

### 三種寫法完全分離（2026-12-07）
使用者要求：「三種能不能完全分離，例如 i18nenum、i18ntype、i18njson，不要共用任何東西，方便評估」。
`/i18ntest` 改名為 `/i18njson`，主類別 `I18nTestPlugin` 只負責呼叫各自的 `init` 與註冊指令：
| 指令 | package | namespace | 語言檔 | 參數 | 權限 |
|------|---------|-----------|--------|------|------|
| `/i18njson` | `jsonstyle/JsonStyleCommand.java` | `i18njson` | `lang/json/*.json` | 具名 `{player}`，呼叫端 `Arg.of` | `i18ntest.json` |
| `/i18nenum` | `enumstyle/` | `i18nenum` | `lang/enum/*.yml` | 位置 `{0}`（中文以 `{1} 被 {0}` 調換順序） | `i18ntest.enum` |
| `/i18ntyped` | `typed/` | `i18ntyped` | `lang/typed/*.yml` | 具名 `{player}`，名稱寫在 `TypedMessage` 宣告 | `i18ntest.typed` |
- 三者各有 hello、`menu`、`kill <victim>`；文本加上 `[JSON]`／`[Enum]`／`[Typed]` 或不同顏色，方便分辨來源。
- `i18ntest.use` 已移除，改成三個權限，都是 `default: false`。
- 驗證（essentialsi18n-b）：啟動 0 error；Tw bot `/i18njson`、`/i18nenum`、`/i18ntyped menu` 為各自中文；
  En bot 執行三種 `kill`，En 收到「EI18N_En killed …」，Tw 收到「… 被 EI18N_En 殺死了」；`/i18ntest` 已是 Unknown command。
  bot 的 LuckPerms 權限已改成三個新權限（`i18ntest.use` 已 unset）。

### B：enum 列出 key
```java
enum Msg {
    WELCOME("welcome"), ECHO("echo"), MENU_TITLE("menu.title"), MENU_FOOTER("menu.footer");

    private static Messages messages;
    private final String key;
    Msg(String key) { this.key = key; }

    /** onEnable 呼叫；檢查每個 key 在預設語言都有文本，漏寫時啟動就失敗 */
    static void init(Messages m) {
        messages = m;
        for (Msg msg : values()) {
            if (m.raw(m.i18n().defaultLocale(), msg.key).isEmpty()) {
                throw new IllegalStateException("Missing default text: " + msg.key);
            }
        }
    }

    void send(Audience to, Object... args) { messages.send(to, key, args); }
}

Msg.WELCOME.send(sender, sender.getName());
```
- 優點：key 打錯字會編譯失敗；IDE 可補全、找使用處；啟動時檢查語言檔漏寫。
- 缺點：key 要在 enum 與 YAML 兩邊維護；參數個數與型別仍不檢查。

### C：流暢（fluent）寫法（已從 I18NTest 移除）
```java
Message.of(msg, "menu.footer").arg(1).arg(3).sendTo(sender);
```
- 優點：參數多時逐一列出，比 varargs 清楚；之後要加具名參數（`.arg("page", 1)`）也容易擴充。
- 缺點：比方案 A 長，每次多建一個物件；key 仍是字串。

### D：介面描述訊息（Proxy 自動實作）（已從 I18NTest 移除）
```java
interface TestMessages {
    @Key("welcome")     void welcome(Audience to, String playerName);
    @Key("menu.footer") void menuFooter(Audience to, int page, int total);
    @Key("menu.title")  Component menuTitle(Audience to);
}

TestMessages m = MessageBinder.bind(msg, TestMessages.class); // 綁定時檢查 key 與參數形式
m.welcome(sender, sender.getName());
m.menuFooter(sender, 1, 3);
```
- 優點：參數個數與型別都由編譯器檢查；方法名就是文件，最好讀；回傳 `void` 就送出、回傳 `Component` 就只產生。
- 缺點：用到反射 Proxy 與 annotation，較難除錯；每則訊息都要宣告一個方法。

### F：型別化常數（參考 LuckPerms）
使用者要求「拿 LuckPerms 給我參考」。LuckPerms 的 `common/.../locale/Message.java`（MIT）把每則訊息寫成
`Args1<String> X = label -> translatable().key("…").args(…).build();`，`ArgsN` 介面只有 `build(...)` 與
`send(sender, ...)`；翻譯交給 Adventure `GlobalTranslator`（`TranslationRegistry` 讀 `.properties`）。
本專案的版本（未複製 LuckPerms 程式碼，只採用形式）：
```java
public interface TestMessage {
    Args1<String> WELCOME = args1("welcome");
    Args2<Integer, Integer> MENU_FOOTER = args2("menu.footer");
    Args2<Integer, Integer> MENU = (to, page, total) -> Component.join(JoinConfiguration.newlines(),
        MENU_TITLE.build(to), MENU_FOOTER.build(to, page, total));   // 可在程式裡組合
}
TestMessage.MENU_FOOTER.send(sender, 1, 3);
```
- 與 LuckPerms 的差異：`build` 多一個收件人參數，因為語言依收件人（含 `/lang` 自選）決定；文本仍在 YAML，不用 `GlobalTranslator`
  （它只看客戶端語言）。
- 優點：參數個數與型別由編譯器檢查，不用反射；所有訊息集中一處，可補全、找使用處；可以組合多則訊息。
- 缺點：每則訊息一個常數；`ArgsN` 要依參數個數各寫一個介面（LuckPerms 到 Args6）。
- 注意：介面常數要到第一次使用才會初始化，`TypedTexts.init(msg, TestMessage.class)` 會先強制載入類別再檢查 key，
  否則檢查會因清單為空而直接通過（已用 jshell 以假的 `Messages` 測試：缺 `menu.footer` 時拋出例外，齊全時通過）。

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

### E：具名參數＋JSON 語言檔（已實作，2026-12-07）
- 使用者要求：「嘗試用我貼的 JSON 重寫看看」（平面點號 key、`{detail}` 具名參數），並示範
  「先轉換 `line = component(...)`，再 `sendMessage(line)`，不要把轉換直接寫在 sendMessage 裡」。
- API：新增 `Arg` record（`Arg.of(name, value)`），透過既有的 `Object... args` 傳入，不新增方法多載。
  名稱限 `[a-z][a-z0-9_]{0,31}`（MiniMessage 標籤名稱只能小寫）。
- `TextFormatter`：`{name}` 只在有傳入同名 `Arg` 時轉成 `<ph_name>` 標籤，用 `Placeholder.unparsed` 代入；
  前綴 `ph_` 避免和 `<bold>` 等內建標籤衝突。沒傳入的 `{name}` 原樣顯示。位置參數只計算非 `Arg` 的參數。
- JSON：`JsonTexts` 用 Gson `JsonReader`（Strictness.STRICT，不用已棄用的 setLenient），自行檢查重複 key、
  巢狀深度上限 32，攤平規則與 YAML 共用 `YamlTexts.flatten`。Gson 2.14.0 由 Paper 與 Velocity 提供（provided）。
  `LangResources` 接受 `.yml`／`.json`，同一語言兩者並存時拋出例外。
- I18NTest 語言檔改成 `lang/*.json`；三種寫法都改用具名參數，並各加 `kill <victim>` 子指令，
  在迴圈裡為每個線上玩家先轉換、再送出。方案 F 的參數名稱寫在常數宣告（`args2("kill", "killer", "victim")`），
  呼叫端只傳值，名稱不會打錯。
- 驗證：本機以 javac 測試（中文調換參數順序、漏傳顯示 `{total}`、混用位置參數、名稱格式錯誤、JSON 重複 key／null／
  尾逗號／非物件／多餘內容皆報錯，`\/` 跳脫可讀）。測試伺服器 essentialsi18n-b：EI18N_En 執行 `/i18ntest kill Steve`，
  En 收到「EI18N_En killed Steve」，Tw 收到「Steve 被 EI18N_En 殺死了」；`/i18nenum kill`、`/i18ntyped kill`、
  hello、menu 皆正確。

### 比較
| 方案 | 呼叫長度 | key 打錯 | 參數檢查 | 實作成本 |
|------|----------|----------|----------|----------|
| A（已實作） | 短 | 執行時顯示 `ns:key` | 無 | 已完成 |
| B enum | 最短 | 編譯失敗 | 無 | 使用端數十行 |
| C fluent | 長 | 執行時 | 無 | 小 |
| D 介面 | 短 | 綁定時失敗 | 編譯器檢查 | 中（反射） |
| E 具名參數（已實作） | 中 | 執行時 | 名稱比對；F 風格可在宣告處固定名稱 | 已完成 |

## 驗證
- 本機 `mvn clean package` 無警告；testplugin jar 內含 `lang/en_us.yml`、`lang/zh_tw.yml`，`paper-plugin.yml` 版本正確帶入。
- `YamlTexts` 以 jshell 測試：基本型別、巢狀、清單、空檔案正常；重複 key、空值、非對應根節點、語法錯誤、
  `!!java.io.File` 標籤、別名炸彈、清單內含物件都被拒絕。
- 部署到 `essentialsi18n-proxy` + `essentialsi18n-b`（MySQL），bot `EI18N_En`（en_us）與 `EI18N_Tw`（zh_tw）經 proxy：
  - `/i18ntest` → 各自語言；`help` → 4 行中文；`menu` → 巢狀 key 與「第 1 頁，共 3 頁」；`only-english` → 回退英文。
  - `echo <red>x</red> {0} <click:…>hi` → 原樣顯示，未被解析。
  - `broadcast`（由 En 執行）→ En 看到英文、Tw 看到中文、console log 為預設語言英文。
  - console `i18n set i18ntest menu.title zh_tw …` 覆寫立即生效，`i18n reset` 後恢復語言檔內容。
  - 啟動 0 error，載入順序 EssentialsI18N → I18NTest。
- 三種寫法（2026-12-07，重新部署 I18NTest 後）：`/i18nenum`、`/i18nfluent`、`/i18ninterface` 各自的 welcome、`menu`、`echo`（標籤原樣顯示）在 zh_tw bot 上都正確；
  三者的 `broadcast` 由 en_us bot 執行，兩個 bot 各自看到自己語言；`/i18ninterface menu`（回傳 Component 的方法）在 en_us bot 顯示英文。
  `Msg.init` 與 `MessageBinder.bind` 的啟動檢查通過（0 error）；缺 key 時會讓 I18NTest 啟動失敗，此情況未實測。
- 方案 F（2026-12-07）：`/i18ntyped` 的 welcome、`menu`（組合訊息，一則兩行）、`echo` 在 zh_tw bot 正確，`menu` 在 en_us bot 為英文；
  `broadcast` 兩個 bot 各自語言；啟動 0 error；其他三種寫法照常可用。
- 移除 C、D 後（2026-12-07）：啟動 0 error；zh_tw bot 執行 `/i18ntest menu`、`/i18nenum menu`、`/i18ntyped menu` 都正確，
  `/i18nfluent`、`/i18ninterface` 回應 Unknown command。
- 精簡為 hello／menu 後（2026-12-07）：`plugin_deploy restart` 載入成功、0 error；zh_tw bot 執行三個指令的無參數與 `menu` 都顯示
  「哈囉世界，EI18N_Tw！」與「測試選單／第 1 頁，共 3 頁」。
- **未驗證**：Velocity 端沒有使用 API 的測試插件，`Audience` 判斷只以 bytecode 確認 `Identity.UUID` pointer 存在。
- 測試後已移除 bot、停止兩個 instance；bot 的 LuckPerms 權限（`i18ntest.use`、`essentialsi18n.lang`）留在測試 DB。

## I18NTest 改成實用範例（2026-12-08）
使用者要求：「將 JSON 和 ENUM 作為範例，不要用 i18nXXX，而是做例如 json-killplayer 指令、有內容的模擬選單等，有真正用途、給人參考」，
並要求「typed 就刪掉」。依先前討論，API 不收 enum／typed 輔助類別（見上方建議），只當使用端範例。
- typed（方案 F）、`/i18njson`、`/i18nenum`、`/i18ntyped` 與其語言檔全部刪除（程式可從 commit `4473c8d` 取回）。
- **擊殺公告（JSON）** `killfeed/KillFeed.java`，namespace `i18ntest-killfeed`，`lang/killfeed/*.json`，權限 `i18ntest.killplayer`：
  - `/json-killplayer <玩家>`（Paper `ArgumentTypes.player()`）：記下兇手後交給目標玩家的排程器 `setHealth(0)`（Folia）。
  - `PlayerDeathEvent`：被指令或其他玩家殺死時 `deathMessage(null)`，逐一為每個線上玩家轉換成自己語言再送出，console 也記一筆；
    其他死因保留原版訊息（原版本來就依客戶端語言翻譯）。具名參數 `{killer}`、`{victim}`，中文語序不同。
- **伺服器選單（enum）** `servermenu/`，namespace `i18ntest-servermenu`，`lang/servermenu/*.yml`，權限 `i18ntest.menu`：
  - `Msg` enum 列出文本 key，啟動時檢查；`MenuButton` enum 每個常數是一個按鈕（格子、圖示、名稱／說明 key、點擊動作）。
  - `/enum-menu` 開 27 格箱子介面，標題、物品名稱、說明依開啟者語言；以 `InventoryHolder` 辨識選單（不比對標題，因為各語言不同）。
  - 按鈕：回到出生點（`teleportAsync`）、治療、語言（說明顯示目前語言 `{0}`，點擊提示 `/lang`）、關閉。
- 驗證（essentialsi18n-b，2026-12-08）：啟動 0 error、編譯無 deprecation 警告。
  - En bot `/json-killplayer EI18N_Tw` → En 收到「You killed EI18N_Tw.」與「EI18N_Tw was struck down by EI18N_En's command」，
    Tw 收到「EI18N_Tw 被 EI18N_En 用指令制裁了」，原版死亡訊息未出現；console 日誌為英文版。
  - Tw bot `/enum-menu` → 標題「伺服器選單」、四個中文按鈕、說明「目前：zh_tw」；En bot 為英文版、「Current: en_us」。
    點治療、回到出生點、語言、關閉皆有對應語言的回饋，物品無法被拿走。
  - bot 權限改為 `i18ntest.killplayer`、`i18ntest.menu`，舊的 `i18ntest.json/.enum/.typed` 已 unset。

## 每個功能兩種寫法、每個指令一個檔案（2026-12-08）
使用者要求：「多做幾個範例，兩個要完全分開，讓其他人一眼就能看到兩個不同，同一種功能同時給兩種寫法（json-kill、enum-kill 這類）」，
以及「單條指令也要分開，一次只能看到一個指令的程式碼，不共用」。
- 取代上一節的 killfeed／servermenu（可從 commit `2cc2dfe` 取回）。每個指令一個檔案，自帶語言檔資料夾、namespace、權限；
  enum 寫法的 `Msg` enum（與選單的 `Button` enum）寫成該檔案內的 private 巢狀 enum，不共用。
| 功能 | JSON（`json/`、`lang/json-xxx/*.json`、具名 `{player}`） | enum（`enums/`、`lang/enum-xxx/*.yml`、位置 `{0}`） |
|------|------|------|
| 殺死玩家＋各自語言的死亡公告（只換掉自己指令造成的死亡） | `/json-kill <玩家>` `JsonKill.java` | `/enum-kill <玩家>` `EnumKill.java` |
| 治療自己或別人（雙方各自語言） | `/json-heal [玩家]` `JsonHeal.java` | `/enum-heal [玩家]` `EnumHeal.java` |
| 延遲，依高低選不同文本 | `/json-ping [玩家]`：字串組 key `"ping." + quality` | `/enum-ping [玩家]`：`Msg.GOOD/OK/BAD` 常數 |
| 箱子選單（回出生點、治療、延遲、語言、關閉） | `/json-menu`：`record Button` 列表＋字串組 key | `/enum-menu`：`Button` enum 常數各自實作 click |
- namespace 與指令同名（`json-kill`…）。權限 `i18ntest.json.kill`… 共 8 個，`i18ntest.json`／`i18ntest.enum` 為父權限，皆 `default: false`。
- 驗證（essentialsi18n-b）：啟動 0 error、無 deprecation 警告。En bot 執行 json/enum-kill、json/enum-heal Tw → En 收到英文、
  Tw 收到「EI18N_Tw 被 EI18N_En 制裁了」「EI18N_En 治療了你。」；Tw 的 json-ping／enum-ping 為中文（良好）；
  兩個選單中英文標題（含「（JSON）」「（enum）」）、按鈕、說明參數（延遲、語言）與點擊回饋皆正確；日誌無 I18NTest 警告。
  bot 權限改為 `i18ntest.json`、`i18ntest.enum`（舊的 killplayer、menu 已 unset）。
- 2026-12-08 使用者要求「測試插件都做中英雙語註釋」：所有 Java（javadoc 與 // 註解）、`paper-plugin.yml`、YAML 語言檔的註解改為
  英文＋繁體中文；JSON 語言檔格式不允許註解，維持不變。部署後 bot 測 `/enum-kill`、`/json-heal` 正常。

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
| C fluent | `/i18nfluent` | `fluent/Message.java`、`FluentStyleCommand.java` |
| D 介面 | `/i18ninterface` | `iface/Key.java`、`TestMessages.java`、`MessageBinder.java`、`InterfaceStyleCommand.java` |

這些輔助類別都只用公開 API 寫在使用端；若決定採用，可以把對應的類別移進 API。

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

### C：流暢（fluent）寫法
```java
Message.of(msg, "menu.footer").arg(1).arg(3).sendTo(sender);
```
- 優點：參數多時逐一列出，比 varargs 清楚；之後要加具名參數（`.arg("page", 1)`）也容易擴充。
- 缺點：比方案 A 長，每次多建一個物件；key 仍是字串。

### D：介面描述訊息（Proxy 自動實作）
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

### E：具名參數（需要改格式化，尚未寫程式）
- 文本寫 `<gold>Welcome, {player}!`，呼叫時 `msg.send(sender, "welcome", Arg.of("player", name))`。
- 優點：翻譯人員看得懂參數意義，可以調整順序。
- 缺點：要改 `TextFormatter` 並與 `{0}` 並存，呼叫端稍長。

### 比較
| 方案 | 呼叫長度 | key 打錯 | 參數檢查 | 實作成本 |
|------|----------|----------|----------|----------|
| A（已實作） | 短 | 執行時顯示 `ns:key` | 無 | 已完成 |
| B enum | 最短 | 編譯失敗 | 無 | 使用端數十行 |
| C fluent | 長 | 執行時 | 無 | 小 |
| D 介面 | 短 | 綁定時失敗 | 編譯器檢查 | 中（反射） |
| E 具名參數 | 中 | 執行時 | 名稱比對 | 中（改格式化） |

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
- **未驗證**：Velocity 端沒有使用 API 的測試插件，`Audience` 判斷只以 bytecode 確認 `Identity.UUID` pointer 存在。
- 測試後已移除 bot、停止兩個 instance；bot 的 LuckPerms 權限（`i18ntest.use`、`essentialsi18n.lang`）留在測試 DB。

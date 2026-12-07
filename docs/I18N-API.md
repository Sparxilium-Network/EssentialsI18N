# EssentialsI18N API 使用說明

> 最後修改：2026-12-07 ｜ 基於 commit：`ae7cfac`

其他插件透過 EssentialsI18N 取得玩家語言的文本。完整範例見 `testplugin/`（I18NTest）。

## 1. 加入相依
API 發佈在 Maven 倉庫 `https://m1-repo.sparxilium.com/releases`，公開讀取，不需要帳號。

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
    <version>1.0.0</version>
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
    compileOnly("com.sparxilium:essentialsi18n-api:1.0.0")
}
```
- 開發中的版本在 `https://m1-repo.sparxilium.com/snapshots`，版本寫 `X.Y.Z-SNAPSHOT`（例如 `1.0.1-SNAPSHOT`），每次推送到 `main` 更新；正式插件請用正式版。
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

**語言檔（建議）**：放在 jar 內的 `src/main/resources/lang/<語言代碼>.yml`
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
        .registerResources(getClass(), "lang");   // 自動載入 lang/ 內所有 <語言代碼>.yml
}
```
- `registerResources(getClass(), "lang", "en_us", "zh_tw")` 只載入指定語言，缺檔時拋出例外。
- 語言檔直接從你的插件 jar 讀取（`getClass()` 所在的 jar），不會讀到其他插件的同名檔案。
- 檔案用 UTF-8。不允許重複 key、Java 物件標籤，空值會報錯。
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
- **文本**：[MiniMessage](https://docs.papermc.io/adventure/minimessage/format) 格式，`{0}`、`{1}`… 為參數位置。文本裡要顯示 `<…>` 字樣時用 `\<` 跳脫，或改用 `[…]`。
- 每次啟動都要註冊：預設文本只存在記憶體（除非伺服器開了 `storage.store-default-texts`）。管理員用 `/i18n set` 覆寫過的文本不會被蓋掉。
- 文本只在**有註冊它的伺服器**上查得到。Velocity 插件要顯示的文本，請在 Velocity 插件裡註冊。

## 3. 送出與取得文本
```java
msg.send(sender, "welcome", sender.getName());        // 以 sender 的語言送出
msg.send(getServer(), "broadcast", sender.getName()); // 全伺服器：每個人收到自己語言的版本
Component c = msg.component(player, "balance", 100);  // 只產生 Component（例如放進物品名稱）
String plain = msg.text(player, "balance", 100);      // 純文字（已移除格式）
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
- 所有查詢只讀記憶體，可在任何執行緒呼叫，不會查詢資料庫。

## 4. 選用相依
EssentialsI18N 不是必要相依時，用 `EssentialsI18NProvider.find()` 取得 `Optional<I18n>`，沒有時自行回退。

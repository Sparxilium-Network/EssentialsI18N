# EssentialsI18N API 使用說明

> 最後修改：2026-12-07 ｜ 基於 commit：`371c493`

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
在 onEnable（Velocity：建構子或 `ProxyInitializeEvent`）註冊：
```java
I18n i18n = EssentialsI18NProvider.get();
i18n.registerDefaults("myplugin", "en_us", Map.of(
    "welcome", "<gold>Welcome, {0}!",
    "balance", "<yellow>Balance: <white>{0}"));
i18n.registerDefaults("myplugin", "zh_tw", Map.of(
    "welcome", "<gold>歡迎，{0}！"));
```
- **namespace**：建議用插件名稱小寫，只能用小寫英數與 `_ - .`。
- **key**：英數與 `_ - .`。
- **語言代碼**：小寫底線格式，如 `en_us`、`zh_tw`、`ja_jp`。
- **文本**：[MiniMessage](https://docs.papermc.io/adventure/minimessage/format) 格式，`{0}`、`{1}`… 為參數位置。
- 每次啟動都要註冊：預設文本只存在記憶體（除非伺服器開了 `storage.store-default-texts`）。管理員用 `/i18n set` 覆寫過的文本不會被蓋掉。
- 文本只在**有註冊它的伺服器**上查得到。Velocity 插件要顯示的文本，請在 Velocity 插件裡註冊。

## 3. 取得文本
```java
player.sendMessage(i18n.component(player.getUniqueId(), "myplugin", "welcome", player.getName()));
String plain = i18n.text(player.getUniqueId(), "myplugin", "balance", 100);
```
| 方法 | 說明 |
|------|------|
| `component(UUID, ns, key, args...)` | 依玩家語言回傳 Adventure `Component` |
| `text(UUID, ns, key, args...)` | 依玩家語言回傳純文字（已移除格式） |
| `component(String locale, ...)`／`text(String locale, ...)` | 指定語言 |
| `raw(locale, ns, key)` | 未代入參數的原始文本 |
| `localeOf(UUID)` | 玩家實際使用的語言 |
| `chosenLocale(UUID)`／`setChosenLocale(UUID, locale)` | 讀取或設定玩家自選語言 |
| `defaultLocale()`／`availableLocales()` | 伺服器預設語言／目前有文本的語言 |

- **語言決定順序**：玩家自選（`/lang`）→ 客戶端語言 → 伺服器預設語言。
- **文本回退**：玩家語言沒有該 key 時用預設語言；都沒有時回傳 `namespace:key`。
- **參數**：字串參數一律當純文字插入，不會被解析成 MiniMessage 標籤，可以直接代入玩家輸入；傳入 `Component` 則原樣插入。
- 所有查詢只讀記憶體，可在任何執行緒呼叫，不會查詢資料庫。

## 4. 選用相依
EssentialsI18N 不是必要相依時，用 `EssentialsI18NProvider.find()` 取得 `Optional<I18n>`，沒有時自行回退。

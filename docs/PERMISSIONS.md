# 權限與指令

> 最後修改：2026-12-25 ｜ 基於 commit：`a7f5136`

EssentialsI18N 的所有指令、權限與授權方式。安裝與設定見 [README.md](../README.md)。

## 規則

- **所有權限預設都不給，OP 也不例外**，需要用 LuckPerms 等權限插件授權。
- proxy（Velocity）與後端（Paper／Folia）**各自檢查權限**，權限名稱相同。proxy 用 `lpv` 指令授權，後端用 `lp`。兩邊的 LuckPerms 共用資料庫時，授權一次即可；沒有共用時，兩邊都要授權。
- proxy 的 console、後端的 console 與 RCON 不受權限限制。指令方塊仍需要權限。
- 沒有權限時，指令會直接隱藏，顯示為未知指令；後端的 `/help` 也不會列出。

## 指令

`<>` 為必填，`[]` 為選填。後端與 proxy 的功能相同，只是 proxy 的指令多了 `v` 前綴。

### 選擇語言

| 後端 | proxy | 權限 | 用途 |
|---|---|---|---|
| `/lang` | `/vlang` | `essentialsi18n.lang` | 查看自己目前的語言與可用語言。客戶端語言沒有文本時，會說明改用哪個語言 |
| `/lang <語言>` | `/vlang <語言>` | `essentialsi18n.lang` | 選擇自己的語言，只接受目前有文本的語言。只限玩家 |
| `/lang auto` | `/vlang auto` | `essentialsi18n.lang` | 清除選擇，改回使用客戶端語言。只限玩家 |

### 管理文本

| 後端 | proxy | 權限 | 用途 |
|---|---|---|---|
| `/i18n get <namespace> <key> <語言>` | `/vi18n get …` | `essentialsi18n.admin` | 查看該語言的文本。該語言沒有文本時不會改用預設語言 |
| `/i18n set <namespace> <key> <語言> <文本>` | `/vi18n set …` | `essentialsi18n.admin` | 覆寫文本（MiniMessage 格式，可包含空白），在這台伺服器立即生效 |
| `/i18n reset <namespace> <key> <語言>` | `/vi18n reset …` | `essentialsi18n.admin` | 移除覆寫，恢復插件預設的文本 |
| `/i18n reload` | `/vi18n reload` | `essentialsi18n.admin` | 從資料庫重新載入所有文本與玩家語言 |

- 用 `set`、`reset` 修改後，共用資料庫的**其他伺服器不會自動更新**，要在那些伺服器各執行一次 `reload`。
- 玩家選擇的語言會在下次登入 proxy 或進入後端時自動套用，不需要 `reload`。

### 參數格式

| 參數 | 格式 | 例子 |
|---|---|---|
| `<語言>` | 語言代碼，不分大小寫，`-` 與 `_` 皆可 | `zh_tw`、`en-US` |
| `<namespace>` | 小寫英數與 `_` `.` `-`，最多 64 字元。由各插件決定，本插件自己的訊息是 `essentialsi18n` | `essentialsi18n` |
| `<key>` | 英數與 `_` `.` `-`，最多 191 字元，**區分大小寫** | `lang.set` |

例如修改本插件「語言已設定」的繁體中文訊息，`{0}` 會換成語言代碼：

```
/i18n set essentialsi18n lang.set zh_tw <green>已切換為 <white>{0}</white>
```

## 權限

| 權限 | 檢查位置 | 預設 | 用途 |
|---|---|---|---|
| `essentialsi18n.lang` | proxy、後端 | 無（需授權） | 使用 `/lang`、`/vlang`，只能改自己的語言 |
| `essentialsi18n.admin` | proxy、後端 | 無（需授權） | 使用 `/i18n`、`/vi18n`，可以修改**所有插件**透過 EssentialsI18N 顯示的文本。不包含 `essentialsi18n.lang` |
| `essentialsi18n.*` | proxy、後端 | 無（需授權） | 以上全部權限 |

## 授權範例

以下假設 proxy 與後端的 LuckPerms 共用資料庫，所以只在 proxy 執行。沒有共用時，要在後端用 `lp` 再執行一次。

**讓所有玩家都能選擇語言**

```
lpv group default permission set essentialsi18n.lang true
```

**讓管理員可以修改文本**（群組要先建立，例如 `lpv creategroup admin`）

```
lpv group admin permission set essentialsi18n.admin true
```

**只給單一玩家**

```
lpv user <玩家> permission set essentialsi18n.lang true
```

## 範例插件

I18NTest-Json、I18NTest-Enum、I18NTest-Replace 是給插件開發者參考的範例，只能裝在後端，不隨正式版發佈，**正式伺服器不需要安裝**。說明見 [I18N-API.md](I18N-API.md)。

三個插件的功能相同，下表的 `<寫法>` 是 `json`、`enum` 或 `replace`，例如 `/json-kill` 的權限是 `i18ntest.json.kill`。

| 指令 | 權限 | 用途 |
|---|---|---|
| `/<寫法>-kill <玩家>` | `i18ntest.<寫法>.kill` | 殺死指定的玩家，並以每位玩家的語言公告 |
| `/<寫法>-heal [玩家]` | `i18ntest.<寫法>.heal` | 治療自己或**其他玩家**。從 console 使用時必須指定玩家 |
| `/<寫法>-ping [玩家]` | `i18ntest.<寫法>.ping` | 查看自己或其他玩家的延遲。從 console 使用時必須指定玩家 |
| `/<寫法>-menu` | `i18ntest.<寫法>.menu` | 開啟範例選單。只限玩家 |
| 以上全部 | `i18ntest.<寫法>` | 該範例插件的全部權限 |

package com.sparxilium.i18ntest.servermenu;

import com.sparxilium.essentialsi18n.api.Messages;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;

/**
 * enum 範例：伺服器選單用到的所有文本 key。語言檔 {@code lang/servermenu/*.yml}，參數用位置 {@code {0}}。
 * 程式裡寫 {@code Msg.MENU_TITLE}，打錯字會編譯失敗；{@link #init(Messages)} 會在啟動時檢查每個 key 都有文本。
 */
public enum Msg {
    // 選單標題與按鈕（名稱＋說明）
    MENU_TITLE("menu.title"),
    SPAWN_NAME("menu.spawn.name"),
    SPAWN_LORE("menu.spawn.lore"),
    HEAL_NAME("menu.heal.name"),
    HEAL_LORE("menu.heal.lore"),
    LANGUAGE_NAME("menu.language.name"),
    LANGUAGE_LORE("menu.language.lore"),   // {0} = 目前語言
    CLOSE_NAME("menu.close.name"),
    CLOSE_LORE("menu.close.lore"),
    // 點按鈕後的回饋
    TELEPORTED("feedback.teleported"),
    HEALED("feedback.healed"),
    YOUR_LANGUAGE("feedback.language"),    // {0} = 目前語言
    PLAYERS_ONLY("feedback.players-only");

    // 所有常數共用同一個 Messages。volatile：init 在主執行緒設定，Folia 的區域執行緒也要讀得到
    private static volatile Messages messages;
    private final String key;

    Msg(String key) {
        this.key = key;
    }

    /** onEnable 呼叫一次：預設語言缺任何一個 key 就拋出例外，插件啟用失敗（開服時就會發現）。 */
    public static void init(Messages m) {
        String def = m.i18n().defaultLocale();
        for (Msg msg : values()) {
            if (m.raw(def, msg.key).isEmpty()) {
                throw new IllegalStateException("Missing default text: " + m.namespace() + ":" + msg.key);
            }
        }
        messages = m;
    }

    /** 對方實際使用的語言代碼（/lang 自選 → 客戶端語言 → 伺服器預設），例如 zh_tw。 */
    public static String localeOf(Audience who) {
        return messages.i18n().localeOf(who);
    }

    /** 以 {@code to} 的語言送出。參數依序代入 {0}、{1}…，個數與型別不受編譯器檢查。 */
    public void send(Audience to, Object... args) {
        messages.send(to, key, args);
    }

    /** 只產生 Component、不送出：選單標題、物品名稱都用這個。 */
    public Component component(Audience to, Object... args) {
        return messages.component(to, key, args);
    }
}

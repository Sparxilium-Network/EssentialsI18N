package com.sparxilium.i18ntest.enumstyle;

import com.sparxilium.essentialsi18n.api.Messages;
// Audience：可以收訊息的對象（玩家、console、整個伺服器…）
import net.kyori.adventure.audience.Audience;
// Component：Adventure 的「帶格式文字」，例如放進物品名稱、標題
import net.kyori.adventure.text.Component;

/**
 * 方案 B：用 enum 列出插件所有的 key。打錯字會編譯失敗，IDE 可以補全、找出所有使用處。
 * {@link #init(Messages)} 會檢查每個 key 在預設語言都有文本，語言檔漏寫時啟動就失敗。
 */
public enum Msg {
    // 每個 enum 常數對應語言檔裡的一個 key。程式裡寫 Msg.HELLO，打成 Msg.HELO 會直接編譯失敗；
    // 若直接寫字串 "helo"，要到執行時才會發現（畫面上顯示 i18ntest:helo）。
    HELLO("hello"),
    KILL("kill"),
    MENU_TITLE("menu.title"),
    MENU_FOOTER("menu.footer");

    // 所有常數共用同一個 Messages。volatile：init 在主執行緒設定，指令可能在 Folia 的區域執行緒讀取，
    // volatile 保證其他執行緒看得到最新的值。
    private static volatile Messages messages;
    // 這個常數對應的 key，例如 "menu.title"
    private final String key;

    // enum 的建構子：上面 HELLO("hello") 會呼叫它，把 "hello" 存進 key
    Msg(String key) {
        this.key = key;
    }

    // onEnable 呼叫一次
    public static void init(Messages m) {
        // 伺服器預設語言（config.yml 的 default-locale），缺翻譯時都會回退到這個語言，所以它必須齊全
        String def = m.i18n().defaultLocale();
        // values()：enum 的所有常數
        for (Msg msg : values()) {
            // raw：取未代入參數的原始文本；Optional 為空表示預設語言沒有這個 key
            if (m.raw(def, msg.key).isEmpty()) {
                // 啟動時就失敗，比玩家看到 i18ntest:xxx 才發現好
                throw new IllegalStateException("Missing default text: " + m.namespace() + ":" + msg.key);
            }
        }
        // 檢查通過才設定，之後 send/component 才能用
        messages = m;
    }

    // 用法：Msg.HELLO.send(sender, Arg.of("player", name))
    // Object... args：參數個數、名稱與型別都不受檢查（這是方案 B 的限制，方案 F 會檢查）
    public void send(Audience to, Object... args) {
        // 轉給方案 A 的 Messages.send，自動依 to 的語言送出
        messages.send(to, key, args);
    }

    // 只產生 Component、不送出：例如要放進物品名稱或 GUI 標題時用
    public Component component(Audience to, Object... args) {
        return messages.component(to, key, args);
    }
}

package com.sparxilium.i18ntest.enumstyle;

import com.sparxilium.essentialsi18n.api.Messages;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;

/**
 * 方案 B：用 enum 列出插件所有的 key。打錯字會編譯失敗，IDE 可以補全、找出所有使用處。
 * {@link #init(Messages)} 會檢查每個 key 在預設語言都有文本，語言檔漏寫時啟動就失敗。
 */
public enum Msg {
    WELCOME("welcome"),
    ECHO("echo"),
    BROADCAST("broadcast"),
    MENU_TITLE("menu.title"),
    MENU_FOOTER("menu.footer");

    private static volatile Messages messages;
    private final String key;

    Msg(String key) {
        this.key = key;
    }

    public static void init(Messages m) {
        String def = m.i18n().defaultLocale();
        for (Msg msg : values()) {
            if (m.raw(def, msg.key).isEmpty()) {
                throw new IllegalStateException("Missing default text: " + m.namespace() + ":" + msg.key);
            }
        }
        messages = m;
    }

    public void send(Audience to, Object... args) {
        messages.send(to, key, args);
    }

    public Component component(Audience to, Object... args) {
        return messages.component(to, key, args);
    }
}

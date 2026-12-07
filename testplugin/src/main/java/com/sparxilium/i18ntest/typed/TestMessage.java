package com.sparxilium.i18ntest.typed;

import static com.sparxilium.i18ntest.typed.TypedTexts.args0;
import static com.sparxilium.i18ntest.typed.TypedTexts.args1;
import static com.sparxilium.i18ntest.typed.TypedTexts.args2;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;

/**
 * 方案 F（參考 LuckPerms 的 {@code Message.java}）：每則訊息是一個帶型別的常數，
 * 參數個數與型別由編譯器檢查，不用反射。文本仍放在語言檔，這裡只宣告 key 與參數型別。
 *
 * <pre>{@code
 * TestMessage.MENU_FOOTER.send(sender, 1, 3);     // 參數必須是 (Integer, Integer)
 * TestMessage.WELCOME.send(sender, "Steve");      // 傳錯型別或個數會編譯失敗
 * }</pre>
 */
public interface TestMessage {
    Args1<String> WELCOME = args1("welcome");
    Args1<String> ECHO = args1("echo");
    Args1<String> BROADCAST = args1("broadcast");
    Args0 MENU_TITLE = args0("menu.title");
    Args2<Integer, Integer> MENU_FOOTER = args2("menu.footer");

    /** 也可以像 LuckPerms 一樣在程式裡組合多則訊息：標題與頁尾合成一個 Component。 */
    Args2<Integer, Integer> MENU = (to, page, total) -> Component.join(JoinConfiguration.newlines(),
        MENU_TITLE.build(to),
        MENU_FOOTER.build(to, page, total));
}

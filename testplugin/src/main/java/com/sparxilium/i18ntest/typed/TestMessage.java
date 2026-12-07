package com.sparxilium.i18ntest.typed;

// import static：直接寫 args1(...)，不用寫 TypedTexts.args1(...)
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
 * TestMessage.HELLO.send(sender, "Steve");   // 參數必須是 String
 * TestMessage.MENU.send(sender, 1, 3);       // 參數必須是 (Integer, Integer)，傳錯型別或個數會編譯失敗
 * }</pre>
 */
// 介面裡的欄位自動是 public static final，所以這裡每一行都是一個常數
public interface TestMessage {
    // 語言檔 hello: "Hello world, {0}!"，有一個字串參數 → Args1<String>
    Args1<String> HELLO = args1("hello");
    // menu.title 沒有參數 → Args0
    Args0 MENU_TITLE = args0("menu.title");
    // menu.footer: "Page {0} of {1}"，兩個整數參數 → Args2<Integer, Integer>
    Args2<Integer, Integer> MENU_FOOTER = args2("menu.footer");

    /** 也可以像 LuckPerms 一樣在程式裡組合多則訊息：標題與頁尾合成一個 Component。 */
    // 這個常數沒有對應語言檔的 key，而是直接寫 lambda 實作 Args2.build：
    // 用收件人的語言分別產生標題與頁尾，再以換行接成一則訊息（玩家收到一則兩行的訊息）
    Args2<Integer, Integer> MENU = (to, page, total) -> Component.join(JoinConfiguration.newlines(),
        MENU_TITLE.build(to),
        MENU_FOOTER.build(to, page, total));
}

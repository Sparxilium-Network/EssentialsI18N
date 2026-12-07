package com.sparxilium.i18ntest.iface;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;

/**
 * 方案 D：每則訊息是一個方法，參數個數與型別由編譯器檢查。
 * 第一個參數是收件人，其餘依序代入 {0}、{1}…；回傳 void 就送出，回傳 Component 就只產生。
 */
public interface TestMessages {
    @Key("welcome")
    void welcome(Audience to, String playerName);

    @Key("echo")
    void echo(Audience to, String text);

    @Key("broadcast")
    void broadcast(Audience to, String senderName);

    @Key("menu.title")
    Component menuTitle(Audience to);

    @Key("menu.footer")
    void menuFooter(Audience to, int page, int total);
}

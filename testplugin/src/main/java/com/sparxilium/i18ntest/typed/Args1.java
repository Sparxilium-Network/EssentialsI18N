package com.sparxilium.i18ntest.typed;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;

/** 一個參數的訊息，參數型別由泛型 {@code A0} 指定，編譯器會檢查。 */
// <A0>：泛型。宣告成 Args1<String> 時，A0 就是 String，send(to, 123) 會編譯失敗
@FunctionalInterface
public interface Args1<A0> {
    // arg0 會代入文本裡的具名參數（名稱在 TypedMessage 宣告，例如 {player}）
    Component build(Audience to, A0 arg0);

    // 與 Args0.send 相同：群組拆開、各自語言
    default void send(Audience to, A0 arg0) {
        to.forEachAudience(member -> member.sendMessage(build(member, arg0)));
    }
}

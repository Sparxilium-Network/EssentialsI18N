package com.sparxilium.i18ntest.typed;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;

/** 一個參數的訊息，參數型別由泛型 {@code A0} 指定，編譯器會檢查。 */
@FunctionalInterface
public interface Args1<A0> {
    Component build(Audience to, A0 arg0);

    default void send(Audience to, A0 arg0) {
        to.forEachAudience(member -> member.sendMessage(build(member, arg0)));
    }
}

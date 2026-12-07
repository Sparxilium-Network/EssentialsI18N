package com.sparxilium.i18ntest.typed;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;

/** 兩個參數的訊息。需要更多參數時照樣加 Args3、Args4…（LuckPerms 做到 Args6）。 */
@FunctionalInterface
public interface Args2<A0, A1> {
    Component build(Audience to, A0 arg0, A1 arg1);

    default void send(Audience to, A0 arg0, A1 arg1) {
        to.forEachAudience(member -> member.sendMessage(build(member, arg0, arg1)));
    }
}

package com.sparxilium.i18ntest.typed;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;

/** 沒有參數的訊息。參考 LuckPerms 的 {@code Message.Args0}，但多傳收件人，因為語言依收件人決定。 */
@FunctionalInterface
public interface Args0 {
    Component build(Audience to);

    /** 群組會拆開，每個成員收到自己語言的版本。 */
    default void send(Audience to) {
        to.forEachAudience(member -> member.sendMessage(build(member)));
    }
}

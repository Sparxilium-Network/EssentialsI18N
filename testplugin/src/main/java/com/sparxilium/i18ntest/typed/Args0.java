package com.sparxilium.i18ntest.typed;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;

/** 沒有參數的訊息。參考 LuckPerms 的 {@code Message.Args0}，但多傳收件人，因為語言依收件人決定。 */
// @FunctionalInterface：只有一個抽象方法（build），所以可以用 lambda 實作，例如 to -> ...
@FunctionalInterface
public interface Args0 {
    // 依收件人 to 的語言產生 Component（不送出）
    Component build(Audience to);

    /** 群組會拆開，每個成員收到自己語言的版本。 */
    default void send(Audience to) {
        // forEachAudience：to 是單一玩家時只執行一次；是整個伺服器（群組）時對每個成員各執行一次，
        // 所以每個人都用自己的語言 build，再送給自己
        to.forEachAudience(member -> member.sendMessage(build(member)));
    }
}

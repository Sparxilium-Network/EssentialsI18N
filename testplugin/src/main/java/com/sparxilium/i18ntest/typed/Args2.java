package com.sparxilium.i18ntest.typed;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;

/** 兩個參數的訊息。需要更多參數時照樣加 Args3、Args4…（LuckPerms 做到 Args6）。 */
// Args2<Integer, Integer>：兩個參數都必須是整數，少傳、多傳或傳錯型別都會編譯失敗
@FunctionalInterface
public interface Args2<A0, A1> {
    // arg0、arg1 依 TypedMessage 宣告的名稱代入，例如 {page}、{total}
    Component build(Audience to, A0 arg0, A1 arg1);

    default void send(Audience to, A0 arg0, A1 arg1) {
        to.forEachAudience(member -> member.sendMessage(build(member, arg0, arg1)));
    }
}

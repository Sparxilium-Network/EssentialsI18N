package com.sparxilium.i18ntest.enums;

import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;

/**
 * Game logic shared by several commands.
 * <br>多個指令共用的遊戲邏輯。
 */
final class Actions {
    private Actions() {
    }

    /**
     * Restores health, hunger and saturation and puts out fire. Folia: call on the player's region thread.
     * <br>補滿血量、飽食度與飽和度並滅火。Folia：要在該玩家所在區域的執行緒呼叫。
     *
     * @param player who gets healed / 被治療的玩家
     */
    static void heal(Player player) {
        var maxHealth = player.getAttribute(Attribute.MAX_HEALTH);
        player.setHealth(maxHealth != null ? maxHealth.getValue() : 20);
        player.setFoodLevel(20);
        player.setSaturation(20);
        player.setFireTicks(0);
    }

    /**
     * Picks the text for a latency; used by /enum-ping and the menu's ping button. Returning a constant instead of a
     * string means a wrong choice cannot compile.
     * <br>依延遲挑文本；/enum-ping 與選單的延遲按鈕共用。回傳常數而不是字串，選錯就編譯不過。
     *
     * @param ping latency in milliseconds / 延遲（毫秒）
     * @return {@link Msg#PING_GOOD}, {@link Msg#PING_OK} or {@link Msg#PING_BAD} / 三者之一
     */
    static Msg pingText(int ping) {
        return ping < 80 ? Msg.PING_GOOD : ping < 200 ? Msg.PING_OK : Msg.PING_BAD;
    }
}

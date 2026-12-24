package com.sparxilium.i18ntest.replace;

import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;

/**
 * Game logic shared by several commands (no texts here).
 * <br>多個指令共用的遊戲邏輯（這裡沒有文本）。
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
     * Picks the text key for a latency; used by /replace-ping and the menu's ping button.
     * <br>依延遲挑文本 key；/replace-ping 與選單的延遲按鈕共用。
     *
     * @param ping latency in milliseconds / 延遲（毫秒）
     * @return {@code "ping.good"}, {@code "ping.ok"} or {@code "ping.bad"} / 三者之一
     */
    static String pingKey(int ping) {
        return ping < 80 ? "ping.good" : ping < 200 ? "ping.ok" : "ping.bad";
    }
}

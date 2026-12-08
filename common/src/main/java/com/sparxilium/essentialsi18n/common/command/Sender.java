package com.sparxilium.essentialsi18n.common.command;

import java.util.UUID;
import net.kyori.adventure.text.Component;

/**
 * A platform-independent command sender; Paper and Velocity each wrap their own sender as this.
 * <br>平台無關的指令執行者；Paper 與 Velocity 各自把自己的 sender 包成這個介面。
 */
public interface Sender {
    /**
     * The player's UUID.
     * <br>玩家的 UUID。
     *
     * @return the UUID, or null for the console / UUID；console 為 null
     */
    UUID uniqueId();

    /**
     * Sends a message to this sender.
     * <br>送訊息給這個執行者。
     *
     * @param message the message / 訊息
     */
    void sendMessage(Component message);
}

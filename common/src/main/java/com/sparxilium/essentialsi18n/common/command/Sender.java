package com.sparxilium.essentialsi18n.common.command;

import java.util.UUID;
import net.kyori.adventure.text.Component;

/** 平台無關的指令執行者。 */
public interface Sender {
    /** 玩家的 UUID；console 為 null。 */
    UUID uniqueId();

    void sendMessage(Component message);
}

package com.sparxilium.i18ntest.replace;

import io.papermc.paper.command.brigadier.CommandSourceStack;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.command.RemoteConsoleCommandSender;

/**
 * Every permission of this plugin, and the check used by all commands.
 * <br>本插件的所有權限，以及所有指令共用的檢查。
 *
 * <p>All permissions are {@code default: false} in paper-plugin.yml (not even OPs have them).
 * <br>paper-plugin.yml 裡所有權限都是 {@code default: false}（OP 也沒有）。</p>
 */
final class Permissions {
    /** /replace-kill */
    static final String KILL = "i18ntest.replace.kill";
    /** /replace-heal */
    static final String HEAL = "i18ntest.replace.heal";
    /** /replace-ping */
    static final String PING = "i18ntest.replace.ping";
    /** /replace-menu */
    static final String MENU = "i18ntest.replace.menu";

    private Permissions() {
    }

    /**
     * The console and RCON are always allowed; everyone else (players, command blocks) needs the permission.
     * Bukkit treats the console and RCON only as OPs, so they would never get a {@code default: false} permission.
     * <br>console 與 RCON 一律放行；其他（玩家、指令方塊）都要有權限。
     * Bukkit 只把 console 與 RCON 當成 OP，所以拿不到 {@code default: false} 的權限。
     *
     * @param src        who runs the command / 執行指令的來源
     * @param permission the permission needed / 需要的權限
     * @return whether the command may be used / 是否可以使用
     */
    static boolean allowed(CommandSourceStack src, String permission) {
        CommandSender sender = src.getSender();
        return sender instanceof ConsoleCommandSender || sender instanceof RemoteConsoleCommandSender
            || sender.hasPermission(permission);
    }
}

package com.sparxilium.i18ntest.enumstyle;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.sparxilium.essentialsi18n.api.Arg;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/** /i18nenum — 方案 B 的寫法：{@code Msg.HELLO.send(sender, Arg.of("player", name))}。 */
public final class EnumStyleCommand {
    // 只有靜態方法的工具類別：私有建構子避免被 new
    private EnumStyleCommand() {
    }

    // 回傳指令樹，由 I18nTestPlugin 在 COMMANDS 事件裡註冊
    public static LiteralCommandNode<CommandSourceStack> create() {
        return Commands.literal("i18nenum")
            // 與 /i18ntest 共用同一個權限
            .requires(src -> src.getSender().hasPermission("i18ntest.use"))
            // /i18nenum
            .executes(ctx -> {
                var sender = ctx.getSource().getSender();
                // 與方案 A 的 msg.send(sender, "hello", Arg.of(...)) 結果完全相同，只是 key 改用 enum 常數
                Msg.HELLO.send(sender, Arg.of("player", sender.getName()));
                return Command.SINGLE_SUCCESS;
            })
            // /i18nenum menu
            .then(Commands.literal("menu").executes(ctx -> {
                var sender = ctx.getSource().getSender();
                // 沒有參數的訊息
                Msg.MENU_TITLE.send(sender);
                // 兩個具名參數；但寫成 Msg.MENU_FOOTER.send(sender) 少傳參數、或把 "page" 打成 "pgae" 也能編譯，
                // 執行時畫面會原樣顯示 {page}（沒傳入的具名參數不會被代入）
                Msg.MENU_FOOTER.send(sender, Arg.of("page", 1), Arg.of("total", 3));
                return Command.SINGLE_SUCCESS;
            }))
            // /i18nenum kill <victim>：先轉換、再送出
            .then(Commands.literal("kill")
                .then(Commands.argument("victim", StringArgumentType.word()).executes(ctx -> {
                    String killer = ctx.getSource().getSender().getName();
                    String victim = StringArgumentType.getString(ctx, "victim");
                    for (Player viewer : Bukkit.getOnlinePlayers()) {
                        // ① 轉換：component() 只產生訊息、不送出
                        Component line = Msg.KILL.component(viewer, Arg.of("killer", killer), Arg.of("victim", victim));
                        // ② 送出
                        viewer.sendMessage(line);
                    }
                    return Command.SINGLE_SUCCESS;
                })))
            .build();
    }
}

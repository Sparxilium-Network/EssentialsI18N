package com.sparxilium.i18ntest.typed;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/** /i18ntyped — 方案 F（LuckPerms 風格）：{@code TestMessage.HELLO.send(sender, name)}。 */
public final class TypedStyleCommand {
    private TypedStyleCommand() {
    }

    public static LiteralCommandNode<CommandSourceStack> create() {
        return Commands.literal("i18ntyped")
            .requires(src -> src.getSender().hasPermission("i18ntest.use"))
            // /i18ntyped
            .executes(ctx -> {
                var sender = ctx.getSource().getSender();
                // HELLO 是 Args1<String>：只能傳一個 String。寫成 HELLO.send(sender) 或 HELLO.send(sender, 1) 都會編譯失敗
                TestMessage.HELLO.send(sender, sender.getName());
                return Command.SINGLE_SUCCESS;
            })
            // /i18ntyped menu
            .then(Commands.literal("menu").executes(ctx -> {
                // MENU 是組合訊息：玩家收到「一則」兩行的訊息（方案 A、B 是分成兩則送出）
                TestMessage.MENU.send(ctx.getSource().getSender(), 1, 3);
                return Command.SINGLE_SUCCESS;
            }))
            // /i18ntyped kill <victim>：先轉換、再送出
            .then(Commands.literal("kill")
                .then(Commands.argument("victim", StringArgumentType.word()).executes(ctx -> {
                    String killer = ctx.getSource().getSender().getName();
                    String victim = StringArgumentType.getString(ctx, "victim");
                    for (Player viewer : Bukkit.getOnlinePlayers()) {
                        // ① 轉換：build() 只產生訊息、不送出。KILL 是 Args2<String, String>，
                        //    只要傳值，名稱 killer、victim 已在 TestMessage 宣告，打不錯
                        Component line = TestMessage.KILL.build(viewer, killer, victim);
                        // ② 送出
                        viewer.sendMessage(line);
                    }
                    return Command.SINGLE_SUCCESS;
                })))
            .build();
    }
}

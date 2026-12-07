package com.sparxilium.i18ntest.typed;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;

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
            .build();
    }
}

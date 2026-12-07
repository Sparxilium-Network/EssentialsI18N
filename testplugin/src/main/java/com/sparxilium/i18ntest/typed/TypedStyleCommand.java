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
            .executes(ctx -> {
                var sender = ctx.getSource().getSender();
                TestMessage.HELLO.send(sender, sender.getName());
                return Command.SINGLE_SUCCESS;
            })
            .then(Commands.literal("menu").executes(ctx -> {
                TestMessage.MENU.send(ctx.getSource().getSender(), 1, 3);
                return Command.SINGLE_SUCCESS;
            }))
            .build();
    }
}

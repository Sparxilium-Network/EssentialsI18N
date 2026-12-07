package com.sparxilium.i18ntest.typed;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import org.bukkit.Server;

/** /i18ntyped — 方案 F（LuckPerms 風格）：{@code TestMessage.MENU_FOOTER.send(sender, 1, 3)}。 */
public final class TypedStyleCommand {
    private TypedStyleCommand() {
    }

    public static LiteralCommandNode<CommandSourceStack> create(Server server) {
        return Commands.literal("i18ntyped")
            .requires(src -> src.getSender().hasPermission("i18ntest.use"))
            .executes(ctx -> {
                var sender = ctx.getSource().getSender();
                TestMessage.WELCOME.send(sender, sender.getName());
                return Command.SINGLE_SUCCESS;
            })
            .then(Commands.literal("menu").executes(ctx -> {
                TestMessage.MENU.send(ctx.getSource().getSender(), 1, 3);
                return Command.SINGLE_SUCCESS;
            }))
            .then(Commands.literal("echo")
                .then(Commands.argument("text", StringArgumentType.greedyString()).executes(ctx -> {
                    TestMessage.ECHO.send(ctx.getSource().getSender(), StringArgumentType.getString(ctx, "text"));
                    return Command.SINGLE_SUCCESS;
                })))
            .then(Commands.literal("broadcast").executes(ctx -> {
                TestMessage.BROADCAST.send(server, ctx.getSource().getSender().getName());
                return Command.SINGLE_SUCCESS;
            }))
            .build();
    }
}

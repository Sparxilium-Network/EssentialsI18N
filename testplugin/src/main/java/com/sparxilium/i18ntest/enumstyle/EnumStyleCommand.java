package com.sparxilium.i18ntest.enumstyle;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import org.bukkit.Server;

/** /i18nenum — 方案 B 的寫法：{@code Msg.WELCOME.send(sender, name)}。 */
public final class EnumStyleCommand {
    private EnumStyleCommand() {
    }

    public static LiteralCommandNode<CommandSourceStack> create(Server server) {
        return Commands.literal("i18nenum")
            .requires(src -> src.getSender().hasPermission("i18ntest.use"))
            .executes(ctx -> {
                var sender = ctx.getSource().getSender();
                Msg.WELCOME.send(sender, sender.getName());
                return Command.SINGLE_SUCCESS;
            })
            .then(Commands.literal("menu").executes(ctx -> {
                var sender = ctx.getSource().getSender();
                Msg.MENU_TITLE.send(sender);
                Msg.MENU_FOOTER.send(sender, 1, 3);
                return Command.SINGLE_SUCCESS;
            }))
            .then(Commands.literal("echo")
                .then(Commands.argument("text", StringArgumentType.greedyString()).executes(ctx -> {
                    Msg.ECHO.send(ctx.getSource().getSender(), StringArgumentType.getString(ctx, "text"));
                    return Command.SINGLE_SUCCESS;
                })))
            .then(Commands.literal("broadcast").executes(ctx -> {
                Msg.BROADCAST.send(server, ctx.getSource().getSender().getName());
                return Command.SINGLE_SUCCESS;
            }))
            .build();
    }
}

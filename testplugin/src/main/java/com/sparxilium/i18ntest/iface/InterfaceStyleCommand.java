package com.sparxilium.i18ntest.iface;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import org.bukkit.Server;

/** /i18ninterface — 方案 D 的寫法：{@code m.menuFooter(sender, 1, 3)}。 */
public final class InterfaceStyleCommand {
    private InterfaceStyleCommand() {
    }

    public static LiteralCommandNode<CommandSourceStack> create(TestMessages m, Server server) {
        return Commands.literal("i18ninterface")
            .requires(src -> src.getSender().hasPermission("i18ntest.use"))
            .executes(ctx -> {
                var sender = ctx.getSource().getSender();
                m.welcome(sender, sender.getName());
                return Command.SINGLE_SUCCESS;
            })
            .then(Commands.literal("menu").executes(ctx -> {
                var sender = ctx.getSource().getSender();
                sender.sendMessage(m.menuTitle(sender));
                m.menuFooter(sender, 1, 3);
                return Command.SINGLE_SUCCESS;
            }))
            .then(Commands.literal("echo")
                .then(Commands.argument("text", StringArgumentType.greedyString()).executes(ctx -> {
                    m.echo(ctx.getSource().getSender(), StringArgumentType.getString(ctx, "text"));
                    return Command.SINGLE_SUCCESS;
                })))
            .then(Commands.literal("broadcast").executes(ctx -> {
                m.broadcast(server, ctx.getSource().getSender().getName());
                return Command.SINGLE_SUCCESS;
            }))
            .build();
    }
}

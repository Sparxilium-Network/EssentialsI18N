package com.sparxilium.i18ntest.fluent;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.sparxilium.essentialsi18n.api.Messages;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import org.bukkit.Server;

/** /i18nfluent — 方案 C 的寫法：{@code Message.of(msg, "welcome").arg(name).sendTo(sender)}。 */
public final class FluentStyleCommand {
    private FluentStyleCommand() {
    }

    public static LiteralCommandNode<CommandSourceStack> create(Messages msg, Server server) {
        return Commands.literal("i18nfluent")
            .requires(src -> src.getSender().hasPermission("i18ntest.use"))
            .executes(ctx -> {
                var sender = ctx.getSource().getSender();
                Message.of(msg, "welcome").arg(sender.getName()).sendTo(sender);
                return Command.SINGLE_SUCCESS;
            })
            .then(Commands.literal("menu").executes(ctx -> {
                var sender = ctx.getSource().getSender();
                Message.of(msg, "menu.title").sendTo(sender);
                Message.of(msg, "menu.footer").arg(1).arg(3).sendTo(sender);
                return Command.SINGLE_SUCCESS;
            }))
            .then(Commands.literal("echo")
                .then(Commands.argument("text", StringArgumentType.greedyString()).executes(ctx -> {
                    Message.of(msg, "echo").arg(StringArgumentType.getString(ctx, "text"))
                        .sendTo(ctx.getSource().getSender());
                    return Command.SINGLE_SUCCESS;
                })))
            .then(Commands.literal("broadcast").executes(ctx -> {
                Message.of(msg, "broadcast").arg(ctx.getSource().getSender().getName()).sendTo(server);
                return Command.SINGLE_SUCCESS;
            }))
            .build();
    }
}

package com.sparxilium.i18ntest.enums;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import io.papermc.paper.command.brigadier.argument.resolvers.selector.PlayerSelectorArgumentResolver;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * {@code /enum-ping [player]}: shows latency; the text (colour and wording) depends on how high it is.
 * <br>{@code /enum-ping [玩家]}：顯示延遲；依高低選用不同的文本（顏色與說明）。
 */
final class PingCommand {
    /**
     * Creates the command. / 建立指令。
     */
    PingCommand() {
    }

    /**
     * Builds the {@code /enum-ping [player]} command.
     * <br>建立 {@code /enum-ping [player]} 指令。
     *
     * @return the command node / 指令節點
     */
    LiteralCommandNode<CommandSourceStack> command() {
        return Commands.literal("enum-ping")
            .requires(src -> Permissions.allowed(src, Permissions.PING))
            .executes(ctx -> {
                CommandSender sender = ctx.getSource().getSender();
                if (!(sender instanceof Player self)) {
                    Msg.NAME_A_PLAYER.send(sender, "/enum-ping <player>");
                    return 0;
                }
                show(sender, self);
                return Command.SINGLE_SUCCESS;
            })
            .then(Commands.argument("target", ArgumentTypes.player()).executes(ctx -> {
                Player target = ctx.getArgument("target", PlayerSelectorArgumentResolver.class)
                    .resolve(ctx.getSource()).getFirst();
                show(ctx.getSource().getSender(), target);
                return Command.SINGLE_SUCCESS;
            }))
            .build();
    }

    /**
     * Shows the target's latency to the viewer, in the viewer's language.
     * <br>用查看者的語言，顯示目標玩家的延遲。
     *
     * @param viewer who asked / 查詢的人
     * @param target whose latency / 要查的玩家
     */
    private void show(CommandSender viewer, Player target) {
        int ping = target.getPing();
        // {0} = player, {1} = ping (ms)
        // {0} = 玩家、{1} = 延遲（毫秒）
        Actions.pingText(ping).send(viewer, target.getName(), ping);
    }
}

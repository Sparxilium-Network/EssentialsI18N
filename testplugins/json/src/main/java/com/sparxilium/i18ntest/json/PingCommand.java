package com.sparxilium.i18ntest.json;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.sparxilium.essentialsi18n.api.Arg;
import com.sparxilium.essentialsi18n.api.Messages;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import io.papermc.paper.command.brigadier.argument.resolvers.selector.PlayerSelectorArgumentResolver;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * {@code /json-ping [player]}: shows latency; the key (colour and wording) depends on how high it is.
 * <br>{@code /json-ping [玩家]}：顯示延遲；依高低選用不同的 key（顏色與說明）。
 */
final class PingCommand {
    private final Messages msg;

    /**
     * Creates the command. / 建立指令。
     *
     * @param msg the plugin's texts / 本插件的文本
     */
    PingCommand(Messages msg) {
        this.msg = msg;
    }

    /**
     * Builds the {@code /json-ping [player]} command.
     * <br>建立 {@code /json-ping [player]} 指令。
     *
     * @return the command node / 指令節點
     */
    LiteralCommandNode<CommandSourceStack> command() {
        return Commands.literal("json-ping")
            .requires(src -> Permissions.allowed(src, Permissions.PING))
            .executes(ctx -> {
                CommandSender sender = ctx.getSource().getSender();
                if (!(sender instanceof Player self)) {
                    msg.send(sender, "common.name-a-player", Arg.of("usage", "/json-ping <player>"));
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
        // The key is built at runtime ("ping.good" / "ping.ok" / "ping.bad"); a wrong key is not caught by the compiler
        // key 在執行時決定（"ping.good" / "ping.ok" / "ping.bad"）；組錯時編譯器不會發現
        msg.send(viewer, Actions.pingKey(ping), Arg.of("player", target.getName()), Arg.of("ping", ping));
    }
}

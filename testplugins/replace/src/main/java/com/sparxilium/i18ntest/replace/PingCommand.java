package com.sparxilium.i18ntest.replace;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import io.papermc.paper.command.brigadier.argument.resolvers.selector.PlayerSelectorArgumentResolver;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * {@code /replace-ping [player]}: shows latency; the key (colour and wording) depends on how high it is.
 * <br>{@code /replace-ping [玩家]}：顯示延遲；依高低選用不同的 key（顏色與說明）。
 */
final class PingCommand {
    private final Texts texts;

    /**
     * Creates the command. / 建立指令。
     *
     * @param texts the plugin's texts / 本插件的文本
     */
    PingCommand(Texts texts) {
        this.texts = texts;
    }

    /**
     * Builds the {@code /replace-ping [player]} command.
     * <br>建立 {@code /replace-ping [player]} 指令。
     *
     * @return the command node / 指令節點
     */
    LiteralCommandNode<CommandSourceStack> command() {
        return Commands.literal("replace-ping")
            .requires(src -> Permissions.allowed(src, Permissions.PING))
            .executes(ctx -> {
                CommandSender sender = ctx.getSource().getSender();
                if (!(sender instanceof Player self)) {
                    sender.sendRichMessage(texts.get(sender, "common.name-a-player")
                        .replace("<usage>", Texts.safe("/replace-ping <player>")));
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
        // "ping.good": "<white><player_1></white><gray>: <green><ping> ms</green> (good)"
        String text = texts.get(viewer, Actions.pingKey(ping))
            .replace("<player_1>", Texts.safe(target.getName()))
            .replace("<ping>", Texts.safe(ping));
        viewer.sendRichMessage(text);
    }
}

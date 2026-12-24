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
import org.bukkit.plugin.Plugin;

/**
 * {@code /json-heal [player]}: heals yourself, or a player; both sides get a message in their own language.
 * <br>{@code /json-heal [玩家]}：治療自己或別人；雙方各自收到自己語言的訊息。
 */
final class HealCommand {
    private final Plugin plugin;
    private final Messages msg;

    /**
     * Creates the command. / 建立指令。
     *
     * @param plugin this plugin, for the scheduler / 本插件，排程用
     * @param msg    the plugin's texts / 本插件的文本
     */
    HealCommand(Plugin plugin, Messages msg) {
        this.plugin = plugin;
        this.msg = msg;
    }

    /**
     * Builds the {@code /json-heal [player]} command.
     * <br>建立 {@code /json-heal [player]} 指令。
     *
     * @return the command node / 指令節點
     */
    LiteralCommandNode<CommandSourceStack> command() {
        return Commands.literal("json-heal")
            .requires(src -> Permissions.allowed(src, Permissions.HEAL))
            // /json-heal: heal yourself
            // /json-heal：治療自己
            .executes(ctx -> {
                CommandSender sender = ctx.getSource().getSender();
                if (!(sender instanceof Player self)) {
                    // Shared text: "common.name-a-player" is also used by /json-ping
                    // 共用文本："common.name-a-player" 也給 /json-ping 用
                    msg.send(sender, "common.name-a-player", Arg.of("usage", "/json-heal <player>"));
                    return 0;
                }
                heal(sender, self);
                return Command.SINGLE_SUCCESS;
            })
            // /json-heal <player>: heal someone else
            // /json-heal <玩家>：治療別人
            .then(Commands.argument("target", ArgumentTypes.player()).executes(ctx -> {
                Player target = ctx.getArgument("target", PlayerSelectorArgumentResolver.class)
                    .resolve(ctx.getSource()).getFirst();
                heal(ctx.getSource().getSender(), target);
                return Command.SINGLE_SUCCESS;
            }))
            .build();
    }

    /**
     * Heals on the target's own scheduler, then tells both sides.
     * <br>交給目標玩家的排程器治療，完成後通知雙方。
     *
     * @param healer who ran the command / 執行指令的人
     * @param target who gets healed / 被治療的玩家
     */
    private void heal(CommandSender healer, Player target) {
        // Folia: change the player only on that player's region thread
        // Folia：修改玩家狀態要在該玩家所在區域的執行緒
        target.getScheduler().run(plugin, task -> {
            // Shared with the menu's heal button
            // 和選單的治療按鈕共用
            Actions.heal(target);
            if (healer == target) {
                // "heal.self": "<green>You have been healed." (the menu's heal button sends the same text)
                // "heal.self"：「已補滿血量與飽食度。」（選單的治療按鈕送同一則）
                msg.send(target, "heal.self");
            } else {
                // The two players may use different languages: each gets their own
                // 兩個人可能用不同語言：各自用自己的語言
                msg.send(healer, "heal.other", Arg.of("player", target.getName()));
                msg.send(target, "heal.by", Arg.of("healer", healer.getName()));
            }
        }, null);
    }
}

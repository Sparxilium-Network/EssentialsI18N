package com.sparxilium.i18ntest.enums;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import io.papermc.paper.command.brigadier.argument.resolvers.selector.PlayerSelectorArgumentResolver;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/**
 * {@code /enum-heal [player]}: heals yourself, or a player; both sides get a message in their own language.
 * <br>{@code /enum-heal [玩家]}：治療自己或別人；雙方各自收到自己語言的訊息。
 */
final class HealCommand {
    private final Plugin plugin;

    /**
     * Creates the command. / 建立指令。
     *
     * @param plugin this plugin, for the scheduler / 本插件，排程用
     */
    HealCommand(Plugin plugin) {
        this.plugin = plugin;
    }

    /**
     * Builds the {@code /enum-heal [player]} command.
     * <br>建立 {@code /enum-heal [player]} 指令。
     *
     * @return the command node / 指令節點
     */
    LiteralCommandNode<CommandSourceStack> command() {
        return Commands.literal("enum-heal")
            .requires(src -> Permissions.allowed(src, Permissions.HEAL))
            // /enum-heal: heal yourself
            // /enum-heal：治療自己
            .executes(ctx -> {
                CommandSender sender = ctx.getSource().getSender();
                if (!(sender instanceof Player self)) {
                    // Shared text, also used by /enum-ping
                    // 共用文本，/enum-ping 也用
                    Msg.NAME_A_PLAYER.send(sender, "/enum-heal <player>");
                    return 0;
                }
                heal(sender, self);
                return Command.SINGLE_SUCCESS;
            })
            // /enum-heal <player>: heal someone else
            // /enum-heal <玩家>：治療別人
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
                Msg.HEAL_SELF.send(target);
            } else {
                // Each side in their own language
                // 雙方各自用自己的語言
                Msg.HEAL_OTHER.send(healer, target.getName());
                Msg.HEAL_BY.send(target, healer.getName());
            }
        }, null);
    }
}

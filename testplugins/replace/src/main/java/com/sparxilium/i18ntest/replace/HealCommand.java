package com.sparxilium.i18ntest.replace;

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
 * {@code /replace-heal [player]}: heals yourself, or a player; both sides get a message in their own language.
 * <br>{@code /replace-heal [玩家]}：治療自己或別人；雙方各自收到自己語言的訊息。
 */
final class HealCommand {
    private final Plugin plugin;
    private final Texts texts;

    /**
     * Creates the command. / 建立指令。
     *
     * @param plugin this plugin, for the scheduler / 本插件，排程用
     * @param texts  the plugin's texts / 本插件的文本
     */
    HealCommand(Plugin plugin, Texts texts) {
        this.plugin = plugin;
        this.texts = texts;
    }

    /**
     * Builds the {@code /replace-heal [player]} command.
     * <br>建立 {@code /replace-heal [player]} 指令。
     *
     * @return the command node / 指令節點
     */
    LiteralCommandNode<CommandSourceStack> command() {
        return Commands.literal("replace-heal")
            .requires(src -> Permissions.allowed(src, Permissions.HEAL))
            // /replace-heal: heal yourself
            // /replace-heal：治療自己
            .executes(ctx -> {
                CommandSender sender = ctx.getSource().getSender();
                if (!(sender instanceof Player self)) {
                    // Shared text, also used by /replace-ping; the usage contains "<player>", which safe() keeps as text
                    // 共用文本，/replace-ping 也用；用法裡的 "<player>" 經過 safe() 才會照字面顯示
                    sender.sendRichMessage(texts.get(sender, "common.name-a-player")
                        .replace("<usage>", Texts.safe("/replace-heal <player>")));
                    return 0;
                }
                heal(sender, self);
                return Command.SINGLE_SUCCESS;
            })
            // /replace-heal <player>: heal someone else
            // /replace-heal <玩家>：治療別人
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
                // No placeholder: send as it is
                // 沒有佔位符：直接送出
                target.sendRichMessage(texts.get(target, "heal.self"));
            } else {
                // Same placeholder name, different person per key: <player_1> is the healed player here...
                // 同一個佔位符名稱在不同 key 代表不同人：這裡 <player_1> 是被治療者……
                healer.sendRichMessage(texts.get(healer, "heal.other")
                    .replace("<player_1>", Texts.safe(target.getName())));
                // ...and the healer here
                // ……這裡是治療者
                target.sendRichMessage(texts.get(target, "heal.by")
                    .replace("<player_1>", Texts.safe(healer.getName())));
            }
        }, null);
    }
}

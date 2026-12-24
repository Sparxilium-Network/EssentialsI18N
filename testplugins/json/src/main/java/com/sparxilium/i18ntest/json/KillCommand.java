package com.sparxilium.i18ntest.json;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.sparxilium.essentialsi18n.api.Arg;
import com.sparxilium.essentialsi18n.api.Messages;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
// player(): exactly one player; accepts names and selectors like @p, @r, with tab completion
// player()：只接受一位玩家，支援名稱與 @p、@r，並有 Tab 補全
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import io.papermc.paper.command.brigadier.argument.resolvers.selector.PlayerSelectorArgumentResolver;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.plugin.Plugin;

/**
 * {@code /json-kill <player>}: kills a player and replaces the death message with an announcement in each
 * viewer's own language.
 * <br>{@code /json-kill <玩家>}：殺死玩家，並把死亡訊息換成每位玩家各自語言的公告。
 */
final class KillCommand implements Listener {
    private final Plugin plugin;
    private final Messages msg;
    // Victim UUID → killer name for kills made by this command (command and death event may be on different Folia threads)
    // 被這個指令殺死的玩家 UUID → 兇手名稱（指令與死亡事件可能在 Folia 的不同執行緒）
    private final Map<UUID, String> pending = new ConcurrentHashMap<>();

    /**
     * Creates the command. / 建立指令。
     *
     * @param plugin this plugin, for the scheduler / 本插件，排程用
     * @param msg    the plugin's texts / 本插件的文本
     */
    KillCommand(Plugin plugin, Messages msg) {
        this.plugin = plugin;
        this.msg = msg;
    }

    /**
     * Builds the {@code /json-kill <player>} command.
     * <br>建立 {@code /json-kill <player>} 指令。
     *
     * @return the command node / 指令節點
     */
    LiteralCommandNode<CommandSourceStack> command() {
        return Commands.literal("json-kill")
            .requires(src -> Permissions.allowed(src, Permissions.KILL))
            .then(Commands.argument("target", ArgumentTypes.player()).executes(ctx -> {
                CommandSender sender = ctx.getSource().getSender();
                Player target = ctx.getArgument("target", PlayerSelectorArgumentResolver.class)
                    .resolve(ctx.getSource()).getFirst();

                // Remember the killer first, so the death event knows who used the command
                // 先記下兇手，死亡事件裡才知道「被誰用指令殺死」
                pending.put(target.getUniqueId(), sender.getName());
                // Folia: change health on the player's own scheduler; the third argument clears the record if they leave first
                // Folia：血量要在玩家自己的排程器修改；第三個參數在玩家先離線時清掉紀錄
                target.getScheduler().run(plugin, task -> target.setHealth(0),
                    () -> pending.remove(target.getUniqueId()));

                // "kill.done": "<gray>You killed <white>{player}</white>."
                msg.send(sender, "kill.done", Arg.of("player", target.getName()));
                return Command.SINGLE_SUCCESS;
            }))
            .build();
    }

    /**
     * Replaces the death message of players killed by this command.
     * <br>把被這個指令殺死的玩家的死亡訊息換掉。
     *
     * @param event the death event / 死亡事件
     */
    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        Player victim = event.getPlayer();
        String killer = pending.remove(victim.getUniqueId());
        if (killer == null) {
            // Not killed by this command: keep the vanilla message
            // 不是這個指令殺的：保留原版訊息
            return;
        }
        event.deathMessage(null);
        // Bukkit.getServer() is an Audience of every player plus the console; send() gives each one their own language
        // Bukkit.getServer() 是所有玩家加 console 的 Audience；send() 讓每個人各自收到自己的語言
        // "kill.broadcast": "<red>{victim}</red> <gray>was struck down by</gray> <gold>{killer}</gold>"
        msg.send(Bukkit.getServer(), "kill.broadcast",
            Arg.of("victim", victim.getName()), Arg.of("killer", killer));
    }
}

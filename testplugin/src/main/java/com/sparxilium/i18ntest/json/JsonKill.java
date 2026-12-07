package com.sparxilium.i18ntest.json;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.tree.LiteralCommandNode;
// Named argument: Arg.of("player", name) fills {player} in the language file
// 具名參數：Arg.of("player", 名稱) 代入語言檔的 {player}
import com.sparxilium.essentialsi18n.api.Arg;
import com.sparxilium.essentialsi18n.api.EssentialsI18NProvider;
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
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.plugin.Plugin;

/**
 * {@code /json-kill <player>} (JSON style): kills a player and replaces the death message with an
 * announcement in each viewer's own language.
 * <br>{@code /json-kill <玩家>}（JSON 寫法）：殺死玩家，並把死亡訊息換成每位玩家各自語言的公告。
 *
 * <ul>
 *   <li>Language files {@code lang/json-kill/<locale>.json}; namespace {@code json-kill}; permission {@code i18ntest.json.kill}.
 *       <br>語言檔 {@code lang/json-kill/<語言>.json}；namespace {@code json-kill}；權限 {@code i18ntest.json.kill}。</li>
 *   <li>Keys are plain strings such as {@code "kill.done"}; a typo only shows up at runtime (as {@code json-kill:kill.dnoe}).
 *       <br>key 直接寫字串，例如 {@code "kill.done"}；打錯要到執行時才發現（畫面顯示 {@code json-kill:kill.dnoe}）。</li>
 *   <li>Arguments are named, {@code {killer}} and {@code {victim}}: order does not matter, so Chinese can say "{victim} 被 {killer}…".
 *       <br>參數是具名的 {@code {killer}}、{@code {victim}}：和順序無關，中文可以寫「{victim} 被 {killer}…」。</li>
 * </ul>
 * Compare: {@link com.sparxilium.i18ntest.enums.EnumKill} is the enum version of the same feature.
 * <br>對照：{@link com.sparxilium.i18ntest.enums.EnumKill} 是同一個功能的 enum 寫法。
 */
public final class JsonKill implements Listener {
    private final Plugin plugin;
    // Texts bound to the namespace "json-kill"
    // 綁定 namespace「json-kill」的文本
    private final Messages msg;
    // Victim UUID → killer name for kills made by this command. The command and the death event may run on
    // different Folia threads, hence ConcurrentHashMap.
    // 被這個指令殺死的玩家 UUID → 兇手名稱。指令與死亡事件可能在 Folia 的不同執行緒，所以用 ConcurrentHashMap
    private final Map<UUID, String> pending = new ConcurrentHashMap<>();

    /**
     * Called once from onEnable: registers every .json in lang/json-kill/ of this plugin's jar as default texts.
     * <br>onEnable 呼叫一次：讀本插件 jar 內 lang/json-kill/ 的所有 .json，註冊為預設文本。
     *
     * @param plugin this plugin, used to load the language files from its jar / 本插件，用來從 jar 讀語言檔
     */
    public JsonKill(Plugin plugin) {
        this.plugin = plugin;
        this.msg = EssentialsI18NProvider.get().namespace("json-kill")
            .registerResources(plugin.getClass(), "lang/json-kill");
    }

    /**
     * Builds the {@code /json-kill <player>} command; registered in the COMMANDS lifecycle event.
     * <br>建立 {@code /json-kill <player>} 指令；在 COMMANDS 生命週期事件裡註冊。
     *
     * @return the command node / 指令節點
     */
    public LiteralCommandNode<CommandSourceStack> command() {
        return Commands.literal("json-kill")
            .requires(src -> src.getSender().hasPermission("i18ntest.json.kill"))
            .then(Commands.argument("target", ArgumentTypes.player()).executes(ctx -> {
                CommandSender sender = ctx.getSource().getSender();
                Player target = ctx.getArgument("target", PlayerSelectorArgumentResolver.class)
                    .resolve(ctx.getSource()).getFirst();

                // Remember the killer first, so the death event knows who used the command
                // 先記下兇手，死亡事件裡才知道「被誰用指令殺死」
                pending.put(target.getUniqueId(), sender.getName());
                // Folia: a player's health may only change on that player's region thread, so use the player's scheduler.
                // The third argument runs if the player leaves before the task runs; it clears the record.
                // Folia：玩家的血量只能在該玩家所在區域的執行緒修改，所以交給玩家自己的排程器。
                // 第三個參數：玩家在執行前離線時呼叫，清掉紀錄
                target.getScheduler().run(plugin, task -> target.setHealth(0),
                    () -> pending.remove(target.getUniqueId()));

                // "kill.done": "You killed {player}." (in the sender's language)
                // "kill.done": "You killed {player}."（執行者的語言）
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
            // Not killed by this command: keep the vanilla message (the client translates it into its own language)
            // 不是這個指令殺的：保留原版訊息（原版會依每位玩家的客戶端語言翻譯）
            return;
        }
        // Cancel the vanilla death message and send one in each player's own language instead
        // 取消原版的死亡訊息，改成每個人各自的語言
        event.deathMessage(null);
        Arg killerArg = Arg.of("killer", killer);
        Arg victimArg = Arg.of("victim", victim.getName());
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            // ① Convert: build the message in the viewer's language
            // ① 轉換：依 viewer 的語言產生訊息
            Component line = msg.component(viewer, "kill.broadcast", killerArg, victimArg);
            // ② Send
            // ② 送出
            viewer.sendMessage(line);
        }
        // Log it to the console too (server default language)
        // console 也記一筆（伺服器預設語言）
        msg.send(Bukkit.getConsoleSender(), "kill.broadcast", killerArg, victimArg);
    }
}

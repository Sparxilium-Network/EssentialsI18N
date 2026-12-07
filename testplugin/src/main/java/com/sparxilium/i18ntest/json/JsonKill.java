package com.sparxilium.i18ntest.json;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.tree.LiteralCommandNode;
// 具名參數：Arg.of("player", 名稱) 代入語言檔的 {player}
import com.sparxilium.essentialsi18n.api.Arg;
import com.sparxilium.essentialsi18n.api.EssentialsI18NProvider;
import com.sparxilium.essentialsi18n.api.Messages;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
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
 * {@code /json-kill <玩家>}（JSON 寫法）：殺死玩家，並把死亡訊息換成每位玩家各自語言的公告。
 *
 * <ul>
 *   <li>語言檔：{@code lang/json-kill/<語言>.json}；namespace {@code json-kill}；權限 {@code i18ntest.json.kill}。</li>
 *   <li>key 直接寫字串：{@code "kill.done"}。打錯要到執行時才發現（畫面顯示 {@code json-kill:kill.dnoe}）。</li>
 *   <li>參數是具名的 {@code {killer}}、{@code {victim}}：和順序無關，中文可以寫「{victim} 被 {killer}…」。</li>
 * </ul>
 * 對照：{@link com.sparxilium.i18ntest.enums.EnumKill} 是同一個功能的 enum 寫法。
 */
public final class JsonKill implements Listener {
    private final Plugin plugin;
    // 綁定 namespace「json-kill」的文本
    private final Messages msg;
    // 被這個指令殺死的玩家 UUID → 兇手名稱。指令與死亡事件可能在 Folia 的不同執行緒，所以用 ConcurrentHashMap
    private final Map<UUID, String> pending = new ConcurrentHashMap<>();

    /** onEnable 呼叫一次：讀本插件 jar 內 lang/json-kill/ 的所有 .json，註冊為預設文本。 */
    public JsonKill(Plugin plugin) {
        this.plugin = plugin;
        this.msg = EssentialsI18NProvider.get().namespace("json-kill")
            .registerResources(plugin.getClass(), "lang/json-kill");
    }

    public LiteralCommandNode<CommandSourceStack> command() {
        return Commands.literal("json-kill")
            .requires(src -> src.getSender().hasPermission("i18ntest.json.kill"))
            .then(Commands.argument("target", ArgumentTypes.player()).executes(ctx -> {
                CommandSender sender = ctx.getSource().getSender();
                Player target = ctx.getArgument("target", PlayerSelectorArgumentResolver.class)
                    .resolve(ctx.getSource()).getFirst();

                // 先記下兇手，死亡事件裡才知道「被誰用指令殺死」
                pending.put(target.getUniqueId(), sender.getName());
                // Folia：玩家的血量只能在該玩家所在區域的執行緒修改，所以交給玩家自己的排程器。
                // 第三個參數：玩家在執行前離線時呼叫，清掉紀錄
                target.getScheduler().run(plugin, task -> target.setHealth(0),
                    () -> pending.remove(target.getUniqueId()));

                // "kill.done": "You killed {player}."（執行者的語言）
                msg.send(sender, "kill.done", Arg.of("player", target.getName()));
                return Command.SINGLE_SUCCESS;
            }))
            .build();
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        Player victim = event.getPlayer();
        String killer = pending.remove(victim.getUniqueId());
        if (killer == null) {
            return; // 不是這個指令殺的：保留原版訊息（原版會依每位玩家的客戶端語言翻譯）
        }
        // 取消原版的死亡訊息，改成每個人各自的語言
        event.deathMessage(null);
        Arg killerArg = Arg.of("killer", killer);
        Arg victimArg = Arg.of("victim", victim.getName());
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            // ① 轉換：依 viewer 的語言產生訊息
            Component line = msg.component(viewer, "kill.broadcast", killerArg, victimArg);
            // ② 送出
            viewer.sendMessage(line);
        }
        // console 也記一筆（伺服器預設語言）
        msg.send(Bukkit.getConsoleSender(), "kill.broadcast", killerArg, victimArg);
    }
}

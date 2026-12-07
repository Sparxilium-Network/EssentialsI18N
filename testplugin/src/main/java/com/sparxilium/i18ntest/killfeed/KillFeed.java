package com.sparxilium.i18ntest.killfeed;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.tree.LiteralCommandNode;
// 具名參數：Arg.of("killer", 名稱) 代入語言檔的 {killer}
import com.sparxilium.essentialsi18n.api.Arg;
import com.sparxilium.essentialsi18n.api.EssentialsI18NProvider;
import com.sparxilium.essentialsi18n.api.Messages;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
// Paper 的指令參數型別：player() 支援玩家名稱與 @p、@r 等選擇器，並提供 Tab 補全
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
 * JSON 範例：多語系擊殺公告。語言檔 {@code lang/killfeed/*.json}，參數用具名的 {@code {killer}}、{@code {victim}}。
 *
 * <ul>
 *   <li>{@code /json-killplayer <玩家>}：殺死指定玩家（權限 {@code i18ntest.killplayer}）。</li>
 *   <li>玩家被其他玩家或這個指令殺死時，把原版的死亡訊息換成多語系版本：每個線上玩家看到自己語言的公告。
 *       其他死因（摔死、溺死…）保留原版訊息，因為原版訊息本來就由客戶端依自己的語言翻譯。</li>
 * </ul>
 */
public final class KillFeed implements Listener {
    private final Plugin plugin;
    // 綁定 namespace「i18ntest-killfeed」的文本
    private final Messages msg;
    // 被指令殺死的玩家 UUID → 執行指令的人。指令與死亡事件可能在 Folia 的不同執行緒，所以用 ConcurrentHashMap
    private final Map<UUID, String> commandKills = new ConcurrentHashMap<>();

    /** onEnable 建立一次：註冊本插件 jar 內 lang/killfeed/ 的所有 .json。 */
    public KillFeed(Plugin plugin) {
        this.plugin = plugin;
        this.msg = EssentialsI18NProvider.get().namespace("i18ntest-killfeed")
            .registerResources(plugin.getClass(), "lang/killfeed");
    }

    /** {@code /json-killplayer <玩家>} */
    public LiteralCommandNode<CommandSourceStack> command() {
        return Commands.literal("json-killplayer")
            .requires(src -> src.getSender().hasPermission("i18ntest.killplayer"))
            // argument("target", player())：只接受「一位」玩家；找不到時 Minecraft 會自動回覆錯誤（客戶端語言）
            .then(Commands.argument("target", ArgumentTypes.player()).executes(ctx -> {
                CommandSender sender = ctx.getSource().getSender();
                Player target = ctx.getArgument("target", PlayerSelectorArgumentResolver.class)
                    .resolve(ctx.getSource()).getFirst();

                // 先記下兇手，死亡事件裡才知道「被誰用指令殺死」
                commandKills.put(target.getUniqueId(), sender.getName());
                // Folia：玩家的血量只能在該玩家所在區域的執行緒修改，所以交給玩家自己的排程器執行。
                // 第三個參數：玩家在執行前離線時呼叫，清掉剛才的紀錄
                target.getScheduler().run(plugin, task -> target.setHealth(0),
                    () -> commandKills.remove(target.getUniqueId()));

                // 回覆執行者（執行者的語言）
                msg.send(sender, "killplayer.done", Arg.of("player", target.getName()));
                return Command.SINGLE_SUCCESS;
            }))
            .build();
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        Player victim = event.getPlayer();
        String key;
        String killer = commandKills.remove(victim.getUniqueId());
        if (killer != null) {
            key = "death.by-command";
        } else if (victim.getKiller() != null) {
            key = "death.by-player";
            killer = victim.getKiller().getName();
        } else {
            return; // 其他死因：保留原版訊息
        }

        // 取消原版的死亡訊息（原版只有一種語言的參數組合），改成每個人各自的語言
        event.deathMessage(null);
        Arg killerArg = Arg.of("killer", killer);
        Arg victimArg = Arg.of("victim", victim.getName());
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            // ① 轉換：依 viewer 的語言產生訊息。英文「victim was slain by killer」，中文「victim 被 killer 殺死了」，
            //    參數用名稱對應，語序不同也不會錯
            Component line = msg.component(viewer, key, killerArg, victimArg);
            // ② 送出
            viewer.sendMessage(line);
        }
        // console 也記一筆（伺服器預設語言），取代原版會寫進日誌的死亡訊息
        Bukkit.getConsoleSender().sendMessage(msg.component(Bukkit.getConsoleSender(), key, killerArg, victimArg));
    }
}

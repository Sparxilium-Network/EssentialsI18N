package com.sparxilium.i18ntest.enums;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.sparxilium.essentialsi18n.api.EssentialsI18NProvider;
import com.sparxilium.essentialsi18n.api.Messages;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import io.papermc.paper.command.brigadier.argument.resolvers.selector.PlayerSelectorArgumentResolver;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.plugin.Plugin;

/**
 * {@code /enum-kill <玩家>}（enum 寫法）：殺死玩家，並把死亡訊息換成每位玩家各自語言的公告。
 *
 * <ul>
 *   <li>語言檔：{@code lang/enum-kill/<語言>.yml}；namespace {@code enum-kill}；權限 {@code i18ntest.enum.kill}。</li>
 *   <li>key 列在下方的 {@link Msg} enum：打錯（{@code Msg.DNOE}）會編譯失敗；啟動時檢查語言檔有沒有漏寫。</li>
 *   <li>參數是位置 {@code {0}}、{@code {1}}：依傳入順序代入，中文要換語序時用編號對應（「{1} 被 {0}…」）。</li>
 * </ul>
 * 對照：{@link com.sparxilium.i18ntest.json.JsonKill} 是同一個功能的 JSON 寫法。
 */
public final class EnumKill implements Listener {

    /** 這個指令用到的所有文本。 */
    private enum Msg {
        DONE("kill.done"),           // {0} = 被殺的玩家
        BROADCAST("kill.broadcast"); // {0} = 兇手、{1} = 被殺的玩家

        private static volatile Messages messages;
        private final String key;

        Msg(String key) {
            this.key = key;
        }

        /** 預設語言缺任何一個 key 就拋出例外，插件啟用失敗（開服時就會發現）。 */
        static void init(Messages m) {
            for (Msg msg : values()) {
                if (m.raw(m.i18n().defaultLocale(), msg.key).isEmpty()) {
                    throw new IllegalStateException("Missing default text: " + m.namespace() + ":" + msg.key);
                }
            }
            messages = m;
        }

        void send(Audience to, Object... args) {
            messages.send(to, key, args);
        }

        Component component(Audience to, Object... args) {
            return messages.component(to, key, args);
        }
    }

    private final Plugin plugin;
    // 被這個指令殺死的玩家 UUID → 兇手名稱（指令與死亡事件可能在 Folia 的不同執行緒）
    private final Map<UUID, String> pending = new ConcurrentHashMap<>();

    /** onEnable 呼叫一次：讀 lang/enum-kill/ 的所有 .yml，並檢查 Msg 的每個 key。 */
    public EnumKill(Plugin plugin) {
        this.plugin = plugin;
        Msg.init(EssentialsI18NProvider.get().namespace("enum-kill")
            .registerResources(plugin.getClass(), "lang/enum-kill"));
    }

    public LiteralCommandNode<CommandSourceStack> command() {
        return Commands.literal("enum-kill")
            .requires(src -> src.getSender().hasPermission("i18ntest.enum.kill"))
            .then(Commands.argument("target", ArgumentTypes.player()).executes(ctx -> {
                CommandSender sender = ctx.getSource().getSender();
                Player target = ctx.getArgument("target", PlayerSelectorArgumentResolver.class)
                    .resolve(ctx.getSource()).getFirst();

                pending.put(target.getUniqueId(), sender.getName());
                // Folia：交給目標玩家自己的排程器修改血量；玩家離線時清掉紀錄
                target.getScheduler().run(plugin, task -> target.setHealth(0),
                    () -> pending.remove(target.getUniqueId()));

                // kill.done: "You killed {0}."
                Msg.DONE.send(sender, target.getName());
                return Command.SINGLE_SUCCESS;
            }))
            .build();
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        Player victim = event.getPlayer();
        String killer = pending.remove(victim.getUniqueId());
        if (killer == null) {
            return; // 不是這個指令殺的：保留原版訊息
        }
        event.deathMessage(null);
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            // ① 轉換：順序固定是 (兇手, 被殺的玩家)；傳反了也能編譯，畫面上就會對調
            Component line = Msg.BROADCAST.component(viewer, killer, victim.getName());
            // ② 送出
            viewer.sendMessage(line);
        }
        Msg.BROADCAST.send(Bukkit.getConsoleSender(), killer, victim.getName());
    }
}

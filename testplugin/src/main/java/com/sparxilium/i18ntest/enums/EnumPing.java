package com.sparxilium.i18ntest.enums;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.sparxilium.essentialsi18n.api.EssentialsI18NProvider;
import com.sparxilium.essentialsi18n.api.Messages;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import io.papermc.paper.command.brigadier.argument.resolvers.selector.PlayerSelectorArgumentResolver;
import net.kyori.adventure.audience.Audience;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/**
 * {@code /enum-ping [玩家]}（enum 寫法）：顯示延遲（毫秒），並依延遲高低選用不同的文本（不同顏色與說明）。
 *
 * <ul>
 *   <li>語言檔：{@code lang/enum-ping/<語言>.yml}；namespace {@code enum-ping}；權限 {@code i18ntest.enum.ping}。</li>
 *   <li>不同延遲對應不同的 enum 常數（{@link Msg#GOOD}／{@link Msg#OK}／{@link Msg#BAD}），
 *       不用字串組 key，所以不會組錯；代價是每多一種就要多一個常數。</li>
 * </ul>
 * 對照：{@link com.sparxilium.i18ntest.json.JsonPing} 用字串組出 key。
 */
public final class EnumPing {

    private enum Msg {
        GOOD("ping.good"),   // {0} = 玩家、{1} = 毫秒
        OK("ping.ok"),
        BAD("ping.bad"),
        PLAYERS_ONLY("ping.players-only");

        private static volatile Messages messages;
        private final String key;

        Msg(String key) {
            this.key = key;
        }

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
    }

    /** onEnable 呼叫一次：讀 lang/enum-ping/ 的所有 .yml，並檢查 Msg 的每個 key。 */
    public EnumPing(Plugin plugin) {
        Msg.init(EssentialsI18NProvider.get().namespace("enum-ping")
            .registerResources(plugin.getClass(), "lang/enum-ping"));
    }

    public LiteralCommandNode<CommandSourceStack> command() {
        return Commands.literal("enum-ping")
            .requires(src -> src.getSender().hasPermission("i18ntest.enum.ping"))
            .executes(ctx -> {
                CommandSender sender = ctx.getSource().getSender();
                if (!(sender instanceof Player self)) {
                    Msg.PLAYERS_ONLY.send(sender);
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

    private void show(CommandSender viewer, Player target) {
        int ping = target.getPing();
        Msg quality = ping < 80 ? Msg.GOOD : ping < 200 ? Msg.OK : Msg.BAD;
        // ping.good: "<green>{0}: {1} ms (good)" — {0} 玩家、{1} 毫秒
        quality.send(viewer, target.getName(), ping);
    }
}

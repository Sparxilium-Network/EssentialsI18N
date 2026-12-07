package com.sparxilium.i18ntest.json;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.sparxilium.essentialsi18n.api.Arg;
import com.sparxilium.essentialsi18n.api.EssentialsI18NProvider;
import com.sparxilium.essentialsi18n.api.Messages;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import io.papermc.paper.command.brigadier.argument.resolvers.selector.PlayerSelectorArgumentResolver;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/**
 * {@code /json-ping [玩家]}（JSON 寫法）：顯示延遲（毫秒），並依延遲高低選用不同的 key（不同顏色與說明）。
 *
 * <ul>
 *   <li>語言檔：{@code lang/json-ping/<語言>.json}；namespace {@code json-ping}；權限 {@code i18ntest.json.ping}。</li>
 *   <li>key 用字串組出來：{@code "ping.good"}、{@code "ping.ok"}、{@code "ping.bad"}。這種動態 key 很方便，
 *       但組錯時編譯器不會發現。</li>
 * </ul>
 * 對照：{@link com.sparxilium.i18ntest.enums.EnumPing}。
 */
public final class JsonPing {
    private final Messages msg;

    /** onEnable 呼叫一次：讀 lang/json-ping/ 的所有 .json。 */
    public JsonPing(Plugin plugin) {
        this.msg = EssentialsI18NProvider.get().namespace("json-ping")
            .registerResources(plugin.getClass(), "lang/json-ping");
    }

    public LiteralCommandNode<CommandSourceStack> command() {
        return Commands.literal("json-ping")
            .requires(src -> src.getSender().hasPermission("i18ntest.json.ping"))
            // /json-ping：自己的延遲
            .executes(ctx -> {
                CommandSender sender = ctx.getSource().getSender();
                if (!(sender instanceof Player self)) {
                    msg.send(sender, "ping.players-only");
                    return 0;
                }
                show(sender, self);
                return Command.SINGLE_SUCCESS;
            })
            // /json-ping <玩家>：別人的延遲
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
        // 依延遲挑 key："ping.good" / "ping.ok" / "ping.bad"
        String quality = ping < 80 ? "good" : ping < 200 ? "ok" : "bad";
        // "ping.good": "<green>{player}: {ping} ms (good)"
        msg.send(viewer, "ping." + quality, Arg.of("player", target.getName()), Arg.of("ping", ping));
    }
}

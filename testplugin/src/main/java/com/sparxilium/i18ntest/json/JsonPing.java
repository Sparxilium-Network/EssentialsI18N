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
 * {@code /json-ping [player]} (JSON style): shows latency in milliseconds and picks a different key (color and
 * wording) depending on how high it is.
 * <br>{@code /json-ping [玩家]}（JSON 寫法）：顯示延遲（毫秒），並依延遲高低選用不同的 key（不同顏色與說明）。
 *
 * <ul>
 *   <li>Language files {@code lang/json-ping/<locale>.json}; namespace {@code json-ping}; permission {@code i18ntest.json.ping}.
 *       <br>語言檔 {@code lang/json-ping/<語言>.json}；namespace {@code json-ping}；權限 {@code i18ntest.json.ping}。</li>
 *   <li>The key is built from strings: {@code "ping.good"}, {@code "ping.ok"}, {@code "ping.bad"}. Dynamic keys are
 *       convenient, but the compiler cannot catch a wrongly built one.
 *       <br>key 用字串組出來：{@code "ping.good"}、{@code "ping.ok"}、{@code "ping.bad"}。動態 key 很方便，
 *       但組錯時編譯器不會發現。</li>
 * </ul>
 * Compare: {@link com.sparxilium.i18ntest.enums.EnumPing}.
 * <br>對照：{@link com.sparxilium.i18ntest.enums.EnumPing}。
 */
public final class JsonPing {
    private final Messages msg;

    /**
     * Called once from onEnable: registers every .json in lang/json-ping/.
     * <br>onEnable 呼叫一次：讀 lang/json-ping/ 的所有 .json。
     *
     * @param plugin this plugin, used to load the language files from its jar / 本插件，用來從 jar 讀語言檔
     */
    public JsonPing(Plugin plugin) {
        this.msg = EssentialsI18NProvider.get().namespace("json-ping")
            .registerResources(plugin.getClass(), "lang/json-ping");
    }

    /**
     * Builds the {@code /json-ping [player]} command; registered in the COMMANDS lifecycle event.
     * <br>建立 {@code /json-ping [player]} 指令；在 COMMANDS 生命週期事件裡註冊。
     *
     * @return the command node / 指令節點
     */
    public LiteralCommandNode<CommandSourceStack> command() {
        return Commands.literal("json-ping")
            .requires(src -> src.getSender().hasPermission("i18ntest.json.ping"))
            // /json-ping: your own latency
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
            // /json-ping <player>: someone else's latency
            // /json-ping <玩家>：別人的延遲
            .then(Commands.argument("target", ArgumentTypes.player()).executes(ctx -> {
                Player target = ctx.getArgument("target", PlayerSelectorArgumentResolver.class)
                    .resolve(ctx.getSource()).getFirst();
                show(ctx.getSource().getSender(), target);
                return Command.SINGLE_SUCCESS;
            }))
            .build();
    }

    /**
     * Shows the target's latency to the viewer, in the viewer's language.
     * <br>用查看者的語言，顯示目標玩家的延遲。
     *
     * @param viewer who asked / 查詢的人
     * @param target whose latency / 要查的玩家
     */
    private void show(CommandSender viewer, Player target) {
        int ping = target.getPing();
        // Pick the key by latency: "ping.good" / "ping.ok" / "ping.bad"
        // 依延遲挑 key："ping.good" / "ping.ok" / "ping.bad"
        String quality = ping < 80 ? "good" : ping < 200 ? "ok" : "bad";
        // "ping.good": "{player}: {ping} ms (good)"
        msg.send(viewer, "ping." + quality, Arg.of("player", target.getName()), Arg.of("ping", ping));
    }
}

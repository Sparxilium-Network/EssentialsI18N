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
 * {@code /enum-ping [player]} (enum style): shows latency in milliseconds and picks a different text (color and
 * wording) depending on how high it is.
 * <br>{@code /enum-ping [玩家]}（enum 寫法）：顯示延遲（毫秒），並依延遲高低選用不同的文本（不同顏色與說明）。
 *
 * <ul>
 *   <li>Language files {@code lang/enum-ping/<locale>.yml}; namespace {@code enum-ping}; permission {@code i18ntest.enum.ping}.
 *       <br>語言檔 {@code lang/enum-ping/<語言>.yml}；namespace {@code enum-ping}；權限 {@code i18ntest.enum.ping}。</li>
 *   <li>Each latency level is its own enum constant ({@link Msg#GOOD} / {@link Msg#OK} / {@link Msg#BAD}) instead
 *       of a string-built key, so it cannot be built wrong; the cost is one more constant per level.
 *       <br>不同延遲對應不同的 enum 常數（{@link Msg#GOOD}／{@link Msg#OK}／{@link Msg#BAD}），
 *       不用字串組 key，所以不會組錯；代價是每多一種就要多一個常數。</li>
 * </ul>
 * Compare: {@link com.sparxilium.i18ntest.json.JsonPing} builds the key from strings.
 * <br>對照：{@link com.sparxilium.i18ntest.json.JsonPing} 用字串組出 key。
 */
public final class EnumPing {

    /**
     * Every text this command uses.
     * <br>這個指令用到的所有文本。
     */
    private enum Msg {
        /**
         * Below 80 ms: "{0}: {1} ms (good)"
         * <br>低於 80 毫秒：「{0} 的延遲：{1} 毫秒（良好）」
         * <br>{0} = player / 玩家
         * <br>{1} = milliseconds / 毫秒
         */
        GOOD("ping.good"),
        /**
         * 80–199 ms: "{0}: {1} ms (fair)"
         * <br>80–199 毫秒：「{0} 的延遲：{1} 毫秒（普通）」
         * <br>{0} = player / 玩家
         * <br>{1} = milliseconds / 毫秒
         */
        OK("ping.ok"),
        /**
         * 200 ms or more: "{0}: {1} ms (laggy)"
         * <br>200 毫秒以上：「{0} 的延遲：{1} 毫秒（延遲偏高）」
         * <br>{0} = player / 玩家
         * <br>{1} = milliseconds / 毫秒
         */
        BAD("ping.bad"),
        /**
         * Console used the command without naming a player.
         * <br>console 沒有指定玩家。
         */
        PLAYERS_ONLY("ping.players-only");

        // Shared by all constants; volatile for Folia's region threads
        // 所有常數共用；volatile：Folia 的區域執行緒也要讀得到
        private static volatile Messages messages;
        private final String key;

        Msg(String key) {
            this.key = key;
        }

        /**
         * Throws if the default language lacks any key (caught at startup).
         * <br>預設語言缺任何一個 key 就拋出例外（開服時就會發現）。
         *
         * @param m texts of this command's namespace / 這個指令 namespace 的文本
         * @throws IllegalStateException if a key is missing / 缺 key 時
         */
        static void init(Messages m) {
            for (Msg msg : values()) {
                if (m.raw(m.i18n().defaultLocale(), msg.key).isEmpty()) {
                    throw new IllegalStateException("Missing default text: " + m.namespace() + ":" + msg.key);
                }
            }
            messages = m;
        }

        /**
         * Converts this text into the receiver's language and sends it.
         * <br>把這段文本轉成接收者的語言並送出。
         *
         * @param to   receiver; its language is used / 接收者，用他的語言
         * @param args values for {0}, {1}… in order / 依序代入 {0}、{1}… 的值
         */
        void send(Audience to, Object... args) {
            messages.send(to, key, args);
        }
    }

    /**
     * Called once from onEnable: registers every .yml in lang/enum-ping/ and checks each Msg key.
     * <br>onEnable 呼叫一次：讀 lang/enum-ping/ 的所有 .yml，並檢查 Msg 的每個 key。
     *
     * @param plugin this plugin, used to load the language files from its jar / 本插件，用來從 jar 讀語言檔
     */
    public EnumPing(Plugin plugin) {
        Msg.init(EssentialsI18NProvider.get().namespace("enum-ping")
            .registerResources(plugin.getClass(), "lang/enum-ping"));
    }

    /**
     * Builds the {@code /enum-ping [player]} command; registered in the COMMANDS lifecycle event.
     * <br>建立 {@code /enum-ping [player]} 指令；在 COMMANDS 生命週期事件裡註冊。
     *
     * @return the command node / 指令節點
     */
    public LiteralCommandNode<CommandSourceStack> command() {
        return Commands.literal("enum-ping")
            .requires(src -> src.getSender().hasPermission("i18ntest.enum.ping"))
            // /enum-ping: your own latency
            // /enum-ping：自己的延遲
            .executes(ctx -> {
                CommandSender sender = ctx.getSource().getSender();
                if (!(sender instanceof Player self)) {
                    Msg.PLAYERS_ONLY.send(sender);
                    return 0;
                }
                show(sender, self);
                return Command.SINGLE_SUCCESS;
            })
            // /enum-ping <player>: someone else's latency
            // /enum-ping <玩家>：別人的延遲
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
        // Pick the constant by latency
        // 依延遲挑常數
        Msg quality = ping < 80 ? Msg.GOOD : ping < 200 ? Msg.OK : Msg.BAD;
        // ping.good: "{0}: {1} ms (good)" — {0} player / 玩家, {1} milliseconds / 毫秒
        quality.send(viewer, target.getName(), ping);
    }
}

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
import org.bukkit.attribute.Attribute;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/**
 * {@code /enum-heal [player]} (enum style): restores health and hunger; heals yourself when no player is given.
 * When healing someone else, the healer and the healed player each get a message in their own language.
 * <br>{@code /enum-heal [玩家]}（enum 寫法）：補滿血量與飽食度，不加玩家就治療自己。
 * 治療別人時，執行者與被治療者各自收到自己語言的訊息。
 *
 * <ul>
 *   <li>Language files {@code lang/enum-heal/<locale>.yml}; namespace {@code enum-heal}; permission {@code i18ntest.enum.heal}.
 *       <br>語言檔 {@code lang/enum-heal/<語言>.yml}；namespace {@code enum-heal}；權限 {@code i18ntest.enum.heal}。</li>
 *   <li>Keys are listed in the {@link Msg} enum; arguments are positional, {@code {0}}.
 *       <br>key 列在 {@link Msg} enum，參數用位置 {@code {0}}。</li>
 * </ul>
 * Compare: {@link com.sparxilium.i18ntest.json.JsonHeal}.
 * <br>對照：{@link com.sparxilium.i18ntest.json.JsonHeal}。
 */
public final class EnumHeal {

    /**
     * Every text this command uses.
     * <br>這個指令用到的所有文本。
     */
    private enum Msg {
        /**
         * To yourself: "You have been healed."
         * <br>給自己：「已補滿血量與飽食度。」
         */
        SELF("heal.self"),
        /**
         * To the healer: "You healed {0}."
         * <br>給執行者：「你治療了 {0}。」
         * <br>{0} = healed player / 被治療的玩家
         */
        OTHER("heal.other"),
        /**
         * To the healed player: "{0} healed you."
         * <br>給被治療者：「{0} 治療了你。」
         * <br>{0} = healer / 治療你的人
         */
        BY("heal.by"),
        /**
         * Console used the command without naming a player.
         * <br>console 沒有指定玩家。
         */
        PLAYERS_ONLY("heal.players-only");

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

    private final Plugin plugin;

    /**
     * Called once from onEnable: registers every .yml in lang/enum-heal/ and checks each Msg key.
     * <br>onEnable 呼叫一次：讀 lang/enum-heal/ 的所有 .yml，並檢查 Msg 的每個 key。
     *
     * @param plugin this plugin, used to load the language files from its jar / 本插件，用來從 jar 讀語言檔
     */
    public EnumHeal(Plugin plugin) {
        this.plugin = plugin;
        Msg.init(EssentialsI18NProvider.get().namespace("enum-heal")
            .registerResources(plugin.getClass(), "lang/enum-heal"));
    }

    /**
     * Builds the {@code /enum-heal [player]} command; registered in the COMMANDS lifecycle event.
     * <br>建立 {@code /enum-heal [player]} 指令；在 COMMANDS 生命週期事件裡註冊。
     *
     * @return the command node / 指令節點
     */
    public LiteralCommandNode<CommandSourceStack> command() {
        return Commands.literal("enum-heal")
            .requires(src -> src.getSender().hasPermission("i18ntest.enum.heal"))
            // /enum-heal: heal yourself
            // /enum-heal：治療自己
            .executes(ctx -> {
                CommandSender sender = ctx.getSource().getSender();
                if (!(sender instanceof Player self)) {
                    Msg.PLAYERS_ONLY.send(sender);
                    return 0;
                }
                heal(sender, self);
                return Command.SINGLE_SUCCESS;
            })
            // /enum-heal <player>: heal someone else
            // /enum-heal <玩家>：治療別人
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
        // Folia: use the target's own scheduler; send messages after healing is done
        // Folia：交給目標玩家自己的排程器；治療完成後才送訊息
        target.getScheduler().run(plugin, task -> {
            var maxHealth = target.getAttribute(Attribute.MAX_HEALTH);
            target.setHealth(maxHealth != null ? maxHealth.getValue() : 20);
            target.setFoodLevel(20);
            target.setSaturation(20);
            target.setFireTicks(0);

            if (healer == target) {
                Msg.SELF.send(target);
            } else {
                // heal.other: "You healed {0}." (to the healer / 給執行者)
                Msg.OTHER.send(healer, target.getName());
                // heal.by: "{0} healed you." (to the healed player / 給被治療者)
                Msg.BY.send(target, healer.getName());
            }
        }, null);
    }
}

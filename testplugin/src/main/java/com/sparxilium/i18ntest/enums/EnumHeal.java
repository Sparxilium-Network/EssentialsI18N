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
 * {@code /enum-heal [玩家]}（enum 寫法）：補滿血量與飽食度。不加玩家就治療自己。
 * 治療別人時，執行者與被治療者各自收到自己語言的訊息。
 *
 * <ul>
 *   <li>語言檔：{@code lang/enum-heal/<語言>.yml}；namespace {@code enum-heal}；權限 {@code i18ntest.enum.heal}。</li>
 *   <li>key 列在 {@link Msg} enum，參數用位置 {@code {0}}。</li>
 * </ul>
 * 對照：{@link com.sparxilium.i18ntest.json.JsonHeal}。
 */
public final class EnumHeal {

    private enum Msg {
        SELF("heal.self"),
        OTHER("heal.other"),               // {0} = 被治療的玩家
        BY("heal.by"),                     // {0} = 治療你的人
        PLAYERS_ONLY("heal.players-only");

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

    private final Plugin plugin;

    /** onEnable 呼叫一次：讀 lang/enum-heal/ 的所有 .yml，並檢查 Msg 的每個 key。 */
    public EnumHeal(Plugin plugin) {
        this.plugin = plugin;
        Msg.init(EssentialsI18NProvider.get().namespace("enum-heal")
            .registerResources(plugin.getClass(), "lang/enum-heal"));
    }

    public LiteralCommandNode<CommandSourceStack> command() {
        return Commands.literal("enum-heal")
            .requires(src -> src.getSender().hasPermission("i18ntest.enum.heal"))
            .executes(ctx -> {
                CommandSender sender = ctx.getSource().getSender();
                if (!(sender instanceof Player self)) {
                    Msg.PLAYERS_ONLY.send(sender);
                    return 0;
                }
                heal(sender, self);
                return Command.SINGLE_SUCCESS;
            })
            .then(Commands.argument("target", ArgumentTypes.player()).executes(ctx -> {
                Player target = ctx.getArgument("target", PlayerSelectorArgumentResolver.class)
                    .resolve(ctx.getSource()).getFirst();
                heal(ctx.getSource().getSender(), target);
                return Command.SINGLE_SUCCESS;
            }))
            .build();
    }

    private void heal(CommandSender healer, Player target) {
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
                Msg.OTHER.send(healer, target.getName()); // heal.other: "You healed {0}."
                Msg.BY.send(target, healer.getName());    // heal.by: "{0} healed you."
            }
        }, null);
    }
}

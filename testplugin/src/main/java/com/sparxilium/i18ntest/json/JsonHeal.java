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
import org.bukkit.attribute.Attribute;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/**
 * {@code /json-heal [player]} (JSON style): restores health and hunger; heals yourself when no player is given.
 * When healing someone else, the healer and the healed player each get a message in their own language.
 * <br>{@code /json-heal [玩家]}（JSON 寫法）：補滿血量與飽食度，不加玩家就治療自己。
 * 治療別人時，執行者與被治療者各自收到自己語言的訊息。
 *
 * <ul>
 *   <li>Language files {@code lang/json-heal/<locale>.json}; namespace {@code json-heal}; permission {@code i18ntest.json.heal}.
 *       <br>語言檔 {@code lang/json-heal/<語言>.json}；namespace {@code json-heal}；權限 {@code i18ntest.json.heal}。</li>
 *   <li>Keys are plain strings; arguments are named, {@code {player}} and {@code {healer}}.
 *       <br>key 直接寫字串，參數用具名的 {@code {player}}、{@code {healer}}。</li>
 * </ul>
 * Compare: {@link com.sparxilium.i18ntest.enums.EnumHeal}.
 * <br>對照：{@link com.sparxilium.i18ntest.enums.EnumHeal}。
 */
public final class JsonHeal {
    private final Plugin plugin;
    private final Messages msg;

    /**
     * Called once from onEnable: registers every .json in lang/json-heal/.
     * <br>onEnable 呼叫一次：讀 lang/json-heal/ 的所有 .json。
     *
     * @param plugin this plugin, used to load the language files from its jar / 本插件，用來從 jar 讀語言檔
     */
    public JsonHeal(Plugin plugin) {
        this.plugin = plugin;
        this.msg = EssentialsI18NProvider.get().namespace("json-heal")
            .registerResources(plugin.getClass(), "lang/json-heal");
    }

    /**
     * Builds the {@code /json-heal [player]} command; registered in the COMMANDS lifecycle event.
     * <br>建立 {@code /json-heal [player]} 指令；在 COMMANDS 生命週期事件裡註冊。
     *
     * @return the command node / 指令節點
     */
    public LiteralCommandNode<CommandSourceStack> command() {
        return Commands.literal("json-heal")
            .requires(src -> src.getSender().hasPermission("i18ntest.json.heal"))
            // /json-heal: heal yourself
            // /json-heal：治療自己
            .executes(ctx -> {
                CommandSender sender = ctx.getSource().getSender();
                if (!(sender instanceof Player self)) {
                    msg.send(sender, "heal.players-only");
                    return 0;
                }
                heal(sender, self);
                return Command.SINGLE_SUCCESS;
            })
            // /json-heal <player>: heal someone else
            // /json-heal <玩家>：治療別人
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
        // Folia: change the player only on that player's region thread, via the player's scheduler.
        // Messages are sent after healing is done.
        // Folia：修改玩家狀態要在該玩家所在區域的執行緒，所以交給玩家自己的排程器；訊息在治療完成後才送
        target.getScheduler().run(plugin, task -> {
            var maxHealth = target.getAttribute(Attribute.MAX_HEALTH);
            target.setHealth(maxHealth != null ? maxHealth.getValue() : 20);
            target.setFoodLevel(20);
            target.setSaturation(20);
            target.setFireTicks(0);

            if (healer == target) {
                // "heal.self": "You have been healed."
                msg.send(target, "heal.self");
            } else {
                // The two players may use different languages: each gets their own
                // 兩個人可能用不同語言：各自用自己的語言
                // "heal.other": "You healed {player}." (to the healer / 給執行者)
                msg.send(healer, "heal.other", Arg.of("player", target.getName()));
                // "heal.by": "{healer} healed you." (to the healed player / 給被治療者)
                msg.send(target, "heal.by", Arg.of("healer", healer.getName()));
            }
        }, null);
    }
}

package com.sparxilium.i18ntest;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.sparxilium.essentialsi18n.api.EssentialsI18NProvider;
import com.sparxilium.essentialsi18n.api.Messages;
import com.sparxilium.i18ntest.enumstyle.EnumStyleCommand;
import com.sparxilium.i18ntest.enumstyle.Msg;
import com.sparxilium.i18ntest.typed.TestMessage;
import com.sparxilium.i18ntest.typed.TypedStyleCommand;
import com.sparxilium.i18ntest.typed.TypedTexts;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * 示範：其他插件如何透過 EssentialsI18N 的 API 註冊並送出多語系文本。
 * 文本放在 jar 內的 {@code lang/<語言代碼>.yml}。
 *
 * <p>同樣的功能以三種寫法提供，方便比較：
 * <ul>
 *   <li>{@code /i18ntest}（方案 A，{@link Messages} 加字串 key）</li>
 *   <li>{@code /i18nenum}（方案 B，enum 列出 key）</li>
 *   <li>{@code /i18ntyped}（方案 F，LuckPerms 風格的型別化常數）</li>
 * </ul>
 * 每個指令不加參數時顯示「Hello world, 玩家名稱!」，加 {@code menu} 顯示選單標題與頁尾（巢狀 key、兩個參數）。
 */
public final class I18nTestPlugin extends JavaPlugin {
    private Messages msg;

    @Override
    public void onEnable() {
        msg = EssentialsI18NProvider.get().namespace("i18ntest").registerResources(getClass(), "lang");
        Msg.init(msg);                           // 方案 B
        TypedTexts.init(msg, TestMessage.class); // 方案 F
        getSLF4JLogger().info("Registered i18ntest texts via EssentialsI18N API");

        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            event.registrar().register(command(), "I18N API style A: Messages");
            event.registrar().register(EnumStyleCommand.create(), "I18N API style B: enum keys");
            event.registrar().register(TypedStyleCommand.create(), "I18N API style F: typed constants");
        });
    }

    /** 方案 A：{@code msg.send(sender, "key", 參數…)}。 */
    private LiteralCommandNode<CommandSourceStack> command() {
        return Commands.literal("i18ntest")
            .requires(src -> src.getSender().hasPermission("i18ntest.use"))
            .executes(ctx -> {
                var sender = ctx.getSource().getSender();
                msg.send(sender, "hello", sender.getName());
                return Command.SINGLE_SUCCESS;
            })
            .then(Commands.literal("menu").executes(ctx -> {
                var sender = ctx.getSource().getSender();
                msg.send(sender, "menu.title");
                msg.send(sender, "menu.footer", 1, 3);
                return Command.SINGLE_SUCCESS;
            }))
            .build();
    }
}

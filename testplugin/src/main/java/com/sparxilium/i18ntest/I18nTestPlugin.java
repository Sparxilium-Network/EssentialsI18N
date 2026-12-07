package com.sparxilium.i18ntest;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.sparxilium.essentialsi18n.api.EssentialsI18NProvider;
import com.sparxilium.essentialsi18n.api.Messages;
import com.sparxilium.i18ntest.enumstyle.EnumStyleCommand;
import com.sparxilium.i18ntest.enumstyle.Msg;
import com.sparxilium.i18ntest.fluent.FluentStyleCommand;
import com.sparxilium.i18ntest.iface.InterfaceStyleCommand;
import com.sparxilium.i18ntest.iface.MessageBinder;
import com.sparxilium.i18ntest.iface.TestMessages;
import com.sparxilium.i18ntest.typed.TestMessage;
import com.sparxilium.i18ntest.typed.TypedStyleCommand;
import com.sparxilium.i18ntest.typed.TypedTexts;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import net.kyori.adventure.audience.Audience;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * 示範與測試：其他插件如何透過 EssentialsI18N 的 API 註冊並取得多語系文本。
 * 文本放在 jar 內的 {@code lang/<語言代碼>.yml}。
 *
 * <ul>
 *   <li>{@code /i18ntest} — 以自己的語言顯示 welcome</li>
 *   <li>{@code /i18ntest help} — 多行文本（YAML 清單）</li>
 *   <li>{@code /i18ntest menu} — 巢狀 key（menu.title、menu.footer）與兩個參數</li>
 *   <li>{@code /i18ntest echo <文字>} — 把玩家輸入當參數代入，測試不會被解析成格式標籤</li>
 *   <li>{@code /i18ntest broadcast} — 送給全伺服器，每個人看到自己語言的版本</li>
 *   <li>{@code /i18ntest <key>} — 顯示任一 key（例如只有英文的 only-english，測試回退到預設語言）</li>
 * </ul>
 *
 * <p>同樣的功能另以四種寫法提供，方便比較（子指令都是 menu、echo、broadcast）：
 * {@code /i18nenum}（方案 B，enum 列出 key）、{@code /i18nfluent}（方案 C，流暢寫法）、
 * {@code /i18ninterface}（方案 D，介面描述訊息）、{@code /i18ntyped}（方案 F，LuckPerms 風格的型別化常數）。
 */
public final class I18nTestPlugin extends JavaPlugin {
    private Messages msg;

    @Override
    public void onEnable() {
        msg = EssentialsI18NProvider.get().namespace("i18ntest").registerResources(getClass(), "lang");
        getSLF4JLogger().info("Registered i18ntest texts via EssentialsI18N API");

        Msg.init(msg);                                                    // 方案 B
        TestMessages typed = MessageBinder.bind(msg, TestMessages.class); // 方案 D
        TypedTexts.init(msg, TestMessage.class);                          // 方案 F

        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            event.registrar().register(command(), "Test EssentialsI18N API");
            event.registrar().register(EnumStyleCommand.create(getServer()), "I18N API style B: enum keys");
            event.registrar().register(FluentStyleCommand.create(msg, getServer()), "I18N API style C: fluent");
            event.registrar().register(InterfaceStyleCommand.create(typed, getServer()), "I18N API style D: interface");
            event.registrar().register(TypedStyleCommand.create(getServer()), "I18N API style F: typed constants");
        });
    }

    private LiteralCommandNode<CommandSourceStack> command() {
        return Commands.literal("i18ntest")
            .requires(src -> src.getSender().hasPermission("i18ntest.use"))
            .executes(ctx -> reply(ctx, "welcome", sender(ctx).getName()))
            .then(Commands.literal("help")
                .executes(ctx -> reply(ctx, "help")))
            .then(Commands.literal("menu")
                .executes(ctx -> {
                    msg.send(sender(ctx), "menu.title");
                    return reply(ctx, "menu.footer", 1, 3);
                }))
            .then(Commands.literal("echo")
                .then(Commands.argument("text", StringArgumentType.greedyString())
                    .executes(ctx -> reply(ctx, "echo", StringArgumentType.getString(ctx, "text")))))
            .then(Commands.literal("broadcast")
                .executes(ctx -> send(getServer(), "broadcast", sender(ctx).getName())))
            .then(Commands.argument("key", StringArgumentType.word())
                .executes(ctx -> reply(ctx, StringArgumentType.getString(ctx, "key"), sender(ctx).getName())))
            .build();
    }

    private static CommandSender sender(CommandContext<CommandSourceStack> ctx) {
        return ctx.getSource().getSender();
    }

    private int reply(CommandContext<CommandSourceStack> ctx, String key, Object... args) {
        return send(sender(ctx), key, args);
    }

    /** 以 audience 的語言送出；Server 這類群組會拆開，每個人收到自己語言的版本。 */
    private int send(Audience audience, String key, Object... args) {
        msg.send(audience, key, args);
        return Command.SINGLE_SUCCESS;
    }
}

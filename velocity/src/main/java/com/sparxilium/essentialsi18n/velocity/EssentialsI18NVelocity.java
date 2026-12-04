package com.sparxilium.essentialsi18n.velocity;

import com.google.inject.Inject;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.sparxilium.essentialsi18n.common.Bootstrap;
import com.sparxilium.essentialsi18n.common.BuildConstants;
import com.sparxilium.essentialsi18n.common.I18nService;
import com.sparxilium.essentialsi18n.common.Permissions;
import com.sparxilium.essentialsi18n.common.command.CommandLogic;
import com.sparxilium.essentialsi18n.common.command.Sender;
import com.velocitypowered.api.command.BrigadierCommand;
import com.velocitypowered.api.command.CommandSource;
import com.velocitypowered.api.event.EventTask;
import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.connection.LoginEvent;
import com.velocitypowered.api.event.proxy.ProxyInitializeEvent;
import com.velocitypowered.api.event.proxy.ProxyShutdownEvent;
import com.velocitypowered.api.permission.Tristate;
import com.velocitypowered.api.plugin.Plugin;
import com.velocitypowered.api.plugin.annotation.DataDirectory;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ProxyServer;
import java.nio.file.Path;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import org.slf4j.Logger;

@Plugin(
    id = BuildConstants.ID,
    name = BuildConstants.NAME,
    version = BuildConstants.VERSION,
    description = "Essentials-style commands with i18n support",
    authors = {"Sparxilium"}
)
public final class EssentialsI18NVelocity {
    private final ProxyServer server;
    private final Logger logger;
    private final I18nService i18n;
    private final CommandLogic logic;

    /**
     * 在建構子就啟動服務並公開 API：Velocity 依相依順序建立插件，
     * 相依本插件的插件在自己的建構子或 ProxyInitializeEvent 裡都能取得 API。
     */
    @Inject
    public EssentialsI18NVelocity(ProxyServer server, Logger logger, @DataDirectory Path dataDir) throws Exception {
        this.server = server;
        this.logger = logger;
        this.i18n = Bootstrap.start(dataDir, logger,
            uuid -> server.getPlayer(uuid).map(Player::getEffectiveLocale).orElse(null));
        this.logic = new CommandLogic(i18n);
    }

    @Subscribe
    public void onProxyInitialize(ProxyInitializeEvent event) {
        var manager = server.getCommandManager();
        for (BrigadierCommand command : new BrigadierCommand[] {helloCommand(), langCommand(), adminCommand()}) {
            manager.register(manager.metaBuilder(command).plugin(this).build(), command);
        }
        logger.info("Hello, world!");
    }

    @Subscribe
    public void onProxyShutdown(ProxyShutdownEvent event) {
        Bootstrap.stop(i18n);
        logger.info("Goodbye, world!");
    }

    /** 登入時重新讀取玩家語言，讓後端做的變更生效。 */
    @Subscribe
    public EventTask onLogin(LoginEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        return EventTask.async(() -> i18n.refreshPlayerBlocking(id));
    }

    // Velocity 沒有描述檔的 default：預設允許的指令以「未明確設為 false」判斷。
    private static boolean allowedByDefault(CommandSource src, String permission) {
        return src.getPermissionValue(permission) != Tristate.FALSE;
    }

    private static Sender sender(CommandContext<CommandSource> ctx) {
        CommandSource s = ctx.getSource();
        return new Sender() {
            @Override
            public UUID uniqueId() {
                return s instanceof Player p ? p.getUniqueId() : null;
            }

            @Override
            public void sendMessage(Component message) {
                s.sendMessage(message);
            }
        };
    }

    private static String name(CommandSource source) {
        return source instanceof Player player ? player.getUsername() : "CONSOLE";
    }

    private static String arg(CommandContext<CommandSource> ctx, String name) {
        return StringArgumentType.getString(ctx, name);
    }

    private static RequiredArgumentBuilder<CommandSource, String> word(String name) {
        return BrigadierCommand.requiredArgumentBuilder(name, StringArgumentType.word());
    }

    private static LiteralArgumentBuilder<CommandSource> literal(String name) {
        return BrigadierCommand.literalArgumentBuilder(name);
    }

    private RequiredArgumentBuilder<CommandSource, String> localeArg() {
        return word("locale").suggests((ctx, builder) -> {
            i18n.availableLocales().forEach(builder::suggest);
            return builder.buildFuture();
        });
    }

    private BrigadierCommand helloCommand() {
        return new BrigadierCommand(literal("vhello")
            .requires(src -> allowedByDefault(src, Permissions.VHELLO))
            .executes(ctx -> {
                logic.hello(sender(ctx), "vhello", name(ctx.getSource()));
                return Command.SINGLE_SUCCESS;
            }));
    }

    private BrigadierCommand langCommand() {
        return new BrigadierCommand(literal("vlang")
            .requires(src -> allowedByDefault(src, Permissions.LANG))
            .executes(ctx -> {
                logic.showLang(sender(ctx), "vlang");
                return Command.SINGLE_SUCCESS;
            })
            .then(word("locale")
                .suggests((ctx, builder) -> {
                    builder.suggest(CommandLogic.AUTO);
                    i18n.availableLocales().forEach(builder::suggest);
                    return builder.buildFuture();
                })
                .executes(ctx -> {
                    logic.setLang(sender(ctx), arg(ctx, "locale"));
                    return Command.SINGLE_SUCCESS;
                })));
    }

    private BrigadierCommand adminCommand() {
        return new BrigadierCommand(literal("vi18n")
            .requires(src -> src.hasPermission(Permissions.ADMIN))
            .then(literal("reload").executes(ctx -> {
                logic.reload(sender(ctx));
                return Command.SINGLE_SUCCESS;
            }))
            .then(literal("get").then(word("namespace").then(word("key").then(localeArg()
                .executes(ctx -> {
                    logic.get(sender(ctx), arg(ctx, "namespace"), arg(ctx, "key"), arg(ctx, "locale"));
                    return Command.SINGLE_SUCCESS;
                })))))
            .then(literal("set").then(word("namespace").then(word("key").then(localeArg()
                .then(BrigadierCommand.requiredArgumentBuilder("text", StringArgumentType.greedyString())
                    .executes(ctx -> {
                        logic.set(sender(ctx), arg(ctx, "namespace"), arg(ctx, "key"), arg(ctx, "locale"), arg(ctx, "text"));
                        return Command.SINGLE_SUCCESS;
                    }))))))
            .then(literal("reset").then(word("namespace").then(word("key").then(localeArg()
                .executes(ctx -> {
                    logic.reset(sender(ctx), arg(ctx, "namespace"), arg(ctx, "key"), arg(ctx, "locale"));
                    return Command.SINGLE_SUCCESS;
                }))))));
    }
}

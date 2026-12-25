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
import com.velocitypowered.api.plugin.Plugin;
import com.velocitypowered.api.plugin.annotation.DataDirectory;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ProxyServer;
import java.nio.file.Path;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import org.slf4j.Logger;

/**
 * Velocity entry point: starts the shared {@link I18nService}, publishes the API and registers
 * {@code /vlang} and {@code /vi18n} (prefixed with v so they do not clash with the backend commands).
 * {@code velocity-plugin.json} is generated from the {@code @Plugin} annotation.
 * <br>Velocity 進入點：啟動共用的 {@link I18nService}、公開 API，並註冊 {@code /vlang} 與 {@code /vi18n}
 * （加 v 前綴，避免和後端指令衝突）。{@code velocity-plugin.json} 由 {@code @Plugin} 自動產生。
 */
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
    // Text cache and storage
    // 文本快取與儲存
    private final I18nService i18n;
    // Platform-independent command behaviour
    // 與平台無關的指令行為
    private final CommandLogic logic;

    /**
     * Starts the service and publishes the API in the constructor: Velocity constructs plugins in dependency
     * order, so dependent plugins can get the API in their own constructor or in ProxyInitializeEvent.
     * <br>在建構子就啟動服務並公開 API：Velocity 依相依順序建立插件，
     * 相依本插件的插件在自己的建構子或 ProxyInitializeEvent 裡都能取得 API。
     *
     * @param server  the proxy, injected by Velocity / proxy 本體，由 Velocity 注入
     * @param logger  this plugin's logger / 本插件的 logger
     * @param dataDir this plugin's data folder ({@code plugins/essentialsi18n/}) / 本插件的資料夾（{@code plugins/essentialsi18n/}）
     * @throws Exception when the configuration is invalid or the database cannot provide the requested encryption;
     *                   Velocity logs it as an error and does not load the plugin
     *                   / 設定錯誤，或資料庫無法提供要求的加密時拋出；Velocity 會記錄錯誤，並且不載入本插件
     */
    @Inject
    public EssentialsI18NVelocity(ProxyServer server, Logger logger, @DataDirectory Path dataDir) throws Exception {
        this.server = server;
        this.logger = logger;
        // The function supplies the client language of an online player (null when offline)
        // 傳入的函式提供線上玩家的客戶端語言（不在線時回傳 null）
        this.i18n = Bootstrap.start(dataDir, logger,
            uuid -> server.getPlayer(uuid).map(Player::getEffectiveLocale).orElse(null));
        this.logic = new CommandLogic(i18n);
    }

    /**
     * Registers the commands once the proxy has finished initialising.
     * <br>proxy 初始化完成後註冊指令。
     *
     * @param event the initialise event / 初始化事件
     */
    @Subscribe
    public void onProxyInitialize(ProxyInitializeEvent event) {
        var manager = server.getCommandManager();
        for (BrigadierCommand command : new BrigadierCommand[] {langCommand(), adminCommand()}) {
            manager.register(manager.metaBuilder(command).plugin(this).build(), command);
        }
        logger.info("EssentialsI18N enabled ({} mode)", i18n.persistent() ? "database" : "memory-only");
    }

    /**
     * Unpublishes the API and waits (up to 10 seconds) for pending database writes.
     * <br>取消公開 API，並等待尚未完成的資料庫寫入（最多 10 秒）。
     *
     * @param event the shutdown event / 關閉事件
     */
    @Subscribe
    public void onProxyShutdown(ProxyShutdownEvent event) {
        Bootstrap.stop(i18n);
        logger.info("EssentialsI18N disabled");
    }

    /**
     * Reloads the player's language on login, so changes made on a backend take effect.
     * <br>登入時重新讀取玩家語言，讓後端做的變更生效。
     *
     * @param event the login event / 登入事件
     * @return an async task; the login waits for it, without blocking Velocity's event thread
     *         / 非同步工作；登入會等它完成，但不阻塞 Velocity 的事件執行緒
     */
    @Subscribe
    public EventTask onLogin(LoginEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        return EventTask.async(() -> i18n.refreshPlayerBlocking(id));
    }

    /**
     * Wraps the Velocity command source as the platform-independent {@link Sender} used by {@link CommandLogic}.
     * <br>把 Velocity 的指令來源包成 {@link CommandLogic} 使用的平台無關 {@link Sender}。
     *
     * @param ctx the command context / 指令上下文
     * @return the wrapped sender; {@code uniqueId()} is null for non-players / 包裝後的 sender；非玩家時 {@code uniqueId()} 為 null
     */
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

    /**
     * Reads a string argument.
     * <br>讀取字串參數。
     *
     * @param ctx  the command context / 指令上下文
     * @param name the argument name / 參數名稱
     * @return the argument value / 參數值
     */
    private static String arg(CommandContext<CommandSource> ctx, String name) {
        return StringArgumentType.getString(ctx, name);
    }

    /**
     * A single-word argument (no spaces).
     * <br>單字參數（不含空白）。
     *
     * @param name the argument name / 參數名稱
     * @return the argument builder / 參數建構器
     */
    private static RequiredArgumentBuilder<CommandSource, String> word(String name) {
        return BrigadierCommand.requiredArgumentBuilder(name, StringArgumentType.word());
    }

    /**
     * A fixed word such as a subcommand name.
     * <br>固定字詞，例如子指令名稱。
     *
     * @param name the literal / 字詞
     * @return the literal builder / 字詞建構器
     */
    private static LiteralArgumentBuilder<CommandSource> literal(String name) {
        return BrigadierCommand.literalArgumentBuilder(name);
    }

    /**
     * The {@code locale} argument, suggesting the languages that currently have texts.
     * <br>{@code locale} 參數，Tab 補全目前有文本的語言。
     *
     * @return the argument builder / 參數建構器
     */
    private RequiredArgumentBuilder<CommandSource, String> localeArg() {
        return word("locale").suggests((ctx, builder) -> {
            i18n.availableLocales().forEach(builder::suggest);
            return builder.buildFuture();
        });
    }

    /**
     * {@code /vlang} shows the current language; {@code /vlang <locale|auto>} chooses one ({@code auto} = client language).
     * <br>{@code /vlang} 顯示目前語言；{@code /vlang <語言|auto>} 選擇語言（{@code auto} = 使用客戶端語言）。
     *
     * @return the command / 指令
     */
    private BrigadierCommand langCommand() {
        return new BrigadierCommand(literal("vlang")
            // All permissions are denied by default: UNDEFINED counts as no permission
            // 所有權限預設不給：未設定（UNDEFINED）視為沒有權限
            .requires(src -> src.hasPermission(Permissions.LANG))
            .executes(ctx -> {
                // "vlang" is the command name shown in the usage hint
                // "vlang" 是用法提示裡顯示的指令名稱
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

    /**
     * {@code /vi18n reload|get|set|reset}: administrator text management on the proxy. The Velocity console
     * has every permission, so it can always use this.
     * <br>{@code /vi18n reload|get|set|reset}：在 proxy 管理文本。Velocity 的 console 擁有所有權限，一定能使用。
     *
     * @return the command / 指令
     */
    private BrigadierCommand adminCommand() {
        return new BrigadierCommand(literal("vi18n")
            .requires(src -> src.hasPermission(Permissions.ADMIN))
            // reload: re-read everything from the database (other servers do not sync automatically)
            // reload：從資料庫重新讀取全部（其他伺服器不會自動同步）
            .then(literal("reload").executes(ctx -> {
                logic.reload(sender(ctx));
                return Command.SINGLE_SUCCESS;
            }))
            .then(literal("get").then(word("namespace").then(word("key").then(localeArg()
                .executes(ctx -> {
                    logic.get(sender(ctx), arg(ctx, "namespace"), arg(ctx, "key"), arg(ctx, "locale"));
                    return Command.SINGLE_SUCCESS;
                })))))
            // greedyString: the text may contain spaces
            // greedyString：文本可以包含空白
            .then(literal("set").then(word("namespace").then(word("key").then(localeArg()
                .then(BrigadierCommand.requiredArgumentBuilder("text", StringArgumentType.greedyString())
                    .executes(ctx -> {
                        logic.set(sender(ctx), arg(ctx, "namespace"), arg(ctx, "key"), arg(ctx, "locale"), arg(ctx, "text"));
                        return Command.SINGLE_SUCCESS;
                    }))))))
            // reset: remove the administrator override, back to the plugin default
            // reset：移除管理員覆寫，恢復插件預設
            .then(literal("reset").then(word("namespace").then(word("key").then(localeArg()
                .executes(ctx -> {
                    logic.reset(sender(ctx), arg(ctx, "namespace"), arg(ctx, "key"), arg(ctx, "locale"));
                    return Command.SINGLE_SUCCESS;
                }))))));
    }
}

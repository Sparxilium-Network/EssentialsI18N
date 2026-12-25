package com.sparxilium.essentialsi18n.paper;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.sparxilium.essentialsi18n.common.Bootstrap;
import com.sparxilium.essentialsi18n.common.I18nService;
import com.sparxilium.essentialsi18n.common.Permissions;
import com.sparxilium.essentialsi18n.common.command.CommandLogic;
import com.sparxilium.essentialsi18n.common.command.Sender;
import com.sparxilium.essentialsi18n.common.storage.TlsUnavailableException;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import java.util.List;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.command.RemoteConsoleCommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.server.ServerLoadEvent;
import org.bukkit.help.HelpTopic;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Folia/Paper entry point: starts the shared {@link I18nService}, publishes the API and registers
 * {@code /lang} and {@code /i18n}. All logic lives in the {@code common} module; this class only adapts Paper.
 * <br>Folia／Paper 進入點：啟動共用的 {@link I18nService}、公開 API，並註冊 {@code /lang} 與 {@code /i18n}。
 * 邏輯都在 {@code common} 模組，這個類別只負責銜接 Paper。
 */
public final class EssentialsI18NPaper extends JavaPlugin implements Listener {
    // Text cache and storage; null while disabled
    // 文本快取與儲存；停用時為 null
    private I18nService i18n;
    // Platform-independent command behaviour (messages, validation, writes)
    // 與平台無關的指令行為（訊息、驗證、寫入）
    private CommandLogic logic;

    /**
     * Starts the service and registers events and commands. Plugins that depend on EssentialsI18N with
     * {@code load: BEFORE} are enabled after this, so they can get the API in their own onEnable.
     * <br>啟動服務並註冊事件與指令。以 {@code load: BEFORE} 相依本插件的插件會在這之後才啟用，
     * 所以它們在自己的 onEnable 就能取得 API。
     */
    @Override
    public void onEnable() {
        try {
            // Reads config.yml, opens storage, loads texts and player languages, then publishes the API.
            // The function supplies the client language of an online player (null when offline).
            // 讀 config.yml、開啟儲存、載入文本與玩家語言，最後公開 API。
            // 傳入的函式提供線上玩家的客戶端語言（不在線時回傳 null）
            i18n = Bootstrap.start(getDataFolder().toPath(), getSLF4JLogger(), uuid -> {
                Player p = Bukkit.getPlayer(uuid);
                return p == null ? null : p.locale();
            });
        } catch (TlsUnavailableException e) {
            // Bootstrap has already logged what is wrong and how to fix it
            // Bootstrap 已經記錄問題與解法
            getServer().getPluginManager().disablePlugin(this);
            return;
        } catch (Exception e) {
            // Invalid config etc.: disable instead of running half-initialised
            // 設定錯誤等：直接停用，不以半初始化的狀態運作
            getSLF4JLogger().error("Failed to start EssentialsI18N", e);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        logic = new CommandLogic(i18n);
        getServer().getPluginManager().registerEvents(this, this);
        // Brigadier commands are registered in the COMMANDS lifecycle event (may fire again on reload)
        // Brigadier 指令在 COMMANDS 生命週期事件裡註冊（reload 時可能再觸發）
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            event.registrar().register(langCommand(), "Choose your language");
            event.registrar().register(adminCommand(), "Manage EssentialsI18N texts");
        });
        getSLF4JLogger().info("EssentialsI18N enabled ({} mode)", i18n.persistent() ? "database" : "memory-only");
    }

    /**
     * Unpublishes the API and waits (up to 10 seconds) for pending database writes.
     * <br>取消公開 API，並等待尚未完成的資料庫寫入（最多 10 秒）。
     */
    @Override
    public void onDisable() {
        Bootstrap.stop(i18n);
        i18n = null;
        getSLF4JLogger().info("EssentialsI18N disabled");
    }

    /**
     * Hides our commands from /help for players without the permission: help does not look at {@code requires(...)}.
     * The topics only exist once the server has finished loading.
     * <br>讓沒有權限的玩家在 /help 看不到本插件的指令：help 不會檢查 {@code requires(...)}。
     * 這些說明項目在伺服器載入完成後才存在。
     *
     * @param event fired after startup and after /reload / 啟動完成與 /reload 後觸發
     */
    @EventHandler
    public void onServerLoad(ServerLoadEvent event) {
        restrictHelp("lang", Permissions.LANG);
        restrictHelp("i18n", Permissions.ADMIN);
    }

    /**
     * Requires a permission to see a command in /help, in both its plain and its {@code essentialsi18n:} form.
     * <br>在 /help 看到某個指令需要權限，包含一般名稱與 {@code essentialsi18n:} 開頭的名稱。
     *
     * @param command    the command name / 指令名稱
     * @param permission the permission node / 權限節點
     */
    private void restrictHelp(String command, String permission) {
        for (String name : List.of("/" + command, "/essentialsi18n:" + command)) {
            HelpTopic topic = getServer().getHelpMap().getHelpTopic(name);
            if (topic != null) {
                topic.amendCanSee(permission);
            }
        }
    }

    /**
     * Before login (off the main thread, blocking is allowed) reloads the player's language,
     * so changes made on the proxy or another backend take effect.
     * <br>登入前（非主執行緒、可阻塞）重新讀取玩家語言，讓 proxy 或其他後端做的變更生效。
     *
     * @param event the pre-login event; skipped when the login was already denied / 登入前事件；登入已被拒絕時略過
     */
    @EventHandler
    public void onPreLogin(AsyncPlayerPreLoginEvent event) {
        if (event.getLoginResult() == AsyncPlayerPreLoginEvent.Result.ALLOWED) {
            i18n.refreshPlayerBlocking(event.getUniqueId());
        }
    }

    /**
     * All permissions are denied by default (OP included). Bukkit's console/RCON only count as OP and do not
     * get {@code default: false} permissions automatically, so the server's own consoles are allowed directly;
     * players and command blocks always need the permission.
     * <br>權限預設全部不給（含 OP）。Bukkit 的 console／RCON 只算 OP、不會自動擁有 default: false 的權限，
     * 因此伺服器管理端直接放行；玩家與指令方塊一律需要授權。
     *
     * @param src        who runs the command / 執行指令的來源
     * @param permission the permission node to check / 要檢查的權限節點
     * @return whether the command is visible and usable / 指令是否可見、可用
     */
    private static boolean allowed(CommandSourceStack src, String permission) {
        CommandSender s = src.getSender();
        return s instanceof ConsoleCommandSender || s instanceof RemoteConsoleCommandSender || s.hasPermission(permission);
    }

    /**
     * Wraps the Paper sender as the platform-independent {@link Sender} used by {@link CommandLogic}.
     * <br>把 Paper 的 sender 包成 {@link CommandLogic} 使用的平台無關 {@link Sender}。
     *
     * @param ctx the command context / 指令上下文
     * @return the wrapped sender; {@code uniqueId()} is null for non-players / 包裝後的 sender；非玩家時 {@code uniqueId()} 為 null
     */
    private static Sender sender(CommandContext<CommandSourceStack> ctx) {
        CommandSender s = ctx.getSource().getSender();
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
    private static String arg(CommandContext<CommandSourceStack> ctx, String name) {
        return StringArgumentType.getString(ctx, name);
    }

    /**
     * A single-word argument (no spaces).
     * <br>單字參數（不含空白）。
     *
     * @param name the argument name / 參數名稱
     * @return the argument builder / 參數建構器
     */
    private static RequiredArgumentBuilder<CommandSourceStack, String> word(String name) {
        return Commands.argument(name, StringArgumentType.word());
    }

    /**
     * The {@code locale} argument, suggesting the languages that currently have texts.
     * <br>{@code locale} 參數，Tab 補全目前有文本的語言。
     *
     * @return the argument builder / 參數建構器
     */
    private RequiredArgumentBuilder<CommandSourceStack, String> localeArg() {
        return word("locale").suggests((ctx, builder) -> {
            i18n.availableLocales().forEach(builder::suggest);
            return builder.buildFuture();
        });
    }

    /**
     * {@code /lang} shows the current language; {@code /lang <locale|auto>} chooses one ({@code auto} = client language).
     * <br>{@code /lang} 顯示目前語言；{@code /lang <語言|auto>} 選擇語言（{@code auto} = 使用客戶端語言）。
     *
     * @return the command node / 指令節點
     */
    private LiteralCommandNode<CommandSourceStack> langCommand() {
        return Commands.literal("lang")
            .requires(src -> allowed(src, Permissions.LANG))
            .executes(ctx -> {
                // "lang" is the command name shown in the usage hint
                // "lang" 是用法提示裡顯示的指令名稱
                logic.showLang(sender(ctx), "lang");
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
                }))
            .build();
    }

    /**
     * {@code /i18n reload|get|set|reset}: administrator text management. {@code set} takes the rest of the
     * line as MiniMessage text.
     * <br>{@code /i18n reload|get|set|reset}：管理員管理文本。{@code set} 把剩下的整行當成 MiniMessage 文本。
     *
     * @return the command node / 指令節點
     */
    private LiteralCommandNode<CommandSourceStack> adminCommand() {
        return Commands.literal("i18n")
            .requires(src -> allowed(src, Permissions.ADMIN))
            // reload: re-read everything from the database (other servers do not sync automatically)
            // reload：從資料庫重新讀取全部（其他伺服器不會自動同步）
            .then(Commands.literal("reload").executes(ctx -> {
                logic.reload(sender(ctx));
                return Command.SINGLE_SUCCESS;
            }))
            .then(Commands.literal("get").then(word("namespace").then(word("key").then(localeArg()
                .executes(ctx -> {
                    logic.get(sender(ctx), arg(ctx, "namespace"), arg(ctx, "key"), arg(ctx, "locale"));
                    return Command.SINGLE_SUCCESS;
                })))))
            // greedyString: the text may contain spaces
            // greedyString：文本可以包含空白
            .then(Commands.literal("set").then(word("namespace").then(word("key").then(localeArg()
                .then(Commands.argument("text", StringArgumentType.greedyString()).executes(ctx -> {
                    logic.set(sender(ctx), arg(ctx, "namespace"), arg(ctx, "key"), arg(ctx, "locale"), arg(ctx, "text"));
                    return Command.SINGLE_SUCCESS;
                }))))))
            // reset: remove the administrator override, back to the plugin default
            // reset：移除管理員覆寫，恢復插件預設
            .then(Commands.literal("reset").then(word("namespace").then(word("key").then(localeArg()
                .executes(ctx -> {
                    logic.reset(sender(ctx), arg(ctx, "namespace"), arg(ctx, "key"), arg(ctx, "locale"));
                    return Command.SINGLE_SUCCESS;
                })))))
            .build();
    }
}

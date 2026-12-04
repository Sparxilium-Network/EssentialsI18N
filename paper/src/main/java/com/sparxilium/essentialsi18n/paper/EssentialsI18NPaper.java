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
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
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
import org.bukkit.plugin.java.JavaPlugin;

public final class EssentialsI18NPaper extends JavaPlugin implements Listener {
    private I18nService i18n;
    private CommandLogic logic;

    @Override
    public void onEnable() {
        try {
            i18n = Bootstrap.start(getDataFolder().toPath(), getSLF4JLogger(), uuid -> {
                Player p = Bukkit.getPlayer(uuid);
                return p == null ? null : p.locale();
            });
        } catch (Exception e) {
            getSLF4JLogger().error("Failed to start EssentialsI18N", e);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        logic = new CommandLogic(i18n);
        getServer().getPluginManager().registerEvents(this, this);
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            event.registrar().register(langCommand(), "Choose your language");
            event.registrar().register(adminCommand(), "Manage EssentialsI18N texts");
        });
        getSLF4JLogger().info("EssentialsI18N enabled ({} mode)", i18n.persistent() ? "database" : "memory-only");
    }

    @Override
    public void onDisable() {
        Bootstrap.stop(i18n);
        i18n = null;
        getSLF4JLogger().info("EssentialsI18N disabled");
    }

    /** 登入前（非主執行緒、可阻塞）重新讀取玩家語言，讓 proxy 或其他後端做的變更生效。 */
    @EventHandler
    public void onPreLogin(AsyncPlayerPreLoginEvent event) {
        if (event.getLoginResult() == AsyncPlayerPreLoginEvent.Result.ALLOWED) {
            i18n.refreshPlayerBlocking(event.getUniqueId());
        }
    }

    /**
     * 權限預設全部不給（含 OP）。Bukkit 的 console／RCON 只算 OP、不會自動擁有 default: false 的權限，
     * 因此伺服器管理端直接放行；玩家與指令方塊一律需要授權。
     */
    private static boolean allowed(CommandSourceStack src, String permission) {
        CommandSender s = src.getSender();
        return s instanceof ConsoleCommandSender || s instanceof RemoteConsoleCommandSender || s.hasPermission(permission);
    }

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

    private static String arg(CommandContext<CommandSourceStack> ctx, String name) {
        return StringArgumentType.getString(ctx, name);
    }

    private static RequiredArgumentBuilder<CommandSourceStack, String> word(String name) {
        return Commands.argument(name, StringArgumentType.word());
    }

    private RequiredArgumentBuilder<CommandSourceStack, String> localeArg() {
        return word("locale").suggests((ctx, builder) -> {
            i18n.availableLocales().forEach(builder::suggest);
            return builder.buildFuture();
        });
    }

    private LiteralCommandNode<CommandSourceStack> langCommand() {
        return Commands.literal("lang")
            .requires(src -> allowed(src, Permissions.LANG))
            .executes(ctx -> {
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

    private LiteralCommandNode<CommandSourceStack> adminCommand() {
        return Commands.literal("i18n")
            .requires(src -> allowed(src, Permissions.ADMIN))
            .then(Commands.literal("reload").executes(ctx -> {
                logic.reload(sender(ctx));
                return Command.SINGLE_SUCCESS;
            }))
            .then(Commands.literal("get").then(word("namespace").then(word("key").then(localeArg()
                .executes(ctx -> {
                    logic.get(sender(ctx), arg(ctx, "namespace"), arg(ctx, "key"), arg(ctx, "locale"));
                    return Command.SINGLE_SUCCESS;
                })))))
            .then(Commands.literal("set").then(word("namespace").then(word("key").then(localeArg()
                .then(Commands.argument("text", StringArgumentType.greedyString()).executes(ctx -> {
                    logic.set(sender(ctx), arg(ctx, "namespace"), arg(ctx, "key"), arg(ctx, "locale"), arg(ctx, "text"));
                    return Command.SINGLE_SUCCESS;
                }))))))
            .then(Commands.literal("reset").then(word("namespace").then(word("key").then(localeArg()
                .executes(ctx -> {
                    logic.reset(sender(ctx), arg(ctx, "namespace"), arg(ctx, "key"), arg(ctx, "locale"));
                    return Command.SINGLE_SUCCESS;
                })))))
            .build();
    }
}

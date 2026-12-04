package com.sparxilium.essentialsi18n.velocity;

import com.google.inject.Inject;
import com.mojang.brigadier.Command;
import com.sparxilium.essentialsi18n.common.BuildConstants;
import com.sparxilium.essentialsi18n.common.Messages;
import com.sparxilium.essentialsi18n.common.Permissions;
import com.velocitypowered.api.command.BrigadierCommand;
import com.velocitypowered.api.command.CommandSource;
import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.proxy.ProxyInitializeEvent;
import com.velocitypowered.api.event.proxy.ProxyShutdownEvent;
import com.velocitypowered.api.permission.Tristate;
import com.velocitypowered.api.plugin.Plugin;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ProxyServer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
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

    @Inject
    public EssentialsI18NVelocity(ProxyServer server, Logger logger) {
        this.server = server;
        this.logger = logger;
    }

    @Subscribe
    public void onProxyInitialize(ProxyInitializeEvent event) {
        logger.info("Hello, world!");
        var manager = server.getCommandManager();
        var command = new BrigadierCommand(
            BrigadierCommand.literalArgumentBuilder("vhello")
                // Velocity 沒有描述檔的 default: true，未設定（UNDEFINED）視為允許，只有明確設為 false 才擋。
                .requires(src -> src.getPermissionValue(Permissions.VHELLO) != Tristate.FALSE)
                .executes(ctx -> {
                    CommandSource source = ctx.getSource();
                    String name = source instanceof Player player ? player.getUsername() : "CONSOLE";
                    source.sendMessage(Component.text(Messages.helloFromProxy(name), NamedTextColor.AQUA));
                    return Command.SINGLE_SUCCESS;
                }));
        manager.register(manager.metaBuilder(command).plugin(this).build(), command);
    }

    @Subscribe
    public void onProxyShutdown(ProxyShutdownEvent event) {
        logger.info("Goodbye, world!");
    }
}

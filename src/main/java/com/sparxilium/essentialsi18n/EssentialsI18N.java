package com.sparxilium.essentialsi18n;

import com.mojang.brigadier.Command;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.plugin.java.JavaPlugin;

public final class EssentialsI18N extends JavaPlugin {
    @Override
    public void onEnable() {
        getLogger().info("Hello, world!");
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            event.registrar().register(
                Commands.literal("hello")
                    .requires(src -> src.getSender().hasPermission("essentialsi18n.hello"))
                    .executes(ctx -> {
                        var sender = ctx.getSource().getSender();
                        sender.sendMessage(Component.text("Hello, " + sender.getName() + "!", NamedTextColor.GREEN));
                        return Command.SINGLE_SUCCESS;
                    })
                    .build(),
                "Say hello");
        });
    }

    @Override
    public void onDisable() {
        getLogger().info("Goodbye, world!");
    }
}

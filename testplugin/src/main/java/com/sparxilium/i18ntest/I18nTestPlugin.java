package com.sparxilium.i18ntest;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.sparxilium.essentialsi18n.api.EssentialsI18NProvider;
import com.sparxilium.essentialsi18n.api.I18n;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import java.util.Map;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * 示範與測試：其他插件如何透過 EssentialsI18N 的 API 註冊並取得多語系文本。
 *
 * <ul>
 *   <li>{@code /i18ntest} — 以玩家語言顯示 welcome</li>
 *   <li>{@code /i18ntest <key>} — 顯示任一 key（例如只有英文的 only-english，測試回退到預設語言）</li>
 *   <li>{@code /i18ntest echo <文字>} — 把玩家輸入當參數代入，測試不會被解析成格式標籤</li>
 * </ul>
 */
public final class I18nTestPlugin extends JavaPlugin {
    private static final String NS = "i18ntest";

    @Override
    public void onEnable() {
        I18n i18n = EssentialsI18NProvider.get();
        i18n.registerDefaults(NS, "en_us", Map.of(
            "welcome", "<gold>Welcome to the I18N test, {0}!",
            "only-english", "<gray>This text only exists in English.",
            "echo", "<yellow>You said: <white>{0}"));
        i18n.registerDefaults(NS, "zh_tw", Map.of(
            "welcome", "<gold>歡迎參加 I18N 測試，{0}！",
            "echo", "<yellow>你說：<white>{0}"));

        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> event.registrar().register(
            Commands.literal("i18ntest")
                .requires(src -> src.getSender().hasPermission("i18ntest.use"))
                .executes(ctx -> show(ctx.getSource().getSender(), "welcome", ctx.getSource().getSender().getName()))
                .then(Commands.literal("echo")
                    .then(Commands.argument("text", StringArgumentType.greedyString())
                        .executes(ctx -> show(ctx.getSource().getSender(), "echo",
                            StringArgumentType.getString(ctx, "text")))))
                .then(Commands.argument("key", StringArgumentType.word())
                    .executes(ctx -> show(ctx.getSource().getSender(), StringArgumentType.getString(ctx, "key"),
                        ctx.getSource().getSender().getName())))
                .build(),
            "Test EssentialsI18N API"));
        getSLF4JLogger().info("Registered i18ntest texts via EssentialsI18N API");
    }

    private static int show(CommandSender sender, String key, Object arg) {
        I18n i18n = EssentialsI18NProvider.get();
        if (sender instanceof Player player) {
            sender.sendMessage(i18n.component(player.getUniqueId(), NS, key, arg));
        } else {
            sender.sendMessage(i18n.component(i18n.defaultLocale(), NS, key, arg));
        }
        return Command.SINGLE_SUCCESS;
    }
}

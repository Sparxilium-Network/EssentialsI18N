package com.sparxilium.i18ntest.typed;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.sparxilium.essentialsi18n.api.EssentialsI18NProvider;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/**
 * /i18ntyped — typed 版（LuckPerms 風格）：{@code TypedMessage.HELLO.send(sender, name)}。
 * 語言檔是 YAML，參數用具名的 {@code {player}}，名稱寫在 {@link TypedMessage} 的常數宣告裡。
 * 只用自己的 namespace（i18ntyped）、語言檔（lang/typed/）與權限（i18ntest.typed），不和其他寫法共用任何東西。
 */
public final class TypedStyleCommand {
    private TypedStyleCommand() {
    }

    /** onEnable 呼叫一次：註冊 lang/typed/*.yml，再檢查 {@link TypedMessage} 的每個 key 都有文本。 */
    public static void init(Class<?> anchor) {
        TypedTexts.init(EssentialsI18NProvider.get().namespace("i18ntyped").registerResources(anchor, "lang/typed"),
            TypedMessage.class);
    }

    public static LiteralCommandNode<CommandSourceStack> create() {
        return Commands.literal("i18ntyped")
            .requires(src -> src.getSender().hasPermission("i18ntest.typed"))
            // /i18ntyped
            .executes(ctx -> {
                var sender = ctx.getSource().getSender();
                // HELLO 是 Args1<String>：只能傳一個 String。寫成 HELLO.send(sender) 或 HELLO.send(sender, 1) 都會編譯失敗
                TypedMessage.HELLO.send(sender, sender.getName());
                return Command.SINGLE_SUCCESS;
            })
            // /i18ntyped menu
            .then(Commands.literal("menu").executes(ctx -> {
                // MENU 是組合訊息：玩家收到「一則」兩行的訊息（json、enum 版是分成兩則送出）
                TypedMessage.MENU.send(ctx.getSource().getSender(), 1, 3);
                return Command.SINGLE_SUCCESS;
            }))
            // /i18ntyped kill <victim>：先轉換、再送出
            .then(Commands.literal("kill")
                .then(Commands.argument("victim", StringArgumentType.word()).executes(ctx -> {
                    String killer = ctx.getSource().getSender().getName();
                    String victim = StringArgumentType.getString(ctx, "victim");
                    for (Player viewer : Bukkit.getOnlinePlayers()) {
                        // ① 轉換：build() 只產生訊息、不送出。KILL 是 Args2<String, String>，
                        //    只要傳值，名稱 killer、victim 已在 TypedMessage 宣告，打不錯
                        Component line = TypedMessage.KILL.build(viewer, killer, victim);
                        // ② 送出
                        viewer.sendMessage(line);
                    }
                    return Command.SINGLE_SUCCESS;
                })))
            .build();
    }
}

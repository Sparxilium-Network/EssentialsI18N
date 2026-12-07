package com.sparxilium.i18ntest.enumstyle;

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
 * /i18nenum — enum 版：{@code Msg.HELLO.send(sender, name)}。語言檔是 YAML，參數用位置 {@code {0}}。
 * 只用自己的 namespace（i18nenum）、語言檔（lang/enum/）與權限（i18ntest.enum），不和其他寫法共用任何東西。
 */
public final class EnumStyleCommand {
    // 只有靜態方法的工具類別：私有建構子避免被 new
    private EnumStyleCommand() {
    }

    /** onEnable 呼叫一次：註冊 lang/enum/*.yml，再交給 {@link Msg} 檢查每個 key 都有文本。 */
    public static void init(Class<?> anchor) {
        // namespace("i18nenum")：key 都在 i18nenum 底下；registerResources 讀本插件 jar 的 lang/enum/*.yml
        Msg.init(EssentialsI18NProvider.get().namespace("i18nenum").registerResources(anchor, "lang/enum"));
    }

    // 回傳指令樹，由 I18nTestPlugin 在 COMMANDS 事件裡註冊
    public static LiteralCommandNode<CommandSourceStack> create() {
        return Commands.literal("i18nenum")
            .requires(src -> src.getSender().hasPermission("i18ntest.enum"))
            // /i18nenum
            .executes(ctx -> {
                var sender = ctx.getSource().getSender();
                // key 用 enum 常數，打成 Msg.HELO 會編譯失敗。參數依序代入 {0}
                Msg.HELLO.send(sender, sender.getName());
                return Command.SINGLE_SUCCESS;
            })
            // /i18nenum menu
            .then(Commands.literal("menu").executes(ctx -> {
                var sender = ctx.getSource().getSender();
                // 沒有參數的訊息
                Msg.MENU_TITLE.send(sender);
                // 兩個參數依序代入 {0}、{1}。但寫成 Msg.MENU_FOOTER.send(sender) 少傳參數也能編譯，
                // 執行時畫面會出現 <arg0>、<arg1>（{0} 先轉成 <arg0> 標籤再代入，沒傳參數時標籤就原樣留著）
                Msg.MENU_FOOTER.send(sender, 1, 3);
                return Command.SINGLE_SUCCESS;
            }))
            // /i18nenum kill <victim>：先轉換、再送出
            .then(Commands.literal("kill")
                .then(Commands.argument("victim", StringArgumentType.word()).executes(ctx -> {
                    String killer = ctx.getSource().getSender().getName();
                    String victim = StringArgumentType.getString(ctx, "victim");
                    for (Player viewer : Bukkit.getOnlinePlayers()) {
                        // ① 轉換：component() 只產生訊息、不送出。killer → {0}、victim → {1}；
                        //    傳反了也能編譯，畫面上兇手和受害者就會對調
                        Component line = Msg.KILL.component(viewer, killer, victim);
                        // ② 送出
                        viewer.sendMessage(line);
                    }
                    return Command.SINGLE_SUCCESS;
                })))
            .build();
    }
}

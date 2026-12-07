package com.sparxilium.i18ntest.enumstyle;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;

/** /i18nenum — 方案 B 的寫法：{@code Msg.HELLO.send(sender, name)}。 */
public final class EnumStyleCommand {
    // 只有靜態方法的工具類別：私有建構子避免被 new
    private EnumStyleCommand() {
    }

    // 回傳指令樹，由 I18nTestPlugin 在 COMMANDS 事件裡註冊
    public static LiteralCommandNode<CommandSourceStack> create() {
        return Commands.literal("i18nenum")
            // 與 /i18ntest 共用同一個權限
            .requires(src -> src.getSender().hasPermission("i18ntest.use"))
            // /i18nenum
            .executes(ctx -> {
                var sender = ctx.getSource().getSender();
                // 與方案 A 的 msg.send(sender, "hello", name) 結果完全相同，只是 key 改用 enum 常數
                Msg.HELLO.send(sender, sender.getName());
                return Command.SINGLE_SUCCESS;
            })
            // /i18nenum menu
            .then(Commands.literal("menu").executes(ctx -> {
                var sender = ctx.getSource().getSender();
                // 沒有參數的訊息
                Msg.MENU_TITLE.send(sender);
                // 兩個參數；但寫成 Msg.MENU_FOOTER.send(sender) 少傳參數也能編譯，執行時畫面會出現 <arg0>、<arg1>
                // （EssentialsI18N 先把 {0} 轉成 <arg0> 標籤再代入，沒傳參數時標籤就原樣留著）
                Msg.MENU_FOOTER.send(sender, 1, 3);
                return Command.SINGLE_SUCCESS;
            }))
            .build();
    }
}

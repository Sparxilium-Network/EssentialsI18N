package com.sparxilium.i18ntest.jsonstyle;

// Brigadier：Minecraft 的指令框架。Command.SINGLE_SUCCESS 是「指令成功」的回傳值（1）
import com.mojang.brigadier.Command;
// 指令參數型別：word() = 一個不含空白的字
import com.mojang.brigadier.arguments.StringArgumentType;
// 指令樹的根節點型別；register() 需要它
import com.mojang.brigadier.tree.LiteralCommandNode;
// 具名參數：Arg.of("player", 值) 代入語言檔裡的 {player}
import com.sparxilium.essentialsi18n.api.Arg;
// EssentialsI18N 的入口：取得 I18n 服務
import com.sparxilium.essentialsi18n.api.EssentialsI18NProvider;
// 綁定 namespace 的文本介面：之後呼叫都不用再傳 namespace
import com.sparxilium.essentialsi18n.api.Messages;
// Paper 的 Brigadier 指令 API
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/**
 * /i18njson — JSON 版：{@code Messages} 加字串 key，語言檔是 JSON，參數用具名的 {@code {player}}。
 * 只用自己的 namespace（i18njson）、語言檔（lang/json/）與權限（i18ntest.json），不和其他寫法共用任何東西。
 *
 * <pre>{@code
 * msg.send(sender, "hello", Arg.of("player", name));
 * }</pre>
 */
public final class JsonStyleCommand {
    // init 設定一次，指令執行時重複使用。volatile：init 在主執行緒設定，指令可能在 Folia 的區域執行緒讀取
    private static volatile Messages msg;

    // 只有靜態方法的工具類別：私有建構子避免被 new
    private JsonStyleCommand() {
    }

    /**
     * onEnable 呼叫一次。
     *
     * @param anchor 插件 jar 內的任一類別，用來找到 jar 讀語言檔
     */
    public static void init(Class<?> anchor) {
        // ① 取得 EssentialsI18N 的服務（paper-plugin.yml 設了 load: BEFORE，一定拿得到）
        // ② namespace("i18njson")：之後所有 key 都在 i18njson 底下，例如 i18njson:hello
        // ③ registerResources(anchor, "lang/json")：打開 anchor 所在的 jar（本插件），
        //    讀取 lang/json/ 底下所有檔名是語言代碼的 .json（en_us.json、zh_tw.json），註冊為預設文本。
        //    管理員用 /i18n set 覆寫過的文本不會被蓋掉。
        msg = EssentialsI18NProvider.get().namespace("i18njson").registerResources(anchor, "lang/json");
    }

    // 回傳指令樹，由 I18nTestPlugin 在 COMMANDS 事件裡註冊
    public static LiteralCommandNode<CommandSourceStack> create() {
        // literal("i18njson") = 指令名稱 /i18njson
        return Commands.literal("i18njson")
            // requires：沒有權限的人看不到、也打不了這個指令（Tab 補全也不會出現）
            .requires(src -> src.getSender().hasPermission("i18ntest.json"))
            // executes：輸入 /i18njson（不加參數）時執行
            .executes(ctx -> {
                // 執行指令的人：玩家、console 或指令方塊。它們都是 Adventure 的 Audience，可以直接傳給 send
                var sender = ctx.getSource().getSender();
                // send 會：判斷 sender 的語言（玩家：/lang 自選 → 客戶端語言 → 伺服器預設；console：伺服器預設）
                //         → 取出該語言的 i18njson:hello（沒有該語言就用預設語言）
                //         → 把 {player} 換成玩家名稱（當純文字代入，名稱裡的 <red> 不會被當成格式）
                //         → 送出
                // key 打錯（例如 "helo"）要到執行時才發現：畫面顯示 i18njson:helo
                msg.send(sender, "hello", Arg.of("player", sender.getName()));
                return Command.SINGLE_SUCCESS;
            })
            // then(literal("menu"))：子指令 /i18njson menu
            .then(Commands.literal("menu").executes(ctx -> {
                var sender = ctx.getSource().getSender();
                // menu.title：JSON 裡直接寫成平面的點號 key
                msg.send(sender, "menu.title");
                // 具名參數代入 {page}、{total}：「第 1 頁，共 3 頁」。
                // 名稱打錯（例如 "pgae"）也能編譯，畫面會原樣顯示 {page}
                msg.send(sender, "menu.footer", Arg.of("page", 1), Arg.of("total", 3));
                return Command.SINGLE_SUCCESS;
            }))
            // /i18njson kill <victim>：不真的殺人，只示範「先轉換成 Component，再送出」
            .then(Commands.literal("kill")
                // argument("victim", word())：讀一個字，存成名為 victim 的參數
                .then(Commands.argument("victim", StringArgumentType.word()).executes(ctx -> {
                    String killer = ctx.getSource().getSender().getName();
                    String victim = StringArgumentType.getString(ctx, "victim");
                    // 每個玩家的語言不同，所以「轉換」要在迴圈裡、針對每個收件人各做一次
                    for (Player viewer : Bukkit.getOnlinePlayers()) {
                        // ① 轉換：依 viewer 的語言取 kill 文本，代入 {killer}、{victim}，得到帶顏色的 Component。
                        //    英文是「killer killed victim」，中文是「victim 被 killer 殺死了」，
                        //    順序不同也不會錯，因為是用名稱對應，不是用位置。
                        Component line = msg.component(viewer, "kill", Arg.of("killer", killer), Arg.of("victim", victim));
                        // ② 送出：此時 line 已是完整訊息，可以再加工（例如加前綴、記錄）後才送
                        viewer.sendMessage(line);
                    }
                    return Command.SINGLE_SUCCESS;
                })))
            // build()：把上面的設定建成指令節點，交給 register()
            .build();
    }
}

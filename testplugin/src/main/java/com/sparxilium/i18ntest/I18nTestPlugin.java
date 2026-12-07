package com.sparxilium.i18ntest;

// Brigadier：Minecraft 的指令框架。Command.SINGLE_SUCCESS 是「指令成功」的回傳值（1）
import com.mojang.brigadier.Command;
// 指令樹的根節點型別；register() 需要它
import com.mojang.brigadier.tree.LiteralCommandNode;
// EssentialsI18N 的入口：取得 I18n 服務
import com.sparxilium.essentialsi18n.api.EssentialsI18NProvider;
// 綁定 namespace 的文本介面：之後呼叫都不用再傳 "i18ntest"
import com.sparxilium.essentialsi18n.api.Messages;
// 方案 B（enum）的指令與 key 清單
import com.sparxilium.i18ntest.enumstyle.EnumStyleCommand;
import com.sparxilium.i18ntest.enumstyle.Msg;
// 方案 F（LuckPerms 風格）的指令、訊息常數與初始化工具
import com.sparxilium.i18ntest.typed.TestMessage;
import com.sparxilium.i18ntest.typed.TypedStyleCommand;
import com.sparxilium.i18ntest.typed.TypedTexts;
// Paper 的 Brigadier 指令 API
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
// Paper 的生命週期事件：用來在正確的時機註冊指令
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * 示範：其他插件如何透過 EssentialsI18N 的 API 註冊並送出多語系文本。
 * 文本放在 jar 內的 {@code lang/<語言代碼>.yml}。
 *
 * <p>同樣的功能以三種寫法提供，方便比較：
 * <ul>
 *   <li>{@code /i18ntest}（方案 A，{@link Messages} 加字串 key）</li>
 *   <li>{@code /i18nenum}（方案 B，enum 列出 key）</li>
 *   <li>{@code /i18ntyped}（方案 F，LuckPerms 風格的型別化常數）</li>
 * </ul>
 * 每個指令不加參數時顯示「Hello world, 玩家名稱!」，加 {@code menu} 顯示選單標題與頁尾（巢狀 key、兩個參數）。
 */
public final class I18nTestPlugin extends JavaPlugin {
    // 存成欄位：onEnable 取得一次，指令執行時重複使用（Messages 可在任何執行緒呼叫）
    private Messages msg;

    @Override
    public void onEnable() {
        // ① 取得 EssentialsI18N 的服務。paper-plugin.yml 設了 load: BEFORE，
        //    所以 EssentialsI18N 一定比本插件先啟用，這裡不會拿到 null（拿不到時會拋出例外）。
        // ② namespace("i18ntest")：之後所有 key 都在 i18ntest 底下，例如 i18ntest:hello。
        // ③ registerResources(getClass(), "lang")：打開「getClass() 所在的 jar」（也就是本插件的 jar），
        //    找出 lang/ 底下所有檔名是語言代碼的 .yml（en_us.yml、zh_tw.yml），逐一註冊為預設文本。
        //    管理員用 /i18n set 覆寫過的文本不會被蓋掉。
        msg = EssentialsI18NProvider.get().namespace("i18ntest").registerResources(getClass(), "lang");

        // 方案 B：把 msg 交給 enum，並檢查 enum 裡每個 key 在預設語言都有文本；缺 key 會拋例外，插件啟用失敗
        Msg.init(msg);
        // 方案 F：同上，但要傳入宣告常數的類別，讓它先載入類別、收集所有 key 再檢查
        TypedTexts.init(msg, TestMessage.class);
        getSLF4JLogger().info("Registered i18ntest texts via EssentialsI18N API");

        // Paper 的新指令註冊方式：在 COMMANDS 生命週期事件裡註冊 Brigadier 指令。
        // 這個事件可能觸發不只一次（例如 /minecraft:reload），所以指令要在事件裡建立，不能只建一次存起來。
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            // register(指令樹, 說明文字)：說明會顯示在 /help
            event.registrar().register(command(), "I18N API style A: Messages");
            event.registrar().register(EnumStyleCommand.create(), "I18N API style B: enum keys");
            event.registrar().register(TypedStyleCommand.create(), "I18N API style F: typed constants");
        });
    }

    /** 方案 A：{@code msg.send(sender, "key", 參數…)}。 */
    private LiteralCommandNode<CommandSourceStack> command() {
        // literal("i18ntest") = 指令名稱 /i18ntest
        return Commands.literal("i18ntest")
            // requires：沒有權限的人看不到、也打不了這個指令（Tab 補全也不會出現）。
            // i18ntest.use 在 paper-plugin.yml 設成 default: false，連 OP 都要另外給權限。
            .requires(src -> src.getSender().hasPermission("i18ntest.use"))
            // executes：輸入 /i18ntest（不加參數）時執行
            .executes(ctx -> {
                // 執行指令的人：玩家、console 或指令方塊。它們都是 Adventure 的 Audience，可以直接傳給 send
                var sender = ctx.getSource().getSender();
                // send 會：判斷 sender 的語言（玩家：/lang 自選 → 客戶端語言 → 伺服器預設；console：伺服器預設）
                //         → 取出該語言的 i18ntest:hello（沒有該語言就用預設語言）
                //         → 把 {0} 換成玩家名稱（當純文字代入，玩家名稱裡的 <red> 不會被當成格式）
                //         → 送出
                msg.send(sender, "hello", sender.getName());
                return Command.SINGLE_SUCCESS;
            })
            // then(literal("menu"))：子指令 /i18ntest menu
            .then(Commands.literal("menu").executes(ctx -> {
                var sender = ctx.getSource().getSender();
                // menu.title 是 YAML 裡巢狀寫法 menu: { title: ... } 接成的 key
                msg.send(sender, "menu.title");
                // 兩個參數依序代入 {0}、{1}：「第 1 頁，共 3 頁」
                msg.send(sender, "menu.footer", 1, 3);
                return Command.SINGLE_SUCCESS;
            }))
            // build()：把上面的設定建成指令節點，交給 register()
            .build();
    }
}

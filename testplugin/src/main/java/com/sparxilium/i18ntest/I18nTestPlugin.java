package com.sparxilium.i18ntest;

// 三種寫法各自一個 package，彼此不共用任何類別、namespace、語言檔或權限
import com.sparxilium.i18ntest.enumstyle.EnumStyleCommand;
import com.sparxilium.i18ntest.jsonstyle.JsonStyleCommand;
import com.sparxilium.i18ntest.typed.TypedStyleCommand;
// Paper 的生命週期事件：用來在正確的時機註冊指令
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * 示範：其他插件如何透過 EssentialsI18N 的 API 註冊並送出多語系文本。
 * 這個類別只負責把三種寫法接上 Paper，每種寫法完全獨立，可以單獨比較：
 *
 * <table>
 *   <tr><th>指令</th><th>package</th><th>namespace</th><th>語言檔</th><th>參數</th><th>權限</th></tr>
 *   <tr><td>/i18njson</td><td>jsonstyle</td><td>i18njson</td><td>lang/json/*.json</td><td>{@code {player}}，Arg.of</td><td>i18ntest.json</td></tr>
 *   <tr><td>/i18nenum</td><td>enumstyle</td><td>i18nenum</td><td>lang/enum/*.yml</td><td>{@code {0}}，依位置</td><td>i18ntest.enum</td></tr>
 *   <tr><td>/i18ntyped</td><td>typed</td><td>i18ntyped</td><td>lang/typed/*.yml</td><td>{@code {player}}，名稱在常數宣告</td><td>i18ntest.typed</td></tr>
 * </table>
 *
 * 每個指令：不加參數顯示「Hello world, 玩家名稱!」；{@code menu} 顯示選單標題與頁尾；
 * {@code kill <名稱>} 向所有線上玩家廣播「你 殺死了 名稱」（先轉換、再送出）。
 */
public final class I18nTestPlugin extends JavaPlugin {
    @Override
    public void onEnable() {
        // 各自註冊自己的語言檔並檢查 key。getClass()：本插件 jar 內的類別，用來找到 jar 讀語言檔。
        // 任何一個缺 key 或語言檔格式錯誤都會拋出例外，插件啟用失敗（開服時就會發現）。
        JsonStyleCommand.init(getClass());
        EnumStyleCommand.init(getClass());
        TypedStyleCommand.init(getClass());
        getSLF4JLogger().info("Registered i18njson, i18nenum and i18ntyped texts via EssentialsI18N API");

        // Paper 的新指令註冊方式：在 COMMANDS 生命週期事件裡註冊 Brigadier 指令。
        // 這個事件可能觸發不只一次（例如 /minecraft:reload），所以指令要在事件裡建立，不能只建一次存起來。
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            // register(指令樹, 說明文字)：說明會顯示在 /help
            event.registrar().register(JsonStyleCommand.create(), "I18N API: JSON + named arguments");
            event.registrar().register(EnumStyleCommand.create(), "I18N API: enum keys + positional arguments");
            event.registrar().register(TypedStyleCommand.create(), "I18N API: typed constants (LuckPerms style)");
        });
    }
}

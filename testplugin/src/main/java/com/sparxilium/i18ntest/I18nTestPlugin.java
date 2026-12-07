package com.sparxilium.i18ntest;

import com.sparxilium.i18ntest.killfeed.KillFeed;
import com.sparxilium.i18ntest.servermenu.ServerMenu;
// Paper 的生命週期事件：用來在正確的時機註冊指令
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * 示範：其他插件如何透過 EssentialsI18N 的 API 做出多語系功能。兩個範例完全獨立（各自的 package、namespace、語言檔、權限）：
 *
 * <table>
 *   <tr><th>範例</th><th>指令</th><th>寫法</th><th>語言檔</th><th>權限</th></tr>
 *   <tr><td>{@link KillFeed} 擊殺公告</td><td>/json-killplayer &lt;玩家&gt;</td>
 *       <td>Messages＋字串 key，具名參數 {@code {killer}}</td><td>lang/killfeed/*.json</td><td>i18ntest.killplayer</td></tr>
 *   <tr><td>{@link ServerMenu} 伺服器選單</td><td>/enum-menu</td>
 *       <td>enum 列出 key，位置參數 {@code {0}}</td><td>lang/servermenu/*.yml</td><td>i18ntest.menu</td></tr>
 * </table>
 */
public final class I18nTestPlugin extends JavaPlugin {
    @Override
    public void onEnable() {
        // 各自註冊語言檔。缺 key 或語言檔格式錯誤都會拋出例外，插件啟用失敗（開服時就會發現）
        KillFeed killFeed = new KillFeed(this);
        ServerMenu serverMenu = new ServerMenu(this);
        // 兩個範例都要監聽事件：死亡訊息、選單點擊
        getServer().getPluginManager().registerEvents(killFeed, this);
        getServer().getPluginManager().registerEvents(serverMenu, this);

        // Paper 的新指令註冊方式：在 COMMANDS 生命週期事件裡註冊 Brigadier 指令。
        // 這個事件可能觸發不只一次（例如 /minecraft:reload），所以指令要在事件裡建立
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            event.registrar().register(killFeed.command(), "Kill a player (multilingual kill feed example, JSON)");
            event.registrar().register(serverMenu.command(), "Open the server menu (multilingual GUI example, enum)");
        });
    }
}

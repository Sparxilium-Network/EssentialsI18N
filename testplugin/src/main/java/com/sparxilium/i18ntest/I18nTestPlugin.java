package com.sparxilium.i18ntest;

import com.sparxilium.i18ntest.enums.EnumHeal;
import com.sparxilium.i18ntest.enums.EnumKill;
import com.sparxilium.i18ntest.enums.EnumMenu;
import com.sparxilium.i18ntest.enums.EnumPing;
import com.sparxilium.i18ntest.json.JsonHeal;
import com.sparxilium.i18ntest.json.JsonKill;
import com.sparxilium.i18ntest.json.JsonMenu;
import com.sparxilium.i18ntest.json.JsonPing;
// Paper lifecycle events: used to register commands at the right time
// Paper 的生命週期事件：用來在正確的時機註冊指令
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * EssentialsI18N API examples. Every feature comes in two styles; each command is a single file that shares
 * nothing with the others (its own class, language folder, namespace and permission), so one file shows
 * everything about that command.
 * <br>EssentialsI18N API 範例。同一個功能各有兩種寫法，每個指令一個檔案，彼此不共用任何東西
 * （各自的類別、語言檔資料夾、namespace、權限），打開一個檔案就能看到那個指令的完整寫法。
 *
 * <table>
 *   <caption>Commands / 指令</caption>
 *   <tr><th>Feature / 功能</th><th>JSON style (json/)</th><th>enum style (enums/)</th></tr>
 *   <tr><td>Kill a player + multilingual death message / 殺死玩家＋多語系死亡公告</td>
 *       <td>/json-kill &lt;player&gt;</td><td>/enum-kill &lt;player&gt;</td></tr>
 *   <tr><td>Heal yourself or a player / 治療自己或別人</td><td>/json-heal [player]</td><td>/enum-heal [player]</td></tr>
 *   <tr><td>Show latency / 顯示延遲</td><td>/json-ping [player]</td><td>/enum-ping [player]</td></tr>
 *   <tr><td>Chest menu / 箱子選單</td><td>/json-menu</td><td>/enum-menu</td></tr>
 * </table>
 *
 * <ul>
 *   <li>JSON style: language files {@code lang/json-xxx/*.json}, keys are plain strings, named arguments
 *       {@code {player}} ({@code Arg.of}).
 *       <br>JSON 寫法：語言檔 {@code lang/json-xxx/*.json}，key 直接寫字串，參數具名 {@code {player}}（{@code Arg.of}）。</li>
 *   <li>enum style: language files {@code lang/enum-xxx/*.yml}, keys listed in an enum (typos fail to compile,
 *       checked at startup), positional arguments {@code {0}}.
 *       <br>enum 寫法：語言檔 {@code lang/enum-xxx/*.yml}，key 列在 enum（打錯會編譯失敗、啟動時檢查），參數依位置 {@code {0}}。</li>
 * </ul>
 */
public final class I18nTestPlugin extends JavaPlugin {
    @Override
    public void onEnable() {
        // Each command registers its own language files. A missing key or a malformed file throws,
        // so the plugin fails to enable (caught at startup).
        // 每個指令自己註冊語言檔。缺 key 或語言檔格式錯誤都會拋出例外，插件啟用失敗（開服時就會發現）
        JsonKill jsonKill = new JsonKill(this);
        JsonHeal jsonHeal = new JsonHeal(this);
        JsonPing jsonPing = new JsonPing(this);
        JsonMenu jsonMenu = new JsonMenu(this);
        EnumKill enumKill = new EnumKill(this);
        EnumHeal enumHeal = new EnumHeal(this);
        EnumPing enumPing = new EnumPing(this);
        EnumMenu enumMenu = new EnumMenu(this);

        // Those that listen to events: death messages and menu clicks
        // 需要監聽事件的：死亡公告、選單點擊
        var events = getServer().getPluginManager();
        events.registerEvents(jsonKill, this);
        events.registerEvents(jsonMenu, this);
        events.registerEvents(enumKill, this);
        events.registerEvents(enumMenu, this);

        // Paper's way of registering Brigadier commands: inside the COMMANDS lifecycle event.
        // The event may fire more than once (e.g. /minecraft:reload), so commands are built inside it.
        // Paper 的新指令註冊方式：在 COMMANDS 生命週期事件裡註冊 Brigadier 指令。
        // 這個事件可能觸發不只一次（例如 /minecraft:reload），所以指令要在事件裡建立
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            var commands = event.registrar();
            commands.register(jsonKill.command(), "Kill a player (JSON example)");
            commands.register(jsonHeal.command(), "Heal yourself or a player (JSON example)");
            commands.register(jsonPing.command(), "Show ping (JSON example)");
            commands.register(jsonMenu.command(), "Open the server menu (JSON example)");
            commands.register(enumKill.command(), "Kill a player (enum example)");
            commands.register(enumHeal.command(), "Heal yourself or a player (enum example)");
            commands.register(enumPing.command(), "Show ping (enum example)");
            commands.register(enumMenu.command(), "Open the server menu (enum example)");
        });
    }
}

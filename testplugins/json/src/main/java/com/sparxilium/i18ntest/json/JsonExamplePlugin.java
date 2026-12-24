package com.sparxilium.i18ntest.json;

import com.sparxilium.essentialsi18n.api.EssentialsI18NProvider;
import com.sparxilium.essentialsi18n.api.Messages;
// Paper lifecycle events: used to register commands at the right time
// Paper 的生命週期事件：用來在正確的時機註冊指令
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * I18NTest-Json: EssentialsI18N API example plugin, JSON style.
 * <br>I18NTest-Json：EssentialsI18N API 範例插件，JSON 寫法。
 *
 * <ul>
 *   <li>One namespace {@code i18ntest-json} for the whole plugin; language files {@code lang/<locale>.json},
 *       grouped by command with nested objects ({@code "kill": {"done": ...}} is the key {@code kill.done}).
 *       <br>整個插件一個 namespace {@code i18ntest-json}；語言檔 {@code lang/<語言>.json}，
 *       用巢狀物件依指令分組（{@code "kill": {"done": ...}} 就是 key {@code kill.done}）。</li>
 *   <li>Keys are plain strings at the call site; arguments are named ({@code {player}}) and filled with
 *       {@code Arg.of("player", value)}, so translations may reorder them freely. The API escapes the values.
 *       <br>key 在呼叫處直接寫字串；參數是具名的（{@code {player}}），用 {@code Arg.of("player", 值)} 代入，
 *       翻譯可以自由調換順序。值由 API 自動跳脫。</li>
 *   <li>Shared inside the plugin: the {@link Messages} created here, {@link Actions} (healing, ping key) and the
 *       {@code common.*} texts. The heal command and the menu's heal button use the same code and the same text.
 *       <br>插件內共用：這裡建立的 {@link Messages}、{@link Actions}（治療、延遲 key）與 {@code common.*} 文本。
 *       治療指令和選單的治療按鈕用同一段程式、同一則文本。</li>
 * </ul>
 *
 * <table>
 *   <caption>Commands / 指令</caption>
 *   <tr><th>Command / 指令</th><th>Permission / 權限</th><th>Class / 類別</th></tr>
 *   <tr><td>/json-kill &lt;player&gt;</td><td>i18ntest.json.kill</td><td>{@link KillCommand}</td></tr>
 *   <tr><td>/json-heal [player]</td><td>i18ntest.json.heal</td><td>{@link HealCommand}</td></tr>
 *   <tr><td>/json-ping [player]</td><td>i18ntest.json.ping</td><td>{@link PingCommand}</td></tr>
 *   <tr><td>/json-menu</td><td>i18ntest.json.menu</td><td>{@link MenuCommand}</td></tr>
 * </table>
 * The same features in the other styles: plugins I18NTest-Enum and I18NTest-Replace.
 * <br>同樣的功能用其他寫法：插件 I18NTest-Enum 與 I18NTest-Replace。
 */
public final class JsonExamplePlugin extends JavaPlugin {
    /**
     * Created by Paper. / 由 Paper 建立。
     */
    public JsonExamplePlugin() {
    }

    @Override
    public void onEnable() {
        // One namespace for the whole plugin; every .json in lang/ of this jar becomes the default texts.
        // A malformed file throws, so the plugin fails to enable (caught at startup).
        // 整個插件一個 namespace；本 jar 內 lang/ 的所有 .json 註冊為預設文本。格式錯誤會拋出例外，插件啟用失敗
        Messages msg = EssentialsI18NProvider.get().namespace("i18ntest-json")
            .registerResources(getClass(), "lang");

        // Every command gets the same Messages
        // 每個指令拿到同一個 Messages
        KillCommand kill = new KillCommand(this, msg);
        HealCommand heal = new HealCommand(this, msg);
        PingCommand ping = new PingCommand(msg);
        MenuCommand menu = new MenuCommand(msg);

        // Those that listen to events: death messages and menu clicks
        // 需要監聽事件的：死亡公告、選單點擊
        getServer().getPluginManager().registerEvents(kill, this);
        getServer().getPluginManager().registerEvents(menu, this);

        // Brigadier commands are registered inside the COMMANDS lifecycle event (it may fire more than once)
        // Brigadier 指令在 COMMANDS 生命週期事件裡註冊（這個事件可能觸發不只一次）
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            var commands = event.registrar();
            commands.register(kill.command(), "Kill a player (JSON example)");
            commands.register(heal.command(), "Heal yourself or a player (JSON example)");
            commands.register(ping.command(), "Show ping (JSON example)");
            commands.register(menu.command(), "Open the server menu (JSON example)");
        });
    }
}

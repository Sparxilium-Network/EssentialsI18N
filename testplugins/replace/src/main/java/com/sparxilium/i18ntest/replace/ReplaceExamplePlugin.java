package com.sparxilium.i18ntest.replace;

import com.sparxilium.essentialsi18n.api.EssentialsI18NProvider;
// Paper lifecycle events: used to register commands at the right time
// Paper 的生命週期事件：用來在正確的時機註冊指令
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * I18NTest-Replace: EssentialsI18N API example plugin, replace style.
 * <br>I18NTest-Replace：EssentialsI18N API 範例插件，replace 寫法。
 *
 * <ul>
 *   <li>One namespace {@code i18ntest-replace}; language files {@code lang/<locale>.json} with placeholders like
 *       {@code <player_1>}.
 *       <br>一個 namespace {@code i18ntest-replace}；語言檔 {@code lang/<語言>.json}，佔位符寫成 {@code <player_1>}。</li>
 *   <li>Each message: get the raw text with {@link Texts#get}, then send it with {@code sendRichMessage}
 *       and the {@link Texts#value} of every placeholder. The same "get a string, replace, send" habit as plugins with hard-coded texts.
 *       <br>每則訊息：用 {@link Texts#get} 取原始文字，再用 {@code sendRichMessage} 連同每個佔位符的 {@link Texts#value} 送出。
 *       和寫死文字的插件一樣是「取字串 → replace → 送出」。</li>
 *   <li>The plugin, not the API, fills in the values; never with {@code String.replace}, see {@link Texts#value}. A
 *       broadcast has to loop over every receiver, because each one needs their own language before replacing.
 *       <br>值由插件自己代入，不是 API；不要用 {@code String.replace}，原因見 {@link Texts#value}。廣播也要逐一處理每個接收者，
 *       因為每個人都要先取自己語言的文字再 replace。</li>
 *   <li>Shared inside the plugin: {@link Texts} and {@link Actions}. The heal command and the menu's heal button use
 *       the same code and the same text.
 *       <br>插件內共用：{@link Texts} 與 {@link Actions}。治療指令和選單的治療按鈕用同一段程式、同一則文本。</li>
 * </ul>
 *
 * <table>
 *   <caption>Commands / 指令</caption>
 *   <tr><th>Command / 指令</th><th>Permission / 權限</th><th>Class / 類別</th></tr>
 *   <tr><td>/replace-kill &lt;player&gt;</td><td>i18ntest.replace.kill</td><td>{@link KillCommand}</td></tr>
 *   <tr><td>/replace-heal [player]</td><td>i18ntest.replace.heal</td><td>{@link HealCommand}</td></tr>
 *   <tr><td>/replace-ping [player]</td><td>i18ntest.replace.ping</td><td>{@link PingCommand}</td></tr>
 *   <tr><td>/replace-menu</td><td>i18ntest.replace.menu</td><td>{@link MenuCommand}</td></tr>
 * </table>
 * The same features in the other styles: plugins I18NTest-Json and I18NTest-Enum.
 * <br>同樣的功能用其他寫法：插件 I18NTest-Json 與 I18NTest-Enum。
 */
public final class ReplaceExamplePlugin extends JavaPlugin {
    /**
     * Created by Paper. / 由 Paper 建立。
     */
    public ReplaceExamplePlugin() {
    }

    @Override
    public void onEnable() {
        // One namespace for the whole plugin; every .json in lang/ of this jar becomes the default texts
        // 整個插件一個 namespace；本 jar 內 lang/ 的所有 .json 註冊為預設文本
        Texts texts = new Texts(EssentialsI18NProvider.get().namespace("i18ntest-replace")
            .registerResources(getClass(), "lang"));

        KillCommand kill = new KillCommand(this, texts);
        HealCommand heal = new HealCommand(this, texts);
        PingCommand ping = new PingCommand(texts);
        MenuCommand menu = new MenuCommand(texts);

        // Those that listen to events: death messages and menu clicks
        // 需要監聽事件的：死亡公告、選單點擊
        getServer().getPluginManager().registerEvents(kill, this);
        getServer().getPluginManager().registerEvents(menu, this);

        // Brigadier commands are registered inside the COMMANDS lifecycle event (it may fire more than once)
        // Brigadier 指令在 COMMANDS 生命週期事件裡註冊（這個事件可能觸發不只一次）
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            var commands = event.registrar();
            commands.register(kill.command(), "Kill a player (replace example)");
            commands.register(heal.command(), "Heal yourself or a player (replace example)");
            commands.register(ping.command(), "Show ping (replace example)");
            commands.register(menu.command(), "Open the server menu (replace example)");
        });
    }
}

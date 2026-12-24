package com.sparxilium.i18ntest.enums;

import com.sparxilium.essentialsi18n.api.EssentialsI18NProvider;
// Paper lifecycle events: used to register commands at the right time
// Paper 的生命週期事件：用來在正確的時機註冊指令
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * I18NTest-Enum: EssentialsI18N API example plugin, enum style.
 * <br>I18NTest-Enum：EssentialsI18N API 範例插件，enum 寫法。
 *
 * <ul>
 *   <li>One namespace {@code i18ntest-enum} for the whole plugin; language files {@code lang/<locale>.yml}
 *       (YAML allows comments, used to explain {@code {0}}, {@code {1}}).
 *       <br>整個插件一個 namespace {@code i18ntest-enum}；語言檔 {@code lang/<語言>.yml}
 *       （YAML 可寫註解，用來說明 {@code {0}}、{@code {1}}）。</li>
 *   <li>Every key is a constant of {@link Msg}, shared by all commands: IDE completion, "find usages", and a
 *       missing text stops the plugin at startup.
 *       <br>每個 key 都是 {@link Msg} 的常數，所有指令共用：IDE 補全、找使用處，漏寫文本開服就失敗。</li>
 *   <li>Shared inside the plugin: {@link Msg} and {@link Actions} (healing, ping text). The heal command and the
 *       menu's heal button use the same code and {@link Msg#HEAL_SELF}.
 *       <br>插件內共用：{@link Msg} 與 {@link Actions}（治療、延遲文本）。治療指令和選單的治療按鈕用同一段程式
 *       與 {@link Msg#HEAL_SELF}。</li>
 * </ul>
 *
 * <table>
 *   <caption>Commands / 指令</caption>
 *   <tr><th>Command / 指令</th><th>Permission / 權限</th><th>Class / 類別</th></tr>
 *   <tr><td>/enum-kill &lt;player&gt;</td><td>i18ntest.enum.kill</td><td>{@link KillCommand}</td></tr>
 *   <tr><td>/enum-heal [player]</td><td>i18ntest.enum.heal</td><td>{@link HealCommand}</td></tr>
 *   <tr><td>/enum-ping [player]</td><td>i18ntest.enum.ping</td><td>{@link PingCommand}</td></tr>
 *   <tr><td>/enum-menu</td><td>i18ntest.enum.menu</td><td>{@link MenuCommand}</td></tr>
 * </table>
 * The same features in the other styles: plugins I18NTest-Json and I18NTest-Replace.
 * <br>同樣的功能用其他寫法：插件 I18NTest-Json 與 I18NTest-Replace。
 */
public final class EnumExamplePlugin extends JavaPlugin {
    /**
     * Created by Paper. / 由 Paper 建立。
     */
    public EnumExamplePlugin() {
    }

    @Override
    public void onEnable() {
        // Register lang/*.yml, then check every Msg key; a missing one throws and the plugin fails to enable
        // 註冊 lang/*.yml，再檢查 Msg 的每個 key；缺一個就拋出例外，插件啟用失敗
        Msg.init(EssentialsI18NProvider.get().namespace("i18ntest-enum")
            .registerResources(getClass(), "lang"));

        KillCommand kill = new KillCommand(this);
        HealCommand heal = new HealCommand(this);
        PingCommand ping = new PingCommand();
        MenuCommand menu = new MenuCommand();

        // Those that listen to events: death messages and menu clicks
        // 需要監聽事件的：死亡公告、選單點擊
        getServer().getPluginManager().registerEvents(kill, this);
        getServer().getPluginManager().registerEvents(menu, this);

        // Brigadier commands are registered inside the COMMANDS lifecycle event (it may fire more than once)
        // Brigadier 指令在 COMMANDS 生命週期事件裡註冊（這個事件可能觸發不只一次）
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            var commands = event.registrar();
            commands.register(kill.command(), "Kill a player (enum example)");
            commands.register(heal.command(), "Heal yourself or a player (enum example)");
            commands.register(ping.command(), "Show ping (enum example)");
            commands.register(menu.command(), "Open the server menu (enum example)");
        });
    }
}

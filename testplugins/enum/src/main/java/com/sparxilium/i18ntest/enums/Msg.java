package com.sparxilium.i18ntest.enums;

import com.sparxilium.essentialsi18n.api.Messages;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;

/**
 * Every text of the plugin, shared by all commands. A typo ({@code Msg.KILL_DNOE}) fails to compile, and
 * {@link #init} checks at startup that the language file has every key.
 * <br>本插件的所有文本，所有指令共用。打錯（{@code Msg.KILL_DNOE}）會編譯失敗；{@link #init} 在啟動時
 * 檢查語言檔每個 key 都有。
 *
 * <p>Arguments are positional ({@code {0}}, {@code {1}}); each constant's javadoc says what they mean.
 * <br>參數依位置代入（{@code {0}}、{@code {1}}）；意義寫在每個常數的 javadoc。</p>
 */
enum Msg {
    /** "Only players can use this command." / 「只有玩家可以使用這個指令。」 */
    PLAYERS_ONLY("common.players-only"),
    /** "Console must name a player: {0}"; {0} = usage / 正確用法 */
    NAME_A_PLAYER("common.name-a-player"),

    /** "You killed {0}."; {0} = victim / 被殺的玩家 */
    KILL_DONE("kill.done"),
    /** "{1} was struck down by {0}"; {0} = killer / 兇手, {1} = victim / 被殺的玩家 */
    KILL_BROADCAST("kill.broadcast"),

    /** "You have been healed." (also the menu's heal button / 選單的治療按鈕也用) */
    HEAL_SELF("heal.self"),
    /** "You healed {0}."; {0} = healed player / 被治療的玩家 */
    HEAL_OTHER("heal.other"),
    /** "{0} healed you."; {0} = healer / 治療者 */
    HEAL_BY("heal.by"),

    /** Low latency; {0} = player / 玩家, {1} = ping (ms) / 延遲（毫秒） */
    PING_GOOD("ping.good"),
    /** Medium latency; {0} = player / 玩家, {1} = ping (ms) / 延遲（毫秒） */
    PING_OK("ping.ok"),
    /** High latency; {0} = player / 玩家, {1} = ping (ms) / 延遲（毫秒） */
    PING_BAD("ping.bad"),

    /** Menu title / 選單標題 */
    MENU_TITLE("menu.title"),
    /** Spawn button name / 出生點按鈕名稱 */
    MENU_SPAWN_NAME("menu.spawn.name"),
    /** Spawn button description / 出生點按鈕說明 */
    MENU_SPAWN_LORE("menu.spawn.lore"),
    /** Heal button name / 治療按鈕名稱 */
    MENU_HEAL_NAME("menu.heal.name"),
    /** Heal button description / 治療按鈕說明 */
    MENU_HEAL_LORE("menu.heal.lore"),
    /** Ping button name / 延遲按鈕名稱 */
    MENU_PING_NAME("menu.ping.name"),
    /** Ping button description; {0} = ping (ms) / 延遲（毫秒） */
    MENU_PING_LORE("menu.ping.lore"),
    /** Language button name / 語言按鈕名稱 */
    MENU_LANGUAGE_NAME("menu.language.name"),
    /** Language button description; {0} = locale / 語言代碼 */
    MENU_LANGUAGE_LORE("menu.language.lore"),
    /** Close button name / 關閉按鈕名稱 */
    MENU_CLOSE_NAME("menu.close.name"),
    /** Close button description / 關閉按鈕說明 */
    MENU_CLOSE_LORE("menu.close.lore"),
    /** "Teleported to spawn." / 「已傳送到出生點。」 */
    MENU_TELEPORTED("menu.teleported"),
    /** "Your language is {0}…"; {0} = locale / 語言代碼 */
    MENU_YOUR_LANGUAGE("menu.your-language");

    // Shared by all constants; volatile because init runs on the main thread and Folia region threads read it
    // 所有常數共用；volatile：init 在主執行緒設定，Folia 的區域執行緒也要讀得到
    private static volatile Messages messages;
    private final String key;

    Msg(String key) {
        this.key = key;
    }

    /**
     * Called once from onEnable. Throws if the default language lacks any key, so the plugin fails to enable.
     * <br>onEnable 呼叫一次。預設語言缺任何一個 key 就拋出例外，插件啟用失敗。
     *
     * @param m the plugin's texts / 本插件的文本
     * @throws IllegalStateException if a key is missing / 缺 key 時
     */
    static void init(Messages m) {
        for (Msg msg : values()) {
            if (m.raw(m.i18n().defaultLocale(), msg.key).isEmpty()) {
                throw new IllegalStateException("Missing default text: " + m.namespace() + ":" + msg.key);
            }
        }
        messages = m;
    }

    /**
     * The receiver's language, for texts that show a locale code.
     * <br>接收者的語言，給要顯示語言代碼的文本用。
     *
     * @param who a player or the console / 玩家或 console
     * @return the locale code / 語言代碼
     */
    static String localeOf(Audience who) {
        return messages.i18n().localeOf(who);
    }

    /**
     * Converts this text into the receiver's language and sends it.
     * <br>把這段文本轉成接收者的語言並送出。
     *
     * @param to   receiver(s); each gets their own language / 接收者，各自用自己的語言
     * @param args values for {0}, {1}… in order / 依序代入 {0}、{1}… 的值
     */
    void send(Audience to, Object... args) {
        messages.send(to, key, args);
    }

    /**
     * Only converts, does not send: for item names and menu titles.
     * <br>只轉換、不送出：用在物品名稱、選單標題。
     *
     * @param to   whose language to use / 用誰的語言
     * @param args values for {0}, {1}… in order / 依序代入 {0}、{1}… 的值
     * @return the converted text / 轉換後的文字
     */
    Component component(Audience to, Object... args) {
        return messages.component(to, key, args);
    }
}

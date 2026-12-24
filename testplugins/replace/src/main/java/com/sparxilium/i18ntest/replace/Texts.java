package com.sparxilium.i18ntest.replace;

import com.sparxilium.essentialsi18n.api.Messages;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;

/**
 * The three small helpers every command of this plugin needs: get the raw text, make a value safe, turn the
 * finished text into a Component. The {@code replace} calls themselves stay in each command, where they can be seen.
 * <br>本插件每個指令都需要的三個小工具：取原始文字、讓值變安全、把完成的文字轉成 Component。
 * {@code replace} 本身留在各個指令裡，看得到。
 */
final class Texts {
    private static final MiniMessage MM = MiniMessage.miniMessage();

    private final Messages msg;

    /**
     * Wraps the plugin's texts. / 包裝本插件的文本。
     *
     * @param msg the plugin's texts / 本插件的文本
     */
    Texts(Messages msg) {
        this.msg = msg;
    }

    /**
     * The raw text of a key in the viewer's language (falls back to the server default language); the key itself
     * when neither has it. Placeholders such as {@code <player_1>} are still in it.
     * <br>某個 key 在 viewer 語言的原始文字（沒有就用伺服器預設語言）；兩者都沒有時回傳 key 本身。
     * {@code <player_1>} 這類佔位符還在裡面。
     *
     * @param viewer who will read it / 要看這段文字的人
     * @param key    the key / key
     * @return the MiniMessage text / MiniMessage 文字
     */
    String get(Audience viewer, String key) {
        return msg.raw(locale(viewer), key).orElse(key);
    }

    /**
     * The viewer's language: chosen by the player, then the client language, then the server default.
     * <br>viewer 的語言：玩家自選 → 客戶端語言 → 伺服器預設。
     *
     * @param viewer a player or the console / 玩家或 console
     * @return the locale code / 語言代碼
     */
    String locale(Audience viewer) {
        return msg.i18n().localeOf(viewer);
    }

    /**
     * Makes a value safe to put into the text: tags in it ({@code <click:run_command:...>}) are shown as text, not
     * run. Player names cannot contain {@code <}, but chat text, item names and nicknames can, so every value goes
     * through here.
     * <br>讓值可以安全放進文字：裡面的標籤（{@code <click:run_command:...>}）只會顯示，不會生效。
     * 玩家名稱不會有 {@code <}，但聊天內容、物品名稱、暱稱可能有，所以每個值都經過這裡。
     *
     * @param value any value; numbers are turned into strings / 任何值；數字會轉成字串
     * @return the escaped string / 跳脫後的字串
     */
    static String safe(Object value) {
        return MM.escapeTags(String.valueOf(value));
    }

    /**
     * Turns the finished text into a Component, for item names, titles or {@code Audience.sendMessage}.
     * <br>把完成的文字轉成 Component，給物品名稱、標題或 {@code Audience.sendMessage} 用。
     *
     * @param text MiniMessage text with every placeholder replaced / 佔位符都已代入的 MiniMessage 文字
     * @return the Component / Component
     */
    static Component parse(String text) {
        return MM.deserialize(text);
    }
}

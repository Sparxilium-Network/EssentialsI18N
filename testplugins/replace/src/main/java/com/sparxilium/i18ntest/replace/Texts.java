package com.sparxilium.i18ntest.replace;

import com.sparxilium.essentialsi18n.api.Messages;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;

/**
 * The three small helpers every command of this plugin needs: get the raw text, give a placeholder its
 * value, turn the text into a Component. Which placeholders are replaced stays visible in each command.
 * <br>本插件每個指令都需要的三個小工具：取原始文字、指定佔位符的值、把文字轉成 Component。
 * 要代入哪些佔位符留在各個指令裡，看得到。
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
     * The value for one placeholder: {@code <name>} in the text becomes this value, shown exactly as it is. Tags in it
     * ({@code <click:run_command:...>}) never run. Do not use {@code String.replace} for this, not even with
     * {@code escapeTags}: a value can contain half a tag, or the next placeholder, and get around the escaping.
     * <br>一個佔位符的值：文字裡的 {@code <name>} 會換成這個值，並照原樣顯示，裡面的標籤（{@code <click:run_command:...>}）
     * 不會生效。不要用 {@code String.replace} 代入，加上 {@code escapeTags} 也不行：值裡可以放半個標籤或下一個佔位符來繞過跳脫。
     *
     * @param name  the placeholder without {@code < >}, e.g. {@code player_1} / 佔位符，不含 {@code < >}，例如 {@code player_1}
     * @param value any value; numbers are turned into strings / 任何值；數字會轉成字串
     * @return the replacement, for {@link #parse} or {@code sendRichMessage} / 代入規則，交給 {@link #parse} 或 {@code sendRichMessage}
     */
    static TagResolver value(String name, Object value) {
        return Placeholder.unparsed(name, String.valueOf(value));
    }

    /**
     * Replaces the placeholders and turns the text into a Component, for item names, titles or
     * {@code Audience.sendMessage}.
     * <br>代入佔位符並把文字轉成 Component，給物品名稱、標題或 {@code Audience.sendMessage} 用。
     *
     * @param text   MiniMessage text / MiniMessage 文字
     * @param values the placeholder values, see {@link #value} / 佔位符的值，見 {@link #value}
     * @return the Component / Component
     */
    static Component parse(String text, TagResolver... values) {
        return MM.deserialize(text, values);
    }
}

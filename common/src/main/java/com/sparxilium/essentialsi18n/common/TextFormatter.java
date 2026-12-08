package com.sparxilium.essentialsi18n.common;

import com.sparxilium.essentialsi18n.api.Arg;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.ComponentLike;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

/**
 * Builds a Component from a MiniMessage text and arguments.
 * <br>把 MiniMessage 文本與參數組成 Component。
 *
 * <p>Positional {@code {0}} becomes an {@code <arg0>} tag; named {@code {name}} ({@link Arg}) becomes a
 * {@code <ph_name>} tag; both are then filled by placeholders: strings unparsed (no formatting), Components as is.
 * Arguments are never concatenated into the MiniMessage string, so player input cannot become tags (tag injection).
 * A named {@code {name}} without a matching argument is left as {@code {name}}.
 * <br>位置參數 {@code {0}} 轉成 {@code <arg0>} 標籤；具名參數 {@code {name}}（{@link Arg}）轉成 {@code <ph_name>} 標籤，
 * 再以 placeholder 代入：字串參數用 unparsed（不解析格式），Component 參數原樣插入。
 * 參數不會被拼接進 MiniMessage 字串，避免玩家輸入的內容被當成格式標籤（標籤注入）。
 * 沒有傳入的具名參數維持 {@code {name}} 原樣，不轉成標籤。
 */
final class TextFormatter {
    // {0}–{99}
    private static final Pattern POSITIONAL = Pattern.compile("\\{(\\d{1,2})}");
    private static final Pattern NAMED = Pattern.compile("\\{([a-z][a-z0-9_]{0,31})}");
    // Prefix so {bold} cannot turn into the built-in <bold> tag
    // 加前綴，避免 {bold} 變成內建的 <bold> 標籤
    private static final String NAMED_PREFIX = "ph_";
    private static final MiniMessage MINI = MiniMessage.miniMessage();

    private TextFormatter() {
    }

    /**
     * Formats a text.
     * <br>格式化文本。
     *
     * @param template the MiniMessage text with {@code {0}} / {@code {name}} / 含 {@code {0}}／{@code {name}} 的 MiniMessage 文本
     * @param args     positional values and/or {@link Arg}; may be null / 位置參數與／或 {@link Arg}；可為 null
     * @return the component / Component
     * @throws IllegalArgumentException if the same name is passed twice / 同一名稱傳入兩次
     */
    static Component format(String template, Object... args) {
        TagResolver.Builder resolvers = TagResolver.builder();
        Map<String, Object> named = new HashMap<>();
        if (args != null) {
            int position = 0;
            for (Object arg : args) {
                if (arg instanceof Arg a) {
                    if (named.putIfAbsent(a.name(), a.value()) != null) {
                        throw new IllegalArgumentException("Duplicate argument name '" + a.name() + "'");
                    }
                    resolvers.resolver(placeholder(NAMED_PREFIX + a.name(), a.value()));
                } else {
                    // Positions count only non-Arg values, so Arg can sit anywhere in the list
                    // 位置只計算非 Arg 的參數，Arg 可以放在任何位置
                    resolvers.resolver(placeholder("arg" + position++, arg));
                }
            }
        }
        String tagged = POSITIONAL.matcher(template).replaceAll("<arg$1>");
        // Only names that were passed become tags; others stay "{name}" so a missing argument is visible
        // 只有傳入的名稱才轉成標籤；其他維持「{name}」，漏傳時看得出來
        if (!named.isEmpty()) {
            Matcher m = NAMED.matcher(tagged);
            tagged = m.replaceAll(r -> named.containsKey(r.group(1))
                ? "<" + NAMED_PREFIX + r.group(1) + ">"
                : Matcher.quoteReplacement(r.group()));
        }
        return MINI.deserialize(tagged, resolvers.build());
    }

    /**
     * A placeholder: a Component is inserted as is, anything else as unparsed plain text.
     * <br>placeholder：Component 原樣插入，其他一律當未解析的純文字。
     *
     * @param name  the tag name / 標籤名稱
     * @param value the value / 值
     * @return the resolver / resolver
     */
    private static TagResolver placeholder(String name, Object value) {
        return value instanceof ComponentLike component
            ? Placeholder.component(name, component)
            : Placeholder.unparsed(name, String.valueOf(value));
    }

    /**
     * Removes formatting.
     * <br>移除格式。
     *
     * @param component the component / Component
     * @return plain text / 純文字
     */
    static String plain(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }
}

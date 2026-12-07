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
 * 把 MiniMessage 文本與參數組成 Component。
 *
 * <p>位置參數 {@code {0}} 轉成 {@code <arg0>} 標籤；具名參數 {@code {name}}（{@link Arg}）轉成 {@code <ph_name>} 標籤，
 * 再以 placeholder 代入：字串參數用 unparsed（不解析格式），Component 參數原樣插入。
 * 參數不會被拼接進 MiniMessage 字串，避免玩家輸入的內容被當成格式標籤（標籤注入）。
 * 沒有傳入的具名參數維持 {@code {name}} 原樣，不轉成標籤。
 */
final class TextFormatter {
    private static final Pattern POSITIONAL = Pattern.compile("\\{(\\d{1,2})}");
    private static final Pattern NAMED = Pattern.compile("\\{([a-z][a-z0-9_]{0,31})}");
    private static final String NAMED_PREFIX = "ph_";
    private static final MiniMessage MINI = MiniMessage.miniMessage();

    private TextFormatter() {
    }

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
                    resolvers.resolver(placeholder("arg" + position++, arg));
                }
            }
        }
        String tagged = POSITIONAL.matcher(template).replaceAll("<arg$1>");
        if (!named.isEmpty()) {
            Matcher m = NAMED.matcher(tagged);
            tagged = m.replaceAll(r -> named.containsKey(r.group(1))
                ? "<" + NAMED_PREFIX + r.group(1) + ">"
                : Matcher.quoteReplacement(r.group()));
        }
        return MINI.deserialize(tagged, resolvers.build());
    }

    private static TagResolver placeholder(String name, Object value) {
        return value instanceof ComponentLike component
            ? Placeholder.component(name, component)
            : Placeholder.unparsed(name, String.valueOf(value));
    }

    static String plain(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }
}

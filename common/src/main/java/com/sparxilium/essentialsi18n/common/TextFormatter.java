package com.sparxilium.essentialsi18n.common;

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
 * <p>{@code {0}} 會轉成 {@code <arg0>} 標籤，再以 placeholder 代入：字串參數用 unparsed（不解析格式），
 * Component 參數原樣插入。參數不會被拼接進 MiniMessage 字串，避免玩家輸入的內容被當成格式標籤（標籤注入）。
 */
final class TextFormatter {
    private static final Pattern ARG = Pattern.compile("\\{(\\d{1,2})}");
    private static final MiniMessage MINI = MiniMessage.miniMessage();

    private TextFormatter() {
    }

    static Component format(String template, Object... args) {
        Matcher m = ARG.matcher(template);
        String tagged = m.replaceAll("<arg$1>");
        TagResolver.Builder resolvers = TagResolver.builder();
        if (args != null) {
            for (int i = 0; i < args.length; i++) {
                Object arg = args[i];
                String name = "arg" + i;
                if (arg instanceof ComponentLike component) {
                    resolvers.resolver(Placeholder.component(name, component));
                } else {
                    resolvers.resolver(Placeholder.unparsed(name, String.valueOf(arg)));
                }
            }
        }
        return MINI.deserialize(tagged, resolvers.build());
    }

    static String plain(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }
}

package com.sparxilium.i18ntest.fluent;

import com.sparxilium.essentialsi18n.api.Messages;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;

/**
 * 方案 C：流暢（fluent）寫法，參數一個一個列出。
 * {@code Message.of(msg, "menu.footer").arg(1).arg(3).sendTo(sender)}
 */
public final class Message {
    private final Messages messages;
    private final String key;
    private final List<Object> args = new ArrayList<>();

    private Message(Messages messages, String key) {
        this.messages = messages;
        this.key = key;
    }

    public static Message of(Messages messages, String key) {
        return new Message(messages, key);
    }

    public Message arg(Object value) {
        args.add(value);
        return this;
    }

    public void sendTo(Audience audience) {
        messages.send(audience, key, args.toArray());
    }

    public Component componentFor(Audience audience) {
        return messages.component(audience, key, args.toArray());
    }
}

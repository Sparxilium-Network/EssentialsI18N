package com.sparxilium.i18ntest.iface;

import com.sparxilium.essentialsi18n.api.Messages;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Arrays;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;

/** 方案 D：用 Proxy 實作訊息介面。綁定時就檢查每個方法的形式與 key 是否存在。 */
public final class MessageBinder {
    private MessageBinder() {
    }

    public static <T> T bind(Messages messages, Class<T> type) {
        String def = messages.i18n().defaultLocale();
        for (Method m : type.getMethods()) {
            Key key = m.getAnnotation(Key.class);
            if (key == null || m.getParameterCount() == 0
                || !Audience.class.isAssignableFrom(m.getParameterTypes()[0])
                || (m.getReturnType() != void.class && m.getReturnType() != Component.class)) {
                throw new IllegalArgumentException(m + " needs @Key, an Audience first parameter and void/Component return");
            }
            if (messages.raw(def, key.value()).isEmpty()) {
                throw new IllegalStateException("Missing default text: " + messages.namespace() + ":" + key.value());
            }
        }
        Object proxy = Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (self, method, args) -> {
            if (method.getDeclaringClass() == Object.class) {
                return switch (method.getName()) {
                    case "toString" -> type.getSimpleName() + "[" + messages.namespace() + "]";
                    case "hashCode" -> System.identityHashCode(self);
                    case "equals" -> self == args[0];
                    default -> throw new UnsupportedOperationException(method.getName());
                };
            }
            Audience to = (Audience) args[0];
            Object[] rest = Arrays.copyOfRange(args, 1, args.length);
            String key = method.getAnnotation(Key.class).value();
            if (method.getReturnType() == Component.class) {
                return messages.component(to, key, rest);
            }
            messages.send(to, key, rest);
            return null;
        });
        return type.cast(proxy);
    }
}

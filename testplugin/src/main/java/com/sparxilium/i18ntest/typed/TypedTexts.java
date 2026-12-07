package com.sparxilium.i18ntest.typed;

import com.sparxilium.essentialsi18n.api.Messages;
import java.util.ArrayList;
import java.util.List;

/**
 * 把語言檔的 key 包成 {@link Args0}／{@link Args1}／{@link Args2}，並記住用過的 key，
 * {@link #init(Messages, Class)} 時檢查每個 key 在預設語言都有文本。
 */
public final class TypedTexts {
    private static final List<String> KEYS = new ArrayList<>();
    private static volatile Messages messages;

    private TypedTexts() {
    }

    /**
     * @param holder 宣告訊息常數的類別（例如 {@link TestMessage}）。Java 要到第一次使用時才會建立介面的常數，
     *               所以這裡先強制載入，才能檢查到所有 key。
     */
    public static void init(Messages m, Class<?> holder) {
        try {
            Class.forName(holder.getName(), true, holder.getClassLoader());
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(e);
        }
        String def = m.i18n().defaultLocale();
        for (String key : KEYS) {
            if (m.raw(def, key).isEmpty()) {
                throw new IllegalStateException("Missing default text: " + m.namespace() + ":" + key);
            }
        }
        messages = m;
    }

    static Args0 args0(String key) {
        KEYS.add(key);
        return to -> messages.component(to, key);
    }

    static <A0> Args1<A0> args1(String key) {
        KEYS.add(key);
        return (to, a0) -> messages.component(to, key, a0);
    }

    static <A0, A1> Args2<A0, A1> args2(String key) {
        KEYS.add(key);
        return (to, a0, a1) -> messages.component(to, key, a0, a1);
    }
}

package com.sparxilium.i18ntest.typed;

import com.sparxilium.essentialsi18n.api.Arg;
import com.sparxilium.essentialsi18n.api.Messages;
import java.util.ArrayList;
import java.util.List;

/**
 * 把語言檔的 key 包成 {@link Args0}／{@link Args1}／{@link Args2}，並記住用過的 key，
 * {@link #init(Messages, Class)} 時檢查每個 key 在預設語言都有文本。
 */
public final class TypedTexts {
    // 每呼叫一次 args0/args1/args2 就記下一個 key，給 init 檢查用
    private static final List<String> KEYS = new ArrayList<>();
    // 所有訊息常數共用的 Messages；volatile 理由同 Msg（跨執行緒讀取）
    private static volatile Messages messages;

    private TypedTexts() {
    }

    /**
     * @param holder 宣告訊息常數的類別（例如 {@link TypedMessage}）。Java 要到第一次使用時才會建立介面的常數，
     *               所以這裡先強制載入，才能檢查到所有 key。
     */
    public static void init(Messages m, Class<?> holder) {
        // Class.forName(…, true, …)：第二個參數 true 表示「載入並初始化」。
        // 初始化 TypedMessage 時會執行 HELLO = args1("hello") 等每一行，KEYS 才會被填滿。
        // 如果省略這一步，KEYS 是空的，下面的檢查什麼都不會檢查就直接通過。
        try {
            Class.forName(holder.getName(), true, holder.getClassLoader());
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(e);
        }
        // 檢查每個 key 在預設語言都有文本（理由同 Msg.init）
        String def = m.i18n().defaultLocale();
        for (String key : KEYS) {
            if (m.raw(def, key).isEmpty()) {
                throw new IllegalStateException("Missing default text: " + m.namespace() + ":" + key);
            }
        }
        messages = m;
    }

    // 建立沒有參數的訊息。回傳的 lambda 就是 Args0.build 的實作：依收件人的語言取文本
    static Args0 args0(String key) {
        KEYS.add(key);
        // 這個 lambda 現在不會執行，要等到有人呼叫 build/send 時才執行；那時 messages 已由 init 設定
        return to -> messages.component(to, key);
    }

    // <A0>：型別由宣告處決定。TypedMessage 寫 Args1<String> HELLO = args1("hello", "player")，A0 就是 String。
    // name0：語言檔裡的參數名稱。名稱只在這裡寫一次，呼叫端只傳值（TypedMessage.HELLO.send(sender, name)），
    // 所以呼叫端不會打錯名稱；Arg.of 會在類別載入時就檢查名稱格式。
    static <A0> Args1<A0> args1(String key, String name0) {
        KEYS.add(key);
        Arg.of(name0, null); // 啟動時就檢查名稱格式，不等到第一次送出
        return (to, a0) -> messages.component(to, key, Arg.of(name0, a0));
    }

    static <A0, A1> Args2<A0, A1> args2(String key, String name0, String name1) {
        KEYS.add(key);
        Arg.of(name0, null);
        Arg.of(name1, null);
        return (to, a0, a1) -> messages.component(to, key, Arg.of(name0, a0), Arg.of(name1, a1));
    }
}

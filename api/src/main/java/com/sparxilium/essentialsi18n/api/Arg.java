package com.sparxilium.essentialsi18n.api;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * 具名參數：代入文本裡的 {@code {name}}。可與位置參數 {@code {0}} 混用，位置只計算非 {@code Arg} 的參數。
 *
 * <pre>{@code
 * // 語言檔："kill": "<red>{killer}</red> killed <red>{victim}</red>"
 * Component line = msg.component(viewer, "kill", Arg.of("killer", a), Arg.of("victim", b));
 * viewer.sendMessage(line);
 * }</pre>
 *
 * <p>值為字串時當純文字代入（不解析 MiniMessage 標籤）；值為 {@code ComponentLike} 時原樣插入。
 * 文本裡的 {@code {name}} 沒有對應參數時原樣顯示，方便發現漏傳。
 *
 * @param name  小寫英文字母開頭，只含小寫英文字母、數字與底線，最長 32 字元（MiniMessage 標籤名稱的限制）
 * @param value 參數值；{@code null} 顯示為 {@code null}
 */
public record Arg(String name, Object value) {
    private static final Pattern NAME = Pattern.compile("[a-z][a-z0-9_]{0,31}");

    public Arg {
        Objects.requireNonNull(name, "name");
        if (!NAME.matcher(name).matches()) {
            throw new IllegalArgumentException("Invalid argument name '" + name + "': use [a-z][a-z0-9_]{0,31}");
        }
    }

    /** 等同 {@code new Arg(name, value)}，適合 {@code import static}。 */
    public static Arg of(String name, Object value) {
        return new Arg(name, value);
    }
}

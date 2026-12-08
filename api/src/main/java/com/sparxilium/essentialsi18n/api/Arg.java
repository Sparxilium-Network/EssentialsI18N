package com.sparxilium.essentialsi18n.api;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * A named argument that fills {@code {name}} in a text. It can be mixed with positional arguments {@code {0}};
 * positions only count arguments that are not {@code Arg}.
 * <br>具名參數：代入文本裡的 {@code {name}}。可與位置參數 {@code {0}} 混用，位置只計算非 {@code Arg} 的參數。
 *
 * <pre>{@code
 * // Language file / 語言檔："kill": "<red>{killer}</red> killed <red>{victim}</red>"
 * Component line = msg.component(viewer, "kill", Arg.of("killer", a), Arg.of("victim", b));
 * viewer.sendMessage(line);
 * }</pre>
 *
 * <p>A string value is inserted as plain text (MiniMessage tags are not parsed); a {@code ComponentLike} is
 * inserted as is. A {@code {name}} without a matching argument is shown unchanged, so a missing argument is easy to spot.
 * <br>值為字串時當純文字代入（不解析 MiniMessage 標籤）；值為 {@code ComponentLike} 時原樣插入。
 * 文本裡的 {@code {name}} 沒有對應參數時原樣顯示，方便發現漏傳。
 *
 * @param name  starts with a lowercase letter, then lowercase letters, digits and underscores, at most 32
 *              characters (a MiniMessage tag name restriction)
 *              / 小寫英文字母開頭，只含小寫英文字母、數字與底線，最長 32 字元（MiniMessage 標籤名稱的限制）
 * @param value the value; {@code null} is shown as {@code null} / 參數值；{@code null} 顯示為 {@code null}
 */
public record Arg(String name, Object value) {
    // MiniMessage tag names must be lowercase; the formatter adds the prefix "ph_"
    // MiniMessage 標籤名稱只能小寫；格式化時會再加上前綴 "ph_"
    private static final Pattern NAME = Pattern.compile("[a-z][a-z0-9_]{0,31}");

    /**
     * Validates the name.
     * <br>檢查名稱格式。
     *
     * @throws NullPointerException     if {@code name} is null / {@code name} 為 null
     * @throws IllegalArgumentException if the name format is invalid / 名稱格式不正確
     */
    public Arg {
        Objects.requireNonNull(name, "name");
        if (!NAME.matcher(name).matches()) {
            throw new IllegalArgumentException("Invalid argument name '" + name + "': use [a-z][a-z0-9_]{0,31}");
        }
    }

    /**
     * Same as {@code new Arg(name, value)}; convenient with {@code import static}.
     * <br>等同 {@code new Arg(name, value)}，適合 {@code import static}。
     *
     * @param name  the argument name, see {@link Arg} / 參數名稱，見 {@link Arg}
     * @param value the value / 參數值
     * @return the argument / 具名參數
     * @throws IllegalArgumentException if the name format is invalid / 名稱格式不正確
     */
    public static Arg of(String name, Object value) {
        return new Arg(name, value);
    }
}

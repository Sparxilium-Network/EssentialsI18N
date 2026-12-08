package com.sparxilium.essentialsi18n.common;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

/**
 * Parses a plugin's YAML language file: {@code key: "text"}; nested maps are joined with {@code .}, lists are joined
 * into one text with newlines. Only basic types are allowed (SafeConstructor), duplicate keys are rejected and the
 * number of aliases is limited to prevent "billion laughs".
 * <br>解析插件的語言檔：{@code key: "文本"}；巢狀對應以 {@code .} 接成 key，清單以換行接成一段文本。
 * 只允許基本型別（SafeConstructor），不允許重複 key，限制別名數量以防 billion laughs。
 */
public final class YamlTexts {
    private YamlTexts() {
    }

    /**
     * Parses YAML (UTF-8). Does not close {@code in}.
     * <br>解析 YAML（UTF-8）。不會關閉 {@code in}。
     *
     * @param in the YAML content / YAML 內容
     * @return key → text, in file order / key → 文本，依檔案順序
     * @throws IllegalArgumentException if the YAML is invalid or not a mapping of texts / YAML 不正確或不是 key: 文本 的對應
     */
    public static Map<String, String> parse(InputStream in) {
        LoaderOptions options = new LoaderOptions();
        options.setAllowDuplicateKeys(false);
        // Aliases (&a / *a) can expand exponentially; a language file never needs many
        // 別名（&a／*a）可以指數展開；語言檔不需要很多
        options.setMaxAliasesForCollections(10);
        Object root;
        try {
            Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8);
            // SafeConstructor: tags such as !!java.io.File are rejected, so no arbitrary objects are created
            // SafeConstructor：拒絕 !!java.io.File 這類標籤，不會建立任意物件
            root = new Yaml(new SafeConstructor(options)).load(reader);
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("Invalid YAML: " + e.getMessage(), e);
        }
        return flatten(root);
    }

    /**
     * Flattens a parsed tree (Map/List/scalar) into key → text; shared by the YAML and JSON parsers.
     * <br>把解析結果（Map／List／純量）攤平成 key → 文本；YAML 與 JSON 語言檔共用。
     *
     * @param root the parsed root; null (empty file) gives an empty map / 解析後的根節點；null（空檔案）回傳空 Map
     * @return key → text / key → 文本
     * @throws IllegalArgumentException if the root is not a map, a value is null, or a list holds non-text
     *                                  / 根節點不是對應、值為 null，或清單內不是文字
     */
    static Map<String, String> flatten(Object root) {
        Map<String, String> out = new LinkedHashMap<>();
        if (root == null) {
            return out;
        }
        if (!(root instanceof Map<?, ?> map)) {
            throw new IllegalArgumentException("Language file must be a mapping of key: text");
        }
        flatten("", map, out);
        return out;
    }

    /**
     * Recursive step of {@link #flatten(Object)}.
     * <br>{@link #flatten(Object)} 的遞迴步驟。
     *
     * @param prefix the key prefix so far, e.g. {@code "menu."} / 目前的 key 前綴，例如 {@code "menu."}
     * @param map    the map at this level / 這一層的對應
     * @param out    receives the flattened entries / 收集攤平後的結果
     */
    private static void flatten(String prefix, Map<?, ?> map, Map<String, String> out) {
        for (Map.Entry<?, ?> e : map.entrySet()) {
            String key = prefix + e.getKey();
            Object value = e.getValue();
            if (value instanceof Map<?, ?> child) {
                flatten(key + '.', child, out);
            } else if (value instanceof List<?> list) {
                StringBuilder sb = new StringBuilder();
                for (Object line : list) {
                    if (line instanceof Map<?, ?> || line instanceof List<?> || line == null) {
                        throw new IllegalArgumentException("List '" + key + "' may only contain text");
                    }
                    if (!sb.isEmpty()) {
                        sb.append('\n');
                    }
                    sb.append(line);
                }
                out.put(key, sb.toString());
            } else if (value == null) {
                throw new IllegalArgumentException("Text '" + key + "' is empty");
            } else {
                out.put(key, value.toString());
            }
        }
    }
}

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
 * 解析插件的語言檔：{@code key: "文本"}；巢狀對應以 {@code .} 接成 key，清單以換行接成一段文本。
 * 只允許基本型別（SafeConstructor），不允許重複 key，限制別名數量以防 billion laughs。
 */
public final class YamlTexts {
    private YamlTexts() {
    }

    /** 不會關閉 {@code in}。 */
    public static Map<String, String> parse(InputStream in) {
        LoaderOptions options = new LoaderOptions();
        options.setAllowDuplicateKeys(false);
        options.setMaxAliasesForCollections(10);
        Object root;
        try {
            Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8);
            root = new Yaml(new SafeConstructor(options)).load(reader);
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("Invalid YAML: " + e.getMessage(), e);
        }
        return flatten(root);
    }

    /** 把解析結果（Map／List／純量）攤平成 key → 文本；YAML 與 JSON 語言檔共用。 */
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

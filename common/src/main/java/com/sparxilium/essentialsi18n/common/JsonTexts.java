package com.sparxilium.essentialsi18n.common;

import com.google.gson.Strictness;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 解析 JSON 語言檔：{@code {"key": "文本"}}。key 可直接寫成 {@code "menu.title"}，也可巢狀（以 {@code .} 接成 key）；
 * 陣列以換行接成一段文本。規則與 {@link YamlTexts} 相同：不允許重複 key、不允許 null；另限制巢狀深度。
 */
public final class JsonTexts {
    private static final int MAX_DEPTH = 32;

    private JsonTexts() {
    }

    /** 不會關閉 {@code in}。 */
    public static Map<String, String> parse(InputStream in) {
        try {
            JsonReader reader = new JsonReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            reader.setStrictness(Strictness.STRICT);
            if (reader.peek() != JsonToken.BEGIN_OBJECT) {
                throw new IllegalArgumentException("Language file must be a JSON object of \"key\": \"text\"");
            }
            Object root = read(reader, 0);
            if (reader.peek() != JsonToken.END_DOCUMENT) {
                throw new IllegalArgumentException("Unexpected content after the JSON object");
            }
            return YamlTexts.flatten(root);
        } catch (IOException | IllegalStateException e) {
            throw new IllegalArgumentException("Invalid JSON: " + e.getMessage(), e);
        }
    }

    private static Object read(JsonReader reader, int depth) throws IOException {
        if (depth > MAX_DEPTH) {
            throw new IllegalArgumentException("JSON nested deeper than " + MAX_DEPTH + " levels");
        }
        switch (reader.peek()) {
            case BEGIN_OBJECT -> {
                Map<String, Object> map = new LinkedHashMap<>();
                reader.beginObject();
                while (reader.hasNext()) {
                    String key = reader.nextName();
                    if (map.containsKey(key)) {
                        throw new IllegalArgumentException("Duplicate key '" + key + "' at " + reader.getPath());
                    }
                    map.put(key, read(reader, depth + 1));
                }
                reader.endObject();
                return map;
            }
            case BEGIN_ARRAY -> {
                List<Object> list = new ArrayList<>();
                reader.beginArray();
                while (reader.hasNext()) {
                    list.add(read(reader, depth + 1));
                }
                reader.endArray();
                return list;
            }
            case STRING, NUMBER -> {
                return reader.nextString();
            }
            case BOOLEAN -> {
                return reader.nextBoolean();
            }
            case NULL -> {
                reader.nextNull();
                return null;
            }
            default -> throw new IllegalArgumentException("Unexpected JSON token " + reader.peek() + " at " + reader.getPath());
        }
    }
}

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
 * Parses a JSON language file: {@code {"key": "text"}}. Keys may be written flat as {@code "menu.title"} or nested
 * (joined with {@code .}); arrays are joined into one text with newlines. Same rules as {@link YamlTexts}: no duplicate
 * keys, no null; nesting depth is limited as well.
 * <br>解析 JSON 語言檔：{@code {"key": "文本"}}。key 可直接寫成 {@code "menu.title"}，也可巢狀（以 {@code .} 接成 key）；
 * 陣列以換行接成一段文本。規則與 {@link YamlTexts} 相同：不允許重複 key、不允許 null；另限制巢狀深度。
 */
public final class JsonTexts {
    // Limits recursion so a hostile file cannot overflow the stack
    // 限制遞迴深度，避免惡意檔案造成堆疊溢位
    private static final int MAX_DEPTH = 32;

    private JsonTexts() {
    }

    /**
     * Parses JSON (UTF-8). Does not close {@code in}.
     * <br>解析 JSON（UTF-8）。不會關閉 {@code in}。
     *
     * @param in the JSON content / JSON 內容
     * @return key → text, in file order / key → 文本，依檔案順序
     * @throws IllegalArgumentException if the JSON is invalid / JSON 不正確
     */
    public static Map<String, String> parse(InputStream in) {
        try {
            JsonReader reader = new JsonReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            // STRICT: no comments, trailing commas, single quotes or unquoted names
            // STRICT：不接受註解、尾逗號、單引號或沒加引號的名稱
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

    /**
     * Reads one JSON value into Map/List/String/Boolean/null. Gson's JsonParser would silently keep the last of
     * duplicate keys, so objects are read manually.
     * <br>讀取一個 JSON 值，轉成 Map／List／String／Boolean／null。Gson 的 JsonParser 遇到重複 key 會默默保留最後一個，
     * 所以物件自己逐一讀取。
     *
     * @param reader the reader / reader
     * @param depth  current nesting depth / 目前的巢狀深度
     * @return the value / 值
     * @throws IOException on malformed JSON / JSON 格式錯誤
     */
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
            // Numbers are kept as written (e.g. "1.0" stays "1.0")
            // 數字照原本寫法保留（例如 "1.0" 不會變成 1）
            case STRING, NUMBER -> {
                return reader.nextString();
            }
            case BOOLEAN -> {
                return reader.nextBoolean();
            }
            // Returned as null; flatten() then reports "Text is empty"
            // 回傳 null，由 flatten() 報「Text is empty」
            case NULL -> {
                reader.nextNull();
                return null;
            }
            default -> throw new IllegalArgumentException("Unexpected JSON token " + reader.peek() + " at " + reader.getPath());
        }
    }
}

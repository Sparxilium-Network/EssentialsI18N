package com.sparxilium.essentialsi18n.common;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.CodeSource;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.stream.Stream;

/**
 * Reads language files {@code <directory>/<locale>.yml} or {@code .json} from a plugin jar (or the classes folder
 * during development). Having both .yml and .json for one locale throws, so it is never unclear which one applies.
 * Reads directly from the jar of the anchor class instead of the ClassLoader, so same-named files in other
 * plugin jars are never picked up.
 * <br>讀取插件 jar（或開發時的 classes 資料夾）內 {@code <directory>/<語言代碼>.yml} 或 {@code .json} 的語言檔。
 * 同一語言同時有 .yml 與 .json 時拋出例外，避免不知道哪個生效。
 * 直接從 anchor 類別所在的 jar 讀取，不經 ClassLoader，避免讀到其他插件 jar 中同名的檔案。
 */
public final class LangResources {
    private LangResources() {
    }

    /**
     * Loads language files.
     * <br>載入語言檔。
     *
     * @param anchor    any class from the plugin jar / 插件 jar 內的任一類別
     * @param directory the folder inside the jar, e.g. {@code lang} / jar 內的資料夾，例如 {@code lang}
     * @param locales   empty: find every .yml/.json whose name is a locale; otherwise only these, throwing when one is missing
     *                  / 為空時自動找出所有檔名是語言代碼的 .yml／.json；否則只讀這些語言，缺檔時拋出例外
     * @return locale → (key → text) / 語言 → （key → 文本）
     * @throws IllegalArgumentException if no file is found, one is missing, or a file is invalid / 找不到、缺檔或內容錯誤
     * @throws UncheckedIOException     if the jar cannot be read / jar 無法讀取
     */
    public static Map<String, Map<String, String>> load(Class<?> anchor, String directory, String... locales) {
        // Accept "lang", "/lang/" or "lang\sub" alike
        // "lang"、"/lang/"、"lang\sub" 都接受
        String dir = directory.replace('\\', '/').replaceAll("^/+|/+$", "");
        Path source = codeSource(anchor);
        try {
            // A folder when running from an IDE/tests, otherwise the plugin jar
            // 在 IDE／測試中執行時是資料夾，否則是插件 jar
            Map<String, String> files = Files.isDirectory(source) ? listDirectory(source, dir) : listJar(source, dir);
            // locale → resource path / 語言 → 檔名
            Map<String, String> wanted = new LinkedHashMap<>();
            if (locales.length == 0) {
                wanted.putAll(files);
                if (wanted.isEmpty()) {
                    throw new IllegalArgumentException("No language files found in '" + dir + "' of " + source.getFileName());
                }
            } else {
                for (String locale : locales) {
                    String loc = Locales.requireLocale(locale);
                    String file = files.get(loc);
                    if (file == null) {
                        throw new IllegalArgumentException("Missing language file " + dir + "/" + loc + ".yml or .json in " + source.getFileName());
                    }
                    wanted.put(loc, file);
                }
            }
            Map<String, Map<String, String>> out = new LinkedHashMap<>();
            for (Map.Entry<String, String> e : wanted.entrySet()) {
                try {
                    out.put(e.getKey(), read(source, e.getValue()));
                } catch (IllegalArgumentException ex) {
                    throw new IllegalArgumentException(e.getValue() + ": " + ex.getMessage(), ex);
                }
            }
            return out;
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read language files from " + source, e);
        }
    }

    /**
     * Where the anchor class was loaded from.
     * <br>anchor 類別是從哪裡載入的。
     *
     * @param anchor the class / 類別
     * @return the jar file or classes folder / jar 檔或 classes 資料夾
     * @throws IllegalArgumentException if it cannot be determined / 無法判斷
     */
    private static Path codeSource(Class<?> anchor) {
        CodeSource cs = anchor.getProtectionDomain().getCodeSource();
        if (cs == null || cs.getLocation() == null) {
            throw new IllegalArgumentException("Cannot locate the jar of " + anchor.getName());
        }
        try {
            return Path.of(cs.getLocation().toURI());
        } catch (URISyntaxException | IllegalArgumentException e) {
            throw new IllegalArgumentException("Cannot locate the jar of " + anchor.getName(), e);
        }
    }

    /**
     * Lists language files in a jar.
     * <br>列出 jar 內的語言檔。
     *
     * @param jarPath the jar / jar 檔
     * @param dir     the folder inside the jar / jar 內的資料夾
     * @return locale → resource path / 語言 → 資源路徑
     * @throws IOException if the jar cannot be read / jar 無法讀取
     */
    private static Map<String, String> listJar(Path jarPath, String dir) throws IOException {
        Map<String, String> out = new LinkedHashMap<>();
        try (JarFile jar = new JarFile(jarPath.toFile())) {
            jar.stream().map(JarEntry::getName).sorted().forEach(name -> put(out, dir, name));
        }
        return out;
    }

    /**
     * Lists language files in a classes folder.
     * <br>列出 classes 資料夾內的語言檔。
     *
     * @param root the classes folder / classes 資料夾
     * @param dir  the sub-folder / 子資料夾
     * @return locale → resource path / 語言 → 資源路徑
     * @throws IOException if the folder cannot be read / 資料夾無法讀取
     */
    private static Map<String, String> listDirectory(Path root, String dir) throws IOException {
        Map<String, String> out = new LinkedHashMap<>();
        Path base = root.resolve(dir);
        if (Files.isDirectory(base)) {
            try (Stream<Path> files = Files.list(base)) {
                files.map(p -> dir + "/" + p.getFileName()).sorted().forEach(name -> put(out, dir, name));
            }
        }
        return out;
    }

    /**
     * Adds {@code name} to {@code out} when it is a language file directly in {@code dir} (not a sub-folder).
     * <br>{@code name} 是 {@code dir} 底下（不含子資料夾）的語言檔時加入 {@code out}。
     *
     * @param out  locale → resource path / 語言 → 資源路徑
     * @param dir  the folder / 資料夾
     * @param name a resource path / 資源路徑
     * @throws IllegalArgumentException if the locale already has a file (.yml and .json) / 同一語言已有檔案（.yml 與 .json 並存）
     */
    private static void put(Map<String, String> out, String dir, String name) {
        String prefix = dir + "/";
        if (!name.startsWith(prefix)) {
            return;
        }
        String file = name.substring(prefix.length());
        String base;
        if (file.endsWith(".yml")) {
            base = file.substring(0, file.length() - 4);
        } else if (file.endsWith(".json")) {
            base = file.substring(0, file.length() - 5);
        } else {
            return;
        }
        if (base.contains("/")) {
            return;
        }
        // Files whose name is not a locale code (e.g. README.yml) are skipped
        // 檔名不是語言代碼的檔案（例如 README.yml）略過
        String locale = Locales.normalize(base);
        if (locale != null) {
            String previous = out.putIfAbsent(locale, name);
            if (previous != null) {
                throw new IllegalArgumentException("Both " + previous + " and " + name + " define locale " + locale);
            }
        }
    }

    /**
     * Reads and parses one language file.
     * <br>讀取並解析一個語言檔。
     *
     * @param source the jar or classes folder / jar 或 classes 資料夾
     * @param name   the resource path / 資源路徑
     * @return key → text / key → 文本
     * @throws IOException if it cannot be read / 無法讀取
     */
    private static Map<String, String> read(Path source, String name) throws IOException {
        if (Files.isDirectory(source)) {
            try (InputStream in = Files.newInputStream(source.resolve(name))) {
                return parse(name, in);
            }
        }
        try (JarFile jar = new JarFile(source.toFile()); InputStream in = jar.getInputStream(jar.getJarEntry(name))) {
            return parse(name, in);
        }
    }

    /**
     * Picks the parser by file extension.
     * <br>依副檔名選擇解析器。
     *
     * @param name the file name / 檔名
     * @param in   the content / 內容
     * @return key → text / key → 文本
     */
    private static Map<String, String> parse(String name, InputStream in) {
        return name.endsWith(".json") ? JsonTexts.parse(in) : YamlTexts.parse(in);
    }
}

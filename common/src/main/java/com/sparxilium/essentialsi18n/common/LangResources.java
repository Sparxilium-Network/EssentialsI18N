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
 * 讀取插件 jar（或開發時的 classes 資料夾）內 {@code <directory>/<語言代碼>.yml} 或 {@code .json} 的語言檔。
 * 同一語言同時有 .yml 與 .json 時拋出例外，避免不知道哪個生效。
 * 直接從 anchor 類別所在的 jar 讀取，不經 ClassLoader，避免讀到其他插件 jar 中同名的檔案。
 */
public final class LangResources {
    private LangResources() {
    }

    /** @param locales 為空時自動找出所有檔名是語言代碼的 .yml／.json；否則只讀這些語言，缺檔時拋出例外 */
    public static Map<String, Map<String, String>> load(Class<?> anchor, String directory, String... locales) {
        String dir = directory.replace('\\', '/').replaceAll("^/+|/+$", "");
        Path source = codeSource(anchor);
        try {
            Map<String, String> files = Files.isDirectory(source) ? listDirectory(source, dir) : listJar(source, dir);
            Map<String, String> wanted = new LinkedHashMap<>(); // 語言 → 檔名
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

    /** 語言 → 資源路徑 */
    private static Map<String, String> listJar(Path jarPath, String dir) throws IOException {
        Map<String, String> out = new LinkedHashMap<>();
        try (JarFile jar = new JarFile(jarPath.toFile())) {
            jar.stream().map(JarEntry::getName).sorted().forEach(name -> put(out, dir, name));
        }
        return out;
    }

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
        String locale = Locales.normalize(base);
        if (locale != null) {
            String previous = out.putIfAbsent(locale, name);
            if (previous != null) {
                throw new IllegalArgumentException("Both " + previous + " and " + name + " define locale " + locale);
            }
        }
    }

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

    private static Map<String, String> parse(String name, InputStream in) {
        return name.endsWith(".json") ? JsonTexts.parse(in) : YamlTexts.parse(in);
    }
}

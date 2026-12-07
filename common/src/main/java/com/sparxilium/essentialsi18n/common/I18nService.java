package com.sparxilium.essentialsi18n.common;

import com.sparxilium.essentialsi18n.api.I18n;
import com.sparxilium.essentialsi18n.api.Messages;
import com.sparxilium.essentialsi18n.common.storage.I18nStorage;
import com.sparxilium.essentialsi18n.common.storage.I18nStorage.Snapshot;
import com.sparxilium.essentialsi18n.common.storage.I18nStorage.Source;
import com.sparxilium.essentialsi18n.common.storage.I18nStorage.TextRow;
import java.io.InputStream;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import net.kyori.adventure.text.Component;
import org.slf4j.Logger;

/**
 * {@link I18n} 的實作：啟動時從資料庫載入全部文本與玩家語言到記憶體，查詢只讀記憶體；
 * 只有內容改變時才寫入資料庫，寫入在單一背景執行緒依序執行。
 *
 * <p>其他伺服器（proxy／其他後端）改了資料庫不會自動同步，需執行 reload；
 * 例外是玩家語言，會在玩家登入時重新讀取該玩家那一列。
 *
 * <p>文本查找順序：指定語言 → 預設語言；每個語言內依序為 管理員覆寫 → 本次執行插件註冊的預設 → 資料庫中的預設。
 * 「資料庫中的預設」只在 {@code storeDefaults} 開啟時才會讀寫；關閉時資料庫只存管理員覆寫與玩家語言。
 */
public final class I18nService implements I18n {
    private final Logger logger;
    private final String defaultLocale;
    private final I18nStorage storage;
    private final boolean storeDefaults;
    private final Function<UUID, Locale> clientLocale;
    private final ExecutorService db;

    /** id（namespace:key）→ 語言 → 文本 */
    private final Map<String, Map<String, String>> registered = new ConcurrentHashMap<>();
    private volatile Map<String, Map<String, String>> storedDefaults = new ConcurrentHashMap<>();
    private volatile Map<String, Map<String, String>> custom = new ConcurrentHashMap<>();
    private final Map<UUID, String> chosen = new ConcurrentHashMap<>();
    /** 尚未寫入資料庫的玩家語言；Optional.empty() 表示要刪除該列 */
    private final Map<UUID, Optional<String>> pendingLocaleWrites = new ConcurrentHashMap<>();

    /**
     * @param storage       null 表示只用記憶體
     * @param storeDefaults 是否把插件註冊的預設文本寫入、並從資料庫讀回
     * @param clientLocale  取得線上玩家的客戶端語言；不在線或未知時回傳 null
     */
    public I18nService(Logger logger, String defaultLocale, I18nStorage storage, boolean storeDefaults,
                       Function<UUID, Locale> clientLocale) {
        this.logger = logger;
        this.defaultLocale = Locales.requireLocale(defaultLocale);
        this.storage = storage;
        this.storeDefaults = storeDefaults;
        this.clientLocale = clientLocale;
        this.db = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "EssentialsI18N-DB");
            t.setDaemon(true);
            return t;
        });
    }

    public boolean persistent() {
        return storage != null;
    }

    /** 啟動時同步載入；失敗時記錄錯誤並以空資料繼續。 */
    public void load() {
        if (storage == null) {
            return;
        }
        try {
            apply(storage.loadAll(storeDefaults));
        } catch (Exception e) {
            logger.error("Failed to load texts from database", e);
        }
    }

    public record ReloadResult(int texts, int players) {
    }

    /** 從資料庫重新載入文本與玩家語言；有儲存預設文本時，補寫資料庫缺少的已註冊預設文本。 */
    public CompletableFuture<ReloadResult> reload() {
        if (storage == null) {
            return CompletableFuture.completedFuture(new ReloadResult(0, chosen.size()));
        }
        return CompletableFuture.supplyAsync(() -> {
            try {
                Snapshot snapshot = storage.loadAll(storeDefaults);
                apply(snapshot);
                if (storeDefaults) {
                    resyncRegistered();
                }
                return new ReloadResult(snapshot.texts().size(), snapshot.playerLocales().size());
            } catch (Exception e) {
                throw new IllegalStateException(e.getMessage(), e);
            }
        }, db);
    }

    private void apply(Snapshot snapshot) {
        Map<String, Map<String, String>> newDefaults = new ConcurrentHashMap<>();
        Map<String, Map<String, String>> newCustom = new ConcurrentHashMap<>();
        for (TextRow row : snapshot.texts()) {
            String locale = Locales.normalize(row.locale());
            if (locale == null || !Locales.isNamespace(row.namespace()) || !Locales.isKey(row.key())) {
                continue;
            }
            if (row.source() == Source.DEFAULT && !storeDefaults) {
                continue;
            }
            Map<String, Map<String, String>> target = row.source() == Source.CUSTOM ? newCustom : newDefaults;
            target.computeIfAbsent(id(row.namespace(), row.key()), k -> new ConcurrentHashMap<>())
                .put(locale, row.content());
        }
        storedDefaults = newDefaults;
        custom = newCustom;
        chosen.clear();
        snapshot.playerLocales().forEach((uuid, locale) -> {
            String n = Locales.normalize(locale);
            if (n != null) {
                chosen.put(uuid, n);
            }
        });
    }

    /** reload 後：本次註冊、但資料庫沒有或內容不同的預設文本，寫回資料庫。在 db 執行緒呼叫。 */
    private void resyncRegistered() throws Exception {
        Map<String, Map<String, String>> pending = new HashMap<>(); // "namespace|locale" → key → text
        registered.forEach((id, byLocale) -> byLocale.forEach((locale, text) -> {
            if (!Objects.equals(lookupIn(storedDefaults, id, locale), text)) {
                int sep = id.indexOf(':');
                pending.computeIfAbsent(id.substring(0, sep) + '|' + locale, k -> new LinkedHashMap<>())
                    .put(id.substring(sep + 1), text);
                storedDefaults.computeIfAbsent(id, k -> new ConcurrentHashMap<>()).put(locale, text);
            }
        }));
        for (var e : pending.entrySet()) {
            String[] parts = e.getKey().split("\\|", 2);
            storage.upsertDefaults(parts[0], parts[1], e.getValue());
        }
    }

    // ---- I18n ----

    @Override
    public String defaultLocale() {
        return defaultLocale;
    }

    @Override
    public Set<String> availableLocales() {
        Set<String> out = new TreeSet<>();
        out.add(defaultLocale);
        for (Map<String, Map<String, String>> map : java.util.List.of(registered, storedDefaults, custom)) {
            map.values().forEach(byLocale -> out.addAll(byLocale.keySet()));
        }
        return out;
    }

    @Override
    public void registerDefaults(String namespace, String locale, Map<String, String> texts) {
        Locales.requireNamespace(namespace);
        String loc = Locales.requireLocale(locale);
        Map<String, String> changed = new LinkedHashMap<>();
        for (Map.Entry<String, String> e : texts.entrySet()) {
            Locales.requireKey(e.getKey());
            Objects.requireNonNull(e.getValue(), "text");
        }
        for (Map.Entry<String, String> e : texts.entrySet()) {
            String id = id(namespace, e.getKey());
            registered.computeIfAbsent(id, k -> new ConcurrentHashMap<>()).put(loc, e.getValue());
            if (storeDefaults && !Objects.equals(lookupIn(storedDefaults, id, loc), e.getValue())) {
                changed.put(e.getKey(), e.getValue());
                storedDefaults.computeIfAbsent(id, k -> new ConcurrentHashMap<>()).put(loc, e.getValue());
            }
        }
        if (!changed.isEmpty() && storage != null) {
            write(() -> storage.upsertDefaults(namespace, loc, changed),
                "save " + changed.size() + " default texts for " + namespace + " [" + loc + "]");
        }
    }

    @Override
    public void registerDefaults(String namespace, String locale, InputStream yaml) {
        registerDefaults(namespace, locale, YamlTexts.parse(yaml));
    }

    @Override
    public Messages namespace(String namespace) {
        return new NamespacedMessages(this, namespace);
    }

    @Override
    public String localeOf(UUID playerId) {
        String c = chosen.get(playerId);
        if (c != null) {
            return c;
        }
        String client = Locales.normalize(clientLocale.apply(playerId));
        return client != null ? client : defaultLocale;
    }

    @Override
    public Optional<String> chosenLocale(UUID playerId) {
        return Optional.ofNullable(chosen.get(playerId));
    }

    /**
     * 語言沒變時不寫入。同一位玩家尚未寫入的變更會合併：佇列中每位玩家最多一筆，寫入時取最新值，
     * 避免玩家狂刷 /lang 讓寫入佇列無限增長。
     */
    @Override
    public CompletableFuture<Void> setChosenLocale(UUID playerId, String locale) {
        String loc = locale == null ? null : Locales.requireLocale(locale);
        String previous = loc == null ? chosen.remove(playerId) : chosen.put(playerId, loc);
        if (storage == null || Objects.equals(previous, loc)) {
            return CompletableFuture.completedFuture(null);
        }
        if (pendingLocaleWrites.put(playerId, Optional.ofNullable(loc)) != null) {
            return CompletableFuture.completedFuture(null); // 已有排隊中的寫入，會寫入最新值
        }
        return write(() -> {
            Optional<String> latest = pendingLocaleWrites.remove(playerId);
            if (latest != null) {
                storage.setPlayerLocale(playerId, latest.orElse(null));
            }
        }, "save language of " + playerId);
    }

    @Override
    public Optional<String> raw(String locale, String namespace, String key) {
        String id = id(namespace, key);
        String loc = Locales.normalize(locale);
        String text = loc == null ? null : lookup(id, loc);
        if (text == null && !defaultLocale.equals(loc)) {
            text = lookup(id, defaultLocale);
        }
        return Optional.ofNullable(text);
    }

    @Override
    public String text(String locale, String namespace, String key, Object... args) {
        return TextFormatter.plain(component(locale, namespace, key, args));
    }

    @Override
    public Component component(String locale, String namespace, String key, Object... args) {
        return raw(locale, namespace, key)
            .map(t -> TextFormatter.format(t, args))
            .orElseGet(() -> Component.text(id(namespace, key)));
    }

    // ---- 管理功能 ----

    /** 該語言實際生效的文本來源，給 /i18n get 顯示用。 */
    public Optional<String> exact(String locale, String namespace, String key) {
        return Optional.ofNullable(lookup(id(namespace, key), locale));
    }

    public CompletableFuture<Void> setCustom(String namespace, String key, String locale, String content) {
        Locales.requireNamespace(namespace);
        Locales.requireKey(key);
        String loc = Locales.requireLocale(locale);
        custom.computeIfAbsent(id(namespace, key), k -> new ConcurrentHashMap<>()).put(loc, content);
        return write(() -> {
            if (storage != null) {
                storage.setCustom(namespace, key, loc, content);
            }
        }, "save custom text " + id(namespace, key) + " [" + loc + "]");
    }

    /** @return 是否原本有覆寫 */
    public boolean resetCustom(String namespace, String key, String locale) {
        Locales.requireNamespace(namespace);
        Locales.requireKey(key);
        String loc = Locales.requireLocale(locale);
        Map<String, String> byLocale = custom.get(id(namespace, key));
        boolean existed = byLocale != null && byLocale.remove(loc) != null;
        write(() -> {
            if (storage != null) {
                storage.deleteCustom(namespace, key, loc);
            }
        }, "delete custom text " + id(namespace, key) + " [" + loc + "]");
        return existed;
    }

    /** 玩家登入時呼叫（阻塞）：重新讀取該玩家的語言，讓其他伺服器做的變更生效。 */
    public void refreshPlayerBlocking(UUID playerId) {
        if (storage == null) {
            return;
        }
        try {
            String loc = Locales.normalize(storage.loadPlayerLocale(playerId));
            if (loc == null) {
                chosen.remove(playerId);
            } else {
                chosen.put(playerId, loc);
            }
        } catch (Exception e) {
            logger.warn("Failed to load language of {}: {}", playerId, e.toString());
        }
    }

    public void close() {
        db.shutdown();
        try {
            if (!db.awaitTermination(10, TimeUnit.SECONDS)) {
                logger.warn("Timed out waiting for pending database writes");
                db.shutdownNow();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        if (storage != null) {
            storage.close();
        }
    }

    // ---- 內部 ----

    private interface Io {
        void run() throws Exception;
    }

    private CompletableFuture<Void> write(Io io, String what) {
        if (storage == null) {
            return CompletableFuture.completedFuture(null);
        }
        return CompletableFuture.runAsync(() -> {
            try {
                io.run();
            } catch (Exception e) {
                logger.error("Failed to {}", what, e);
                throw new IllegalStateException(e.getMessage(), e);
            }
        }, db);
    }

    private String lookup(String id, String locale) {
        String t = lookupIn(custom, id, locale);
        if (t == null) {
            t = lookupIn(registered, id, locale);
        }
        if (t == null) {
            t = lookupIn(storedDefaults, id, locale);
        }
        return t;
    }

    private static String lookupIn(Map<String, Map<String, String>> map, String id, String locale) {
        Map<String, String> byLocale = map.get(id);
        return byLocale == null ? null : byLocale.get(locale);
    }

    private static String id(String namespace, String key) {
        return namespace + ':' + key;
    }
}

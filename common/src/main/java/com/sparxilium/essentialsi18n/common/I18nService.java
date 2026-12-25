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
import java.util.List;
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
 * Implementation of {@link I18n}: at startup all texts and player languages are loaded from the database into memory
 * and lookups only read memory; the database is written only when content changes, in order, on one background thread.
 * <br>{@link I18n} 的實作：啟動時從資料庫載入全部文本與玩家語言到記憶體，查詢只讀記憶體；
 * 只有內容改變時才寫入資料庫，寫入在單一背景執行緒依序執行。
 *
 * <p>Changes made in the database by other servers (proxy/other backends) are not synced automatically; run reload.
 * The exception is player languages: a player's row is re-read when they log in.
 * <br>其他伺服器（proxy／其他後端）改了資料庫不會自動同步，需執行 reload；
 * 例外是玩家語言，會在玩家登入時重新讀取該玩家那一列。
 *
 * <p>Lookup order: requested locale → default locale; within each locale administrator override → defaults registered
 * by plugins in this run → defaults stored in the database. The last layer is only read and written when
 * {@code storeDefaults} is on; otherwise the database only holds overrides and player languages.
 * <br>文本查找順序：指定語言 → 預設語言；每個語言內依序為 管理員覆寫 → 本次執行插件註冊的預設 → 資料庫中的預設。
 * 「資料庫中的預設」只在 {@code storeDefaults} 開啟時才會讀寫；關閉時資料庫只存管理員覆寫與玩家語言。
 */
public final class I18nService implements I18n {
    private final Logger logger;
    private final String defaultLocale;
    private final I18nStorage storage;
    private final boolean storeDefaults;
    private final Function<UUID, Locale> clientLocale;
    // The single "EssentialsI18N-DB" thread: every database write runs here, in order
    // 唯一的「EssentialsI18N-DB」執行緒：所有資料庫寫入都在這裡依序執行
    private final ExecutorService db;

    // All text maps: id (namespace:key) → locale → text
    // 所有文本 Map：id（namespace:key）→ 語言 → 文本
    // Defaults registered by plugins in this run (memory only)
    // 本次執行由插件註冊的預設文本（只在記憶體）
    private final Map<String, Map<String, String>> registered = new ConcurrentHashMap<>();
    // Defaults read from the database (only when storeDefaults); replaced as a whole on reload, hence volatile
    // 從資料庫讀到的預設文本（只在 storeDefaults 時）；reload 時整個換掉，所以用 volatile
    private volatile Map<String, Map<String, String>> storedDefaults = new ConcurrentHashMap<>();
    // Administrator overrides (/i18n set)
    // 管理員覆寫（/i18n set）
    private volatile Map<String, Map<String, String>> custom = new ConcurrentHashMap<>();
    // Player UUID → language chosen with /lang
    // 玩家 UUID → 用 /lang 自選的語言
    private volatile Map<UUID, String> chosen = new ConcurrentHashMap<>();
    // Changes not yet saved: UUID (player language) or TextKey (override) → value
    // 尚未存進資料庫的變更：UUID（玩家語言）或 TextKey（覆寫）→ 值
    private final PendingWrites pending;
    // Makes "change memory + queue the write" one step, so logins and reloads never see one without the other
    // 讓「改記憶體＋排入寫入」成為一個步驟，登入與 reload 不會只看到其中一半
    private final Object lock = new Object();
    // Counts language changes, to notice one that happens while a login reads the database
    // 語言變更次數，用來發現登入讀取資料庫期間發生的變更
    private long languageChanges;
    // Result of availableLocales(); null = compute again
    // availableLocales() 的結果；null = 需要重新計算
    private volatile Set<String> localesCache;

    /**
     * Identifies an administrator override in {@link PendingWrites}.
     * <br>在 {@link PendingWrites} 中識別一筆管理員覆寫。
     *
     * @param id     namespace:key / namespace:key
     * @param locale the locale / 語言代碼
     */
    private record TextKey(String id, String locale) {
    }

    /**
     * Creates the service; call {@link #load()} before use.
     * <br>建立服務；使用前先呼叫 {@link #load()}。
     *
     * @param logger        the platform logger / 平台的 logger
     * @param defaultLocale the server default locale / 伺服器預設語言
     * @param storage       null means memory only / null 表示只用記憶體
     * @param storeDefaults whether plugin default texts are written to and read back from the database
     *                      / 是否把插件註冊的預設文本寫入、並從資料庫讀回
     * @param clientLocale  returns an online player's client language; null when offline or unknown
     *                      / 取得線上玩家的客戶端語言；不在線或未知時回傳 null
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
            // Daemon: never keeps the JVM alive; close() waits for pending writes instead
            // daemon：不會讓 JVM 無法結束；由 close() 等待尚未完成的寫入
            t.setDaemon(true);
            return t;
        });
        this.pending = new PendingWrites(logger, db);
    }

    /**
     * Whether a database is in use (false = memory-only mode).
     * <br>是否有使用資料庫（false = memory-only 模式）。
     *
     * @return whether data is persisted / 資料是否會保存
     */
    public boolean persistent() {
        return storage != null;
    }

    /**
     * Loads synchronously at startup; on failure logs an error and continues with empty data.
     * <br>啟動時同步載入；失敗時記錄錯誤並以空資料繼續。
     */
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

    /**
     * Result of {@link #reload()}.
     * <br>{@link #reload()} 的結果。
     *
     * @param texts   number of text rows loaded / 載入的文本筆數
     * @param players number of player languages loaded / 載入的玩家語言數
     */
    public record ReloadResult(int texts, int players) {
    }

    /**
     * Reloads texts and player languages from the database on the DB thread; when default texts are stored,
     * registered defaults missing from the database are written back.
     * <br>在 DB 執行緒從資料庫重新載入文本與玩家語言；有儲存預設文本時，補寫資料庫缺少的已註冊預設文本。
     *
     * @return completes with the counts, or exceptionally on database errors / 完成時帶筆數；資料庫錯誤時以例外完成
     */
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

    /**
     * Replaces the in-memory data with a snapshot. Rows with an invalid format (e.g. edited by hand) are skipped.
     * <br>以快照取代記憶體中的資料。格式不正確的列（例如手動修改過）會略過。
     *
     * @param snapshot data from the database / 資料庫的資料
     */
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
        Map<UUID, String> newChosen = new ConcurrentHashMap<>();
        snapshot.playerLocales().forEach((uuid, locale) -> {
            String n = Locales.normalize(locale);
            if (n != null) {
                newChosen.put(uuid, n);
            }
        });
        synchronized (lock) {
            // Changes made while loading, or not saved yet, are newer than the snapshot
            // 載入期間的變更、或還沒存的變更，都比快照新
            pending.snapshot().forEach((key, value) -> {
                if (key instanceof UUID uuid) {
                    if (value.isPresent()) {
                        newChosen.put(uuid, value.get());
                    } else {
                        newChosen.remove(uuid);
                    }
                } else if (key instanceof TextKey text) {
                    Map<String, String> byLocale = newCustom.computeIfAbsent(text.id(), k -> new ConcurrentHashMap<>());
                    if (value.isPresent()) {
                        byLocale.put(text.locale(), value.get());
                    } else {
                        byLocale.remove(text.locale());
                    }
                }
            });
            // Swap whole maps so readers never see a half-loaded state
            // 整個 Map 一次換掉，讀取端不會看到載入一半的狀態
            storedDefaults = newDefaults;
            custom = newCustom;
            chosen = newChosen;
            localesCache = null;
        }
    }

    /**
     * After reload: writes back defaults registered in this run that the database lacks or has differently.
     * Called on the DB thread.
     * <br>reload 後：本次註冊、但資料庫沒有或內容不同的預設文本，寫回資料庫。在 db 執行緒呼叫。
     *
     * @throws Exception on database errors / 資料庫錯誤
     */
    private void resyncRegistered() throws Exception {
        // Grouped as "namespace|locale" → key → text, so each group is one batch ("|" never appears in a namespace)
        // 以「namespace|語言」→ key → 文本 分組，每組一次批次寫入（namespace 不會含「|」）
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

    /**
     * See {@link I18n}.
     * <br>見 {@link I18n}。
     */
    @Override
    public String defaultLocale() {
        return defaultLocale;
    }

    /**
     * See {@link I18n}.
     * <br>見 {@link I18n}。
     */
    @Override
    public Set<String> availableLocales() {
        Set<String> cached = localesCache;
        if (cached == null) {
            synchronized (lock) {
                cached = new TreeSet<>();
                cached.add(defaultLocale);
                for (Map<String, Map<String, String>> map : List.of(registered, storedDefaults, custom)) {
                    for (Map<String, String> byLocale : map.values()) {
                        cached.addAll(byLocale.keySet());
                    }
                }
                localesCache = cached;
            }
        }
        return new TreeSet<>(cached);
    }

    /**
     * See {@link I18n}. Every key is validated before anything is stored, so a bad key registers nothing.
     * <br>見 {@link I18n}。先檢查所有 key 再儲存，有錯誤的 key 時一筆都不會註冊。
     */
    @Override
    public void registerDefaults(String namespace, String locale, Map<String, String> texts) {
        Locales.requireNamespace(namespace);
        String loc = Locales.requireLocale(locale);
        Map<String, String> changed = new LinkedHashMap<>();
        for (Map.Entry<String, String> e : texts.entrySet()) {
            Locales.requireKey(e.getKey());
            Objects.requireNonNull(e.getValue(), "text");
        }
        synchronized (lock) {
            for (Map.Entry<String, String> e : texts.entrySet()) {
                String id = id(namespace, e.getKey());
                registered.computeIfAbsent(id, k -> new ConcurrentHashMap<>()).put(loc, e.getValue());
                // Only texts that differ from the database are written
                // 只寫入和資料庫不同的文本
                if (storeDefaults && !Objects.equals(lookupIn(storedDefaults, id, loc), e.getValue())) {
                    changed.put(e.getKey(), e.getValue());
                    storedDefaults.computeIfAbsent(id, k -> new ConcurrentHashMap<>()).put(loc, e.getValue());
                }
            }
            localesCache = null;
        }
        if (!changed.isEmpty() && storage != null) {
            // On a retry write what is registered by then, so an old batch cannot undo a newer registration
            // 重試時寫入當下註冊的內容，舊的批次不會蓋掉較新的註冊
            pending.put(new Object(), Optional.empty(),
                "save " + changed.size() + " default texts for " + namespace + " [" + loc + "]", () -> {
                    changed.replaceAll((key, text) -> {
                        String now = lookupIn(registered, id(namespace, key), loc);
                        return now == null ? text : now;
                    });
                    storage.upsertDefaults(namespace, loc, changed);
                });
        }
    }

    /**
     * See {@link I18n}.
     * <br>見 {@link I18n}。
     */
    @Override
    public void registerDefaults(String namespace, String locale, InputStream yaml) {
        registerDefaults(namespace, locale, YamlTexts.parse(yaml));
    }

    /**
     * See {@link I18n}.
     * <br>見 {@link I18n}。
     */
    @Override
    public Messages namespace(String namespace) {
        return new NamespacedMessages(this, namespace);
    }

    /**
     * See {@link I18n}.
     * <br>見 {@link I18n}。
     */
    @Override
    public String localeOf(UUID playerId) {
        String c = chosen.get(playerId);
        if (c != null) {
            return c;
        }
        String client = Locales.normalize(clientLocale.apply(playerId));
        return client != null ? client : defaultLocale;
    }

    /**
     * See {@link I18n}.
     * <br>見 {@link I18n}。
     */
    @Override
    public Optional<String> chosenLocale(UUID playerId) {
        return Optional.ofNullable(chosen.get(playerId));
    }

    /**
     * Always queues a write, even when memory already has this language: another server may have changed the row since.
     * Unsaved changes of the same player are merged (see {@link PendingWrites}), so spamming /lang cannot grow the queue.
     * <br>一律排入寫入，即使記憶體中已是這個語言：資料庫那列可能已被其他伺服器改掉。
     * 同一位玩家尚未儲存的變更會合併（見 {@link PendingWrites}），狂刷 /lang 不會讓佇列變長。
     */
    @Override
    public CompletableFuture<Void> setChosenLocale(UUID playerId, String locale) {
        String loc = locale == null ? null : Locales.requireLocale(locale);
        synchronized (lock) {
            languageChanges++;
            if (loc == null) {
                chosen.remove(playerId);
            } else {
                chosen.put(playerId, loc);
            }
            if (storage == null) {
                return CompletableFuture.completedFuture(null);
            }
            return pending.put(playerId, Optional.ofNullable(loc), "save language of " + playerId,
                () -> storage.setPlayerLocale(playerId, loc));
        }
    }

    /**
     * See {@link I18n}.
     * <br>見 {@link I18n}。
     */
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

    /**
     * See {@link I18n}.
     * <br>見 {@link I18n}。
     */
    @Override
    public String text(String locale, String namespace, String key, Object... args) {
        return TextFormatter.plain(component(locale, namespace, key, args));
    }

    /**
     * See {@link I18n}.
     * <br>見 {@link I18n}。
     */
    @Override
    public Component component(String locale, String namespace, String key, Object... args) {
        return raw(locale, namespace, key)
            .map(t -> TextFormatter.format(t, args))
            .orElseGet(() -> Component.text(id(namespace, key)));
    }

    // ---- Administration / 管理功能 ----

    /**
     * The text actually in effect for exactly this locale (no fallback), for /i18n get.
     * <br>該語言實際生效的文本（不回退），給 /i18n get 顯示用。
     *
     * @param locale    the normalised locale / 正規化後的語言代碼
     * @param namespace the namespace / namespace
     * @param key       the key / key
     * @return the text, or empty / 文本；沒有時為空
     */
    public Optional<String> exact(String locale, String namespace, String key) {
        return Optional.ofNullable(lookup(id(namespace, key), locale));
    }

    /**
     * Saves an administrator override: memory immediately, database in the background.
     * <br>儲存管理員覆寫：記憶體立即更新，資料庫在背景寫入。
     *
     * @param namespace the namespace / namespace
     * @param key       the key / key
     * @param locale    the locale / 語言代碼
     * @param content   the MiniMessage text / MiniMessage 文本
     * @return completes when the database write finishes / 資料庫寫入完成時完成
     * @throws IllegalArgumentException if a value is malformed / 值格式不正確
     */
    public CompletableFuture<Void> setCustom(String namespace, String key, String locale, String content) {
        Locales.requireNamespace(namespace);
        Locales.requireKey(key);
        String loc = Locales.requireLocale(locale);
        String id = id(namespace, key);
        synchronized (lock) {
            custom.computeIfAbsent(id, k -> new ConcurrentHashMap<>()).put(loc, content);
            localesCache = null;
            if (storage == null) {
                return CompletableFuture.completedFuture(null);
            }
            return pending.put(new TextKey(id, loc), Optional.of(content), "save custom text " + id + " [" + loc + "]",
                () -> storage.setCustom(namespace, key, loc, content));
        }
    }

    /**
     * Removes an administrator override. The database delete runs even when memory had none,
     * in case another server wrote it.
     * <br>移除管理員覆寫。即使記憶體中沒有也會刪除資料庫那列，以防是其他伺服器寫入的。
     *
     * @param namespace the namespace / namespace
     * @param key       the key / key
     * @param locale    the locale / 語言代碼
     * @return whether an override existed in memory / 記憶體中原本是否有覆寫
     * @throws IllegalArgumentException if a value is malformed / 值格式不正確
     */
    public boolean resetCustom(String namespace, String key, String locale) {
        Locales.requireNamespace(namespace);
        Locales.requireKey(key);
        String loc = Locales.requireLocale(locale);
        String id = id(namespace, key);
        synchronized (lock) {
            Map<String, String> byLocale = custom.get(id);
            boolean existed = byLocale != null && byLocale.remove(loc) != null;
            localesCache = null;
            if (storage != null) {
                pending.put(new TextKey(id, loc), Optional.empty(), "delete custom text " + id + " [" + loc + "]",
                    () -> storage.deleteCustom(namespace, key, loc));
            }
            return existed;
        }
    }

    /**
     * Called on player login (blocking): re-reads the player's language so changes from other servers take effect.
     * A change not saved yet is newer than the database and wins. Errors are logged and the cached value is kept.
     * <br>玩家登入時呼叫（阻塞）：重新讀取該玩家的語言，讓其他伺服器做的變更生效。
     * 還沒存的變更比資料庫新，以它為準。錯誤只記錄，保留快取的值。
     *
     * @param playerId the player's UUID / 玩家 UUID
     */
    public void refreshPlayerBlocking(UUID playerId) {
        if (storage == null) {
            return;
        }
        try {
            // Read again when a language changed meanwhile; three times is plenty, changes are rare
            // 讀取期間有語言變更就重讀；變更很少，三次就夠
            for (int attempt = 1; ; attempt++) {
                long before;
                synchronized (lock) {
                    if (pending.get(playerId) != null) {
                        return;
                    }
                    before = languageChanges;
                }
                String loc = Locales.normalize(storage.loadPlayerLocale(playerId));
                synchronized (lock) {
                    if (languageChanges != before && attempt < 3) {
                        continue;
                    }
                    if (pending.get(playerId) != null) {
                        return;
                    }
                    if (loc == null) {
                        chosen.remove(playerId);
                    } else {
                        chosen.put(playerId, loc);
                    }
                    return;
                }
            }
        } catch (Exception e) {
            logger.warn("Failed to load language of {}: {}", playerId, e.toString());
        }
    }

    /**
     * Waits up to 10 seconds for pending writes, then closes the storage.
     * <br>最多等 10 秒寫完尚未完成的寫入，然後關閉儲存。
     */
    public void close() {
        pending.close();
        db.shutdown();
        try {
            if (!db.awaitTermination(10, TimeUnit.SECONDS)) {
                db.shutdownNow();
            }
            int lost = pending.snapshot().size();
            if (lost > 0) {
                logger.error("{} database changes could not be saved before shutdown and are lost", lost);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        if (storage != null) {
            storage.close();
        }
    }

    // ---- Internal / 內部 ----

    /**
     * Looks up one locale: override → registered default → stored default.
     * <br>查單一語言：覆寫 → 註冊的預設 → 資料庫的預設。
     *
     * @param id     namespace:key / namespace:key
     * @param locale the locale / 語言代碼
     * @return the text, or null / 文本，或 null
     */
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

    /**
     * Looks up one layer.
     * <br>查單一層。
     *
     * @param map    the layer / 層
     * @param id     namespace:key / namespace:key
     * @param locale the locale / 語言代碼
     * @return the text, or null / 文本，或 null
     */
    private static String lookupIn(Map<String, Map<String, String>> map, String id, String locale) {
        Map<String, String> byLocale = map.get(id);
        return byLocale == null ? null : byLocale.get(locale);
    }

    /**
     * The map key of a text.
     * <br>文本在 Map 中的 key。
     *
     * @param namespace the namespace / namespace
     * @param key       the key / key
     * @return {@code namespace:key}
     */
    private static String id(String namespace, String key) {
        return namespace + ':' + key;
    }
}

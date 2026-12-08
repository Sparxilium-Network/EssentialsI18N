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
    private final Map<UUID, String> chosen = new ConcurrentHashMap<>();
    // Player languages not yet written to the database; Optional.empty() means delete the row
    // 尚未寫入資料庫的玩家語言；Optional.empty() 表示要刪除該列
    private final Map<UUID, Optional<String>> pendingLocaleWrites = new ConcurrentHashMap<>();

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
        // Swap whole maps so readers never see a half-loaded state
        // 整個 Map 一次換掉，讀取端不會看到載入一半的狀態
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
        Set<String> out = new TreeSet<>();
        out.add(defaultLocale);
        for (Map<String, Map<String, String>> map : java.util.List.of(registered, storedDefaults, custom)) {
            map.values().forEach(byLocale -> out.addAll(byLocale.keySet()));
        }
        return out;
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
        if (!changed.isEmpty() && storage != null) {
            write(() -> storage.upsertDefaults(namespace, loc, changed),
                "save " + changed.size() + " default texts for " + namespace + " [" + loc + "]");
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
     * Nothing is written when the language is unchanged. Unwritten changes for the same player are merged: at most one
     * queued write per player, which writes the latest value, so spamming /lang cannot grow the queue without limit.
     * <br>語言沒變時不寫入。同一位玩家尚未寫入的變更會合併：佇列中每位玩家最多一筆，寫入時取最新值，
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
            // A write is already queued and will write the latest value
            return CompletableFuture.completedFuture(null); // 已有排隊中的寫入，會寫入最新值
        }
        return write(() -> {
            Optional<String> latest = pendingLocaleWrites.remove(playerId);
            if (latest != null) {
                storage.setPlayerLocale(playerId, latest.orElse(null));
            }
        }, "save language of " + playerId);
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
        custom.computeIfAbsent(id(namespace, key), k -> new ConcurrentHashMap<>()).put(loc, content);
        return write(() -> {
            if (storage != null) {
                storage.setCustom(namespace, key, loc, content);
            }
        }, "save custom text " + id(namespace, key) + " [" + loc + "]");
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
        Map<String, String> byLocale = custom.get(id(namespace, key));
        boolean existed = byLocale != null && byLocale.remove(loc) != null;
        write(() -> {
            if (storage != null) {
                storage.deleteCustom(namespace, key, loc);
            }
        }, "delete custom text " + id(namespace, key) + " [" + loc + "]");
        return existed;
    }

    /**
     * Called on player login (blocking): re-reads the player's language so changes from other servers take effect.
     * Errors are logged and the cached value is kept.
     * <br>玩家登入時呼叫（阻塞）：重新讀取該玩家的語言，讓其他伺服器做的變更生效。錯誤只記錄，保留快取的值。
     *
     * @param playerId the player's UUID / 玩家 UUID
     */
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

    /**
     * Waits up to 10 seconds for pending writes, then closes the storage.
     * <br>最多等 10 秒寫完尚未完成的寫入，然後關閉儲存。
     */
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

    // ---- Internal / 內部 ----

    /**
     * A database operation that may throw.
     * <br>可能拋出例外的資料庫操作。
     */
    private interface Io {
        /**
         * Runs the operation.
         * <br>執行操作。
         *
         * @throws Exception on database errors / 資料庫錯誤
         */
        void run() throws Exception;
    }

    /**
     * Queues a database write on the DB thread; failures are logged.
     * <br>把資料庫寫入排進 DB 執行緒；失敗時記錄錯誤。
     *
     * @param io   the operation / 操作
     * @param what description for the error log / 錯誤日誌中的描述
     * @return completes when written, or exceptionally on failure / 寫入完成時完成；失敗時以例外完成
     */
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

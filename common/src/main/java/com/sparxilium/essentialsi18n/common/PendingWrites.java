package com.sparxilium.essentialsi18n.common;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;

/**
 * Database writes that are not saved yet. Each key keeps only its latest value, so spamming a command cannot grow the
 * queue. An entry stays here until the database has confirmed it: a failed write is retried, and logins and reloads can
 * ask for the unsaved value instead of trusting an older row.
 * <br>尚未存進資料庫的寫入。每個 key 只保留最新的值，洗指令不會讓佇列變長。
 * 項目會保留到資料庫確認寫入為止：失敗會重試，登入與 reload 也能查到還沒存的值，不會誤信資料庫的舊資料。
 */
final class PendingWrites {
    private static final int FIRST_RETRY_SECONDS = 5;
    private static final int MAX_RETRY_SECONDS = 60;
    // After this many failures in a row the database is assumed to be down and the pass stops
    // 連續失敗這麼多次就視為資料庫斷線，結束這一輪
    private static final int FAILURES_PER_PASS = 3;
    // An entry that keeps failing while others succeed is rejected by the database itself; give up on it
    // 其他項目都能寫入、只有它一直失敗，表示是資料庫拒絕這筆內容，放棄它
    private static final int MAX_REJECTED_ATTEMPTS = 5;

    /**
     * Saves one value.
     * <br>儲存一個值。
     */
    interface Saver {
        /**
         * Writes to the database.
         * <br>寫入資料庫。
         *
         * @throws Exception on database errors / 資料庫錯誤
         */
        void save() throws Exception;
    }

    /**
     * One unsaved value.
     * <br>一個尚未儲存的值。
     */
    private static final class Entry {
        private final Optional<String> value;
        private final String what;
        private final Saver saver;
        private final CompletableFuture<Void> done;
        // Only used on the DB thread
        // 只在 DB 執行緒使用
        private int attempts;

        private Entry(Optional<String> value, String what, Saver saver, CompletableFuture<Void> done) {
            this.value = value;
            this.what = what;
            this.saver = saver;
            this.done = done;
        }
    }

    private final Logger logger;
    private final ExecutorService db;
    // Guarded by this; insertion order = write order
    // 以 this 同步；加入順序就是寫入順序
    private final Map<Object, Entry> entries = new LinkedHashMap<>();
    // A pass is queued, running or waiting for its retry time
    // 已有一輪寫入在排隊、執行中或等待重試
    private boolean scheduled;
    private boolean closed;
    // 0 = the last pass had no failure
    // 0 = 上一輪沒有失敗
    private int retrySeconds;

    /**
     * Creates an empty queue.
     * <br>建立空的佇列。
     *
     * @param logger logs failures / 記錄失敗
     * @param db     the single DB thread / 唯一的 DB 執行緒
     */
    PendingWrites(Logger logger, ExecutorService db) {
        this.logger = logger;
        this.db = db;
    }

    /**
     * Queues a value, replacing an unsaved older value of the same key.
     * <br>排入一個值；同一個 key 還沒存的舊值會被取代。
     *
     * @param key   what is written, compared with equals / 寫入的對象，以 equals 比較
     * @param value the value reported by {@link #get(Object)}; empty = delete / {@link #get(Object)} 回報的值；empty 表示刪除
     * @param what  description for the log / 日誌中的描述
     * @param saver writes the value / 寫入這個值
     * @return completes when this or a newer value of the key is saved, exceptionally when an attempt fails (it is still
     *         retried) / 這個值或同 key 更新的值寫入後完成；嘗試失敗時以例外完成（仍會重試）
     */
    synchronized CompletableFuture<Void> put(Object key, Optional<String> value, String what, Saver saver) {
        if (closed) {
            return CompletableFuture.failedFuture(new IllegalStateException("EssentialsI18N is shutting down"));
        }
        Entry old = entries.get(key);
        CompletableFuture<Void> done = old != null && !old.done.isDone() ? old.done : new CompletableFuture<>();
        entries.put(key, new Entry(value, what, saver, done));
        if (!scheduled) {
            scheduled = true;
            db.execute(this::flush);
        }
        return done;
    }

    /**
     * The unsaved value of a key.
     * <br>某個 key 尚未儲存的值。
     *
     * @param key the key / key
     * @return null when nothing is unsaved; an empty Optional means a pending delete
     *         / 沒有未儲存的值時為 null；空的 Optional 表示等待刪除
     */
    synchronized Optional<String> get(Object key) {
        Entry e = entries.get(key);
        return e == null ? null : e.value;
    }

    /**
     * A copy of all unsaved values, in write order.
     * <br>所有尚未儲存的值的副本，依寫入順序。
     *
     * @return key → value; empty = delete / key → 值；empty 表示刪除
     */
    synchronized Map<Object, Optional<String>> snapshot() {
        Map<Object, Optional<String>> out = new LinkedHashMap<>();
        entries.forEach((key, e) -> out.put(key, e.value));
        return out;
    }

    /**
     * Accepts no more values and queues a last attempt for what is left. The caller then shuts the DB thread down.
     * <br>不再接受新的值，並為剩下的內容排入最後一次嘗試；之後由呼叫端關閉 DB 執行緒。
     */
    synchronized void close() {
        closed = true;
        if (!entries.isEmpty()) {
            db.execute(this::flush);
        }
    }

    /**
     * One pass over the entries present at its start. Runs on the DB thread.
     * <br>處理一輪開始時已有的項目。在 DB 執行緒執行。
     */
    private void flush() {
        List<Object> keys;
        synchronized (this) {
            keys = new ArrayList<>(entries.keySet());
        }
        int failuresInRow = 0;
        boolean failed = false;
        boolean saved = false;
        List<Entry> rejected = new ArrayList<>();
        for (Object key : keys) {
            Entry e;
            synchronized (this) {
                e = entries.get(key);
            }
            if (e == null) {
                continue;
            }
            try {
                e.saver.save();
                saved = true;
                failuresInRow = 0;
                boolean latest;
                synchronized (this) {
                    // A newer value may have arrived while saving; then the entry stays for the next pass
                    // 儲存期間可能有更新的值進來，這時項目留給下一輪
                    latest = entries.remove(key, e);
                }
                if (latest) {
                    e.done.complete(null);
                }
            } catch (Exception ex) {
                failed = true;
                e.attempts++;
                synchronized (this) {
                    // Move to the end so one bad entry cannot block the others
                    // 移到最後面，避免一筆有問題的項目擋住其他項目
                    if (entries.remove(key, e)) {
                        entries.put(key, e);
                    }
                }
                if (e.attempts == 1) {
                    logger.error("Failed to {}; will retry", e.what, ex);
                }
                e.done.completeExceptionally(new IllegalStateException(ex.getMessage(), ex));
                if (e.attempts >= MAX_REJECTED_ATTEMPTS) {
                    rejected.add(e);
                }
                if (++failuresInRow >= FAILURES_PER_PASS) {
                    break;
                }
            }
        }
        if (saved) {
            for (Entry e : rejected) {
                synchronized (this) {
                    entries.values().remove(e);
                }
                logger.error("Gave up trying to {}: the database rejected it {} times", e.what, e.attempts);
            }
        }
        scheduleNext(failed, saved);
    }

    /**
     * Decides when the next pass runs.
     * <br>決定下一輪什麼時候執行。
     *
     * @param failed whether any write failed in this pass / 這一輪是否有寫入失敗
     * @param saved  whether any write succeeded in this pass / 這一輪是否有寫入成功
     */
    private synchronized void scheduleNext(boolean failed, boolean saved) {
        if (!failed && retrySeconds > 0) {
            logger.info("Database writes work again");
        }
        if (!failed) {
            retrySeconds = 0;
        } else {
            retrySeconds = saved || retrySeconds == 0 ? FIRST_RETRY_SECONDS : Math.min(retrySeconds * 2, MAX_RETRY_SECONDS);
        }
        if (entries.isEmpty() || closed) {
            // After close() its own final pass handles what is left
            // close() 之後，剩下的由它排入的最後一輪處理
            scheduled = false;
        } else if (failed) {
            CompletableFuture.delayedExecutor(retrySeconds, TimeUnit.SECONDS, db).execute(this::flush);
        } else {
            db.execute(this::flush);
        }
    }
}

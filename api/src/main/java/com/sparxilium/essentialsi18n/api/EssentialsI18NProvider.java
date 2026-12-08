package com.sparxilium.essentialsi18n.api;

import java.util.Optional;

/**
 * Entry point for getting the {@link I18n} instance.
 * <br>取得 {@link I18n} 實例的入口。
 *
 * <p>Paper: declare a dependency on {@code EssentialsI18N} in {@code paper-plugin.yml} ({@code load: BEFORE},
 * {@code join-classpath: true}), or write {@code depend: [EssentialsI18N]} in {@code plugin.yml}.
 * Velocity: add {@code @Dependency(id = "essentialsi18n")} to {@code @Plugin}.
 * <br>Paper：在 {@code paper-plugin.yml} 宣告對 {@code EssentialsI18N} 的相依（{@code load: BEFORE}、
 * {@code join-classpath: true}），或在 {@code plugin.yml} 寫 {@code depend: [EssentialsI18N]}。
 * Velocity：在 {@code @Plugin} 加上 {@code @Dependency(id = "essentialsi18n")}。
 */
public final class EssentialsI18NProvider {
    // volatile: set on the startup thread, read from any thread
    // volatile：在啟動執行緒設定，任何執行緒都會讀取
    private static volatile I18n instance;

    private EssentialsI18NProvider() {
    }

    /**
     * Returns the service; use when EssentialsI18N is a required dependency.
     * <br>取得服務；EssentialsI18N 為必要相依時使用。
     *
     * @return the service / 服務
     * @throws IllegalStateException if EssentialsI18N is not loaded / EssentialsI18N 尚未載入
     */
    public static I18n get() {
        // Read the field once so a concurrent unregister cannot make us return null
        // 只讀一次欄位，避免同時 unregister 時回傳 null
        I18n current = instance;
        if (current == null) {
            throw new IllegalStateException("EssentialsI18N is not loaded");
        }
        return current;
    }

    /**
     * Use when EssentialsI18N is an optional dependency.
     * <br>EssentialsI18N 為選用相依時使用。
     *
     * @return the service, or empty when EssentialsI18N is not loaded / 服務；EssentialsI18N 未載入時為空
     */
    public static Optional<I18n> find() {
        return Optional.ofNullable(instance);
    }

    /**
     * For EssentialsI18N itself only.
     * <br>僅供 EssentialsI18N 本身呼叫。
     *
     * @param i18n the service to publish / 要公開的服務
     * @throws IllegalStateException if a service is already registered / 已經有註冊的服務
     */
    public static synchronized void register(I18n i18n) {
        if (instance != null) {
            throw new IllegalStateException("I18n is already registered");
        }
        instance = i18n;
    }

    /**
     * For EssentialsI18N itself only. Does nothing when another instance is registered.
     * <br>僅供 EssentialsI18N 本身呼叫。註冊的是其他實例時不做任何事。
     *
     * @param i18n the service registered earlier / 先前註冊的服務
     */
    public static synchronized void unregister(I18n i18n) {
        if (instance == i18n) {
            instance = null;
        }
    }
}

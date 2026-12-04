package com.sparxilium.essentialsi18n.api;

import java.util.Optional;

/**
 * 取得 {@link I18n} 實例的入口。
 *
 * <p>Paper：在 {@code paper-plugin.yml} 宣告對 {@code EssentialsI18N} 的相依（{@code load: BEFORE}、
 * {@code join-classpath: true}），或在 {@code plugin.yml} 寫 {@code depend: [EssentialsI18N]}。
 * Velocity：在 {@code @Plugin} 加上 {@code @Dependency(id = "essentialsi18n")}。
 */
public final class EssentialsI18NProvider {
    private static volatile I18n instance;

    private EssentialsI18NProvider() {
    }

    /**
     * @throws IllegalStateException EssentialsI18N 尚未載入
     */
    public static I18n get() {
        I18n current = instance;
        if (current == null) {
            throw new IllegalStateException("EssentialsI18N is not loaded");
        }
        return current;
    }

    /** EssentialsI18N 為選用相依時使用。 */
    public static Optional<I18n> find() {
        return Optional.ofNullable(instance);
    }

    /** 僅供 EssentialsI18N 本身呼叫。 */
    public static synchronized void register(I18n i18n) {
        if (instance != null) {
            throw new IllegalStateException("I18n is already registered");
        }
        instance = i18n;
    }

    /** 僅供 EssentialsI18N 本身呼叫。 */
    public static synchronized void unregister(I18n i18n) {
        if (instance == i18n) {
            instance = null;
        }
    }
}

package com.sparxilium.essentialsi18n.common;

/**
 * Generated at build time by templating-maven-plugin; the values come from Maven properties
 * (plugin.id, plugin.name and the project version). Velocity's {@code @Plugin} needs compile-time constants.
 * <br>建置時由 templating-maven-plugin 產生，值來自 Maven 屬性（plugin.id、plugin.name 與專案版本）。
 * Velocity 的 {@code @Plugin} 需要編譯期常數。
 */
public final class BuildConstants {
    /** Plugin id, e.g. {@code essentialsi18n}. <br>插件 id，例如 {@code essentialsi18n}。 */
    public static final String ID = "${plugin.id}";
    /** Display name. <br>顯示名稱。 */
    public static final String NAME = "${plugin.name}";
    /** Version from the pom. <br>pom 的版本。 */
    public static final String VERSION = "${project.version}";

    private BuildConstants() {
    }
}

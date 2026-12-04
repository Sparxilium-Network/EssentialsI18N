package com.sparxilium.essentialsi18n.common;

/** 建置時由 templating-maven-plugin 產生，值來自 Maven 屬性。 */
public final class BuildConstants {
    public static final String ID = "${plugin.id}";
    public static final String NAME = "${plugin.name}";
    public static final String VERSION = "${project.version}";

    private BuildConstants() {
    }
}

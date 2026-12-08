package com.sparxilium.essentialsi18n.common;

/**
 * Permission nodes shared by all platforms. Declare new ones in paper-plugin.yml too.
 * Every permission is denied by default (OP included) and must be granted with a permission plugin;
 * Velocity always uses hasPermission (UNDEFINED counts as no permission).
 * <br>所有平台共用的權限節點。新增時也要在 paper-plugin.yml 宣告。
 * 所有權限預設不給（含 OP），需用權限插件授權；Velocity 一律用 hasPermission（UNDEFINED 視為沒有）。
 */
public final class Permissions {
    /** Choose your own language (/lang, /vlang). <br>選擇自己的語言（/lang、/vlang）。 */
    public static final String LANG = "essentialsi18n.lang";
    /** Manage texts and reload (/i18n, /vi18n). <br>管理文本與重新載入（/i18n、/vi18n）。 */
    public static final String ADMIN = "essentialsi18n.admin";

    private Permissions() {
    }
}

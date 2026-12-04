package com.sparxilium.essentialsi18n.common;

/**
 * 所有平台共用的權限節點。新增時也要在 paper-plugin.yml 宣告。
 * 所有權限預設不給（含 OP），需用權限插件授權；Velocity 一律用 hasPermission（UNDEFINED 視為沒有）。
 */
public final class Permissions {
    /** 選擇自己的語言（/lang、/vlang）。 */
    public static final String LANG = "essentialsi18n.lang";
    /** 管理文本與重新載入（/i18n、/vi18n）。 */
    public static final String ADMIN = "essentialsi18n.admin";

    private Permissions() {
    }
}

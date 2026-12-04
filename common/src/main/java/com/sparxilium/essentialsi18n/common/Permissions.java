package com.sparxilium.essentialsi18n.common;

/** 所有平台共用的權限節點。新增時也要在 paper-plugin.yml 宣告。 */
public final class Permissions {
    /** 選擇自己的語言（/lang、/vlang），預設允許。 */
    public static final String LANG = "essentialsi18n.lang";
    /** 管理文本與重新載入（/i18n、/vi18n），預設僅 OP。 */
    public static final String ADMIN = "essentialsi18n.admin";

    private Permissions() {
    }
}

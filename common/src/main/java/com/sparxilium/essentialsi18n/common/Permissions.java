package com.sparxilium.essentialsi18n.common;

/** 所有平台共用的權限節點。新增時也要在 paper-plugin.yml 宣告。 */
public final class Permissions {
    /** 後端伺服器（Paper／Folia）的 /hello。 */
    public static final String HELLO = "essentialsi18n.hello";
    /** Velocity proxy 的 /vhello。 */
    public static final String VHELLO = "essentialsi18n.vhello";

    private Permissions() {
    }
}

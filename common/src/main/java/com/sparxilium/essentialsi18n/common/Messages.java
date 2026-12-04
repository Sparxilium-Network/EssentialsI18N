package com.sparxilium.essentialsi18n.common;

/** 平台無關的訊息文字；之後的 i18n 從這裡擴充。 */
public final class Messages {
    private Messages() {
    }

    public static String hello(String name) {
        return "Hello, " + name + "!";
    }

    public static String helloFromProxy(String name) {
        return "Hello from Velocity, " + name + "!";
    }
}

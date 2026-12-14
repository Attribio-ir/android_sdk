package com.attribio.sdk.imei;

public class AttribioImei {
    static boolean isImeiToBeRead = false;

    public static void readImei() {
        AttribioImei.isImeiToBeRead = true;
    }

    public static void doNotReadImei() {
        AttribioImei.isImeiToBeRead = false;
    }
}

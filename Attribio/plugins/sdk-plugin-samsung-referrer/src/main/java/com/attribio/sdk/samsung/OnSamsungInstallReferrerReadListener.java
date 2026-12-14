package com.attribio.sdk.samsung;

public interface OnSamsungInstallReferrerReadListener {
    void onSamsungInstallReferrerRead(SamsungInstallReferrerDetails referrerDetails);
    void onFail(String message);
}

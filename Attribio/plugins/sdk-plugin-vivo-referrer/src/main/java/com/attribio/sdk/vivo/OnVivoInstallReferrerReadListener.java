package com.attribio.sdk.vivo;

import com.attribio.sdk.ReferrerDetails;

public interface OnVivoInstallReferrerReadListener {
    void onVivoInstallReferrerRead(VivoInstallReferrerDetails referrerDetails);
    void onFail(String message);
}

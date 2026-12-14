package com.attribio.sdk.huawei;

import com.attribio.sdk.ReferrerDetails;

public interface OnHuaweiInstallReferrerReadListener {
    void onInstallReferrerDetailsRead(HuaweiInstallReferrerDetails referrerDetails);
    void onFail(String message);
}

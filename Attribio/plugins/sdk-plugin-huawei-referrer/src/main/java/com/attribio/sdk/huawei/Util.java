package com.attribio.sdk.huawei;

import android.content.Context;

import com.attribio.sdk.ILogger;
import com.attribio.sdk.ReferrerDetails;

public class Util {
    public synchronized static ReferrerDetails getHuaweiAdsInstallReferrerDetails(Context context, ILogger logger) {
        if (!AttribioHuaweiReferrer.shouldReadHuaweiReferrer) {
            return null;
        }

        logger.info("getHuaweiAdsInstallReferrerDetails invoked");

        HuaweiInstallReferrerResult huaweiInstallReferrerResult = HuaweiReferrerClient.getHuaweiAdsInstallReferrer(context, logger);
        if (huaweiInstallReferrerResult == null) {
            return null;
        }
        if (huaweiInstallReferrerResult.huaweiInstallReferrerDetails == null) {
            return null;
        }
        HuaweiInstallReferrerDetails huaweiInstallReferrerDetails = huaweiInstallReferrerResult.huaweiInstallReferrerDetails;
        return new ReferrerDetails(
                huaweiInstallReferrerDetails.installReferrer,
                huaweiInstallReferrerDetails.referrerClickTimestampSeconds,
                huaweiInstallReferrerDetails.installBeginTimestampSeconds);
    }

    public synchronized static ReferrerDetails getHuaweiAppGalleryInstallReferrerDetails(Context context, ILogger logger) {
        if (!AttribioHuaweiReferrer.shouldReadHuaweiReferrer) {
            return null;
        }

        logger.info("getHuaweiAppGalleryInstallReferrerDetails invoked");

        HuaweiInstallReferrerResult huaweiInstallReferrerResult = HuaweiReferrerClient.getHuaweiAppGalleryInstallReferrer(context, logger);
        if (huaweiInstallReferrerResult == null) {
            return null;
        }
        if (huaweiInstallReferrerResult.huaweiInstallReferrerDetails == null) {
            return null;
        }

        HuaweiInstallReferrerDetails huaweiInstallReferrerDetails = huaweiInstallReferrerResult.huaweiInstallReferrerDetails;
        return new ReferrerDetails(
                huaweiInstallReferrerDetails.installReferrer,
                huaweiInstallReferrerDetails.referrerClickTimestampSeconds,
                huaweiInstallReferrerDetails.installBeginTimestampSeconds
        );
    }
}

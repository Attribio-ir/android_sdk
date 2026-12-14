package com.attribio.sdk.samsung;

import android.content.Context;

import com.attribio.sdk.Attribio;
import com.attribio.sdk.ILogger;
import com.attribio.sdk.ReferrerDetails;

public class Util {
    public synchronized static ReferrerDetails getSamsungInstallReferrerDetails(Context context, ILogger logger) {
        if (!AttribioSamsungReferrer.shouldReadSamsungReferrer) {
            return null;
        }

        logger.info("getSamsungInstallReferrerDetails invoked");

        SamsungInstallReferrerResult referrerResult =
                SamsungReferrerClient.getReferrer(context, logger, 2000);
        if (referrerResult == null) {
            return null;
        }
        SamsungInstallReferrerDetails samsungInstallReferrerDetails = referrerResult.samsungInstallReferrerDetails;
        if (samsungInstallReferrerDetails == null) {
            return null;
        }
        return new ReferrerDetails(samsungInstallReferrerDetails.installReferrer,
                samsungInstallReferrerDetails.referrerClickTimestampSeconds,
                samsungInstallReferrerDetails.installBeginTimestampSeconds,
                -1,
                -1,
                null,
                null,
                null);
    }
}

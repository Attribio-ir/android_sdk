package com.attribio.sdk.google.lvl;

import android.content.Context;

import com.attribio.sdk.ILogger;
import com.attribio.sdk.LicenseData;

public class Util {

    public synchronized static LicenseData getLicenseRequiredData(Context context, ILogger logger, long timestamp) {
        return AttribioLicenseVerification.fetchLicenseDate(context, logger, timestamp);
    }
}

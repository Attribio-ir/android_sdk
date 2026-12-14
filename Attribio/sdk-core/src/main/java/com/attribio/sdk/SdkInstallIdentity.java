package com.attribio.sdk;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.UUID;

// The installation identity exists before a foreground session does.
final class SdkInstallIdentity {
    private static final String PREFERENCES_NAME = "yektanet_sdk_install_identity";

    /** Returns the durable installation UUID, or null if a new identity could not be saved. */
    static synchronized String getOrCreate(Context context, String existingActivityStateUuid) {
        SharedPreferences preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE);
        String savedUuid = preferences.getString("uuid", null);
        // Older installations already have a durable identity. Preserve their session tokens on upgrade.
        String installUuid = existingActivityStateUuid != null ? existingActivityStateUuid : savedUuid;
        if (installUuid == null) {
            installUuid = UUID.randomUUID().toString();
        }
        if (installUuid.equals(savedUuid)) {
            return installUuid;
        }
        if (preferences.edit().putString("uuid", installUuid).commit()) {
            return installUuid;
        }
        return existingActivityStateUuid;
    }
}

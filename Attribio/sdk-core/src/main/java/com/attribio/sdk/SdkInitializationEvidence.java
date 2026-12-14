package com.attribio.sdk;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Records the first SDK initialization observed for an installation, even before a foreground
 * session exists. Saves the event ID and capture clocks before enqueueing so a restart can retry
 * the same record, then marks it enqueued once the queue has saved it.
 */
final class SdkInitializationEvidence {
    private static final String PREFERENCES = "attribio_initialization_evidence";
    private static final String[] FIELDS = {"sdk_event_id", "sdk_install_id", "sdk_created_at_ms",
            "sdk_created_elapsed_ms", "sdk_identifier_source", "sdk_gaid_lookup_status",
            "sdk_initialization_kind", "app_id", "package_name", "app_version", "client_sdk"};

    /** Reserves and queues one immutable initialization record. */
    static synchronized void record(AttribioConfig config, DeviceInfo deviceInfo, String installUuid,
                                    boolean existingInstall, long wallTimeMillis, long elapsedRealtimeMillis,
                                    IPackageHandler packageHandler) {
        if (installUuid == null) {
            return;
        }
        SharedPreferences preferences = config.context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE);
        if (preferences.getBoolean("enqueued", false)) {
            return;
        }
        Map<String, String> parameters = new HashMap<>();
        if (preferences.contains("sdk_event_id")) {
            for (String field : FIELDS) {
                parameters.put(field, preferences.getString(field, null));
            }
        } else {
            parameters.put("sdk_event_id", UUID.randomUUID().toString());
            parameters.put("sdk_install_id", installUuid);
            parameters.put("sdk_created_at_ms", Long.toString(wallTimeMillis));
            parameters.put("sdk_created_elapsed_ms", Long.toString(elapsedRealtimeMillis));
            parameters.put("sdk_identifier_source", "none");
            parameters.put("sdk_gaid_lookup_status", deviceInfo.getPlayIdLookupStatus());
            parameters.put("sdk_initialization_kind", existingInstall ? "first_observed_existing" : "new_install");
            parameters.put("app_id", config.appId);
            parameters.put("package_name", deviceInfo.packageName);
            parameters.put("app_version", deviceInfo.appVersion);
            parameters.put("client_sdk", deviceInfo.clientSdk);
        }
        // Reserve before enqueue so a killed process retries the same event and capture clocks.
        SharedPreferences.Editor reservation = preferences.edit();
        for (String field : FIELDS) {
            reservation.putString(field, parameters.get(field));
        }
        if (!reservation.commit()) {
            return;
        }
        ActivityPackage diagnostic = new ActivityPackage(ActivityKind.SDK_DIAGNOSTIC);
        diagnostic.setPath("/sdk_diagnostic");
        diagnostic.setClientSdk(parameters.get("client_sdk"));
        diagnostic.setSuffix("");
        diagnostic.setParameters(parameters);
        packageHandler.addPackage(diagnostic, () -> {
            // The queue owner runs this only after its durable write and before submission.
            if (!preferences.edit().putBoolean("enqueued", true).commit()) {
                config.logger.warn("Initialization evidence admission marker could not be saved");
            }
        });
        packageHandler.sendFirstPackage();
    }
}

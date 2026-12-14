package com.attribio.sdk;

import java.util.Map;
import java.util.HashMap;
import java.util.UUID;

import org.json.JSONObject;

import android.text.TextUtils;

public class PackageBuilder {
    private long createdAt;
    String sessionPageName = SystemLifecycle.getSingletonInstance().getLastResumedActivityClassName();
    long createdElapsedRealtimeMillis = -1;
    String sdkInstallId;
    private DeviceInfo deviceInfo;
    private AttribioConfig attribioConfig;
    private final String activityUuid;
    private final int sessionCount;
    // The first session is persisted before its advertising ID lookup.
    boolean skipPlayIdsRead;

    PackageBuilder(AttribioConfig attribioConfig, DeviceInfo deviceInfo,
                   ActivityState activityState, long createdAt) {
        this.createdAt = createdAt;
        this.deviceInfo = deviceInfo;
        this.attribioConfig = attribioConfig;
        this.activityUuid = activityState == null ? null : activityState.uuid;
        this.sessionCount = activityState == null ? -1 : activityState.sessionCount;
    }

    ActivityPackage buildSessionPackage() {
        Map<String, String> parameters = getEventParameters();
        ActivityPackage sessionPackage = getDefaultActivityPackage(ActivityKind.SESSION);
        sessionPackage.setPath("/session");
        sessionPackage.setSuffix("");

        sessionPackage.setParameters(parameters);
        return sessionPackage;
    }

    ActivityPackage buildPageViewPackage(String pageName, boolean firstInSession) {
        Map<String, String> parameters = getEventParameters();
        PackageBuilder.addString(parameters, "app_page", pageName);
        PackageBuilder.addBoolean(parameters, "first_in_session", firstInSession);
        ActivityPackage pageViewPackage = getDefaultActivityPackage(ActivityKind.PAGE_VIEW);
        pageViewPackage.setPath("/page_view");
        pageViewPackage.setSuffix("");

        pageViewPackage.setParameters(parameters);
        return pageViewPackage;
    }

    ActivityPackage buildCustomEventPackage(String eventId) {
        Map<String, String> parameters = getEventParameters();
        PackageBuilder.addString(parameters, "custom_event_id", eventId);
        ActivityPackage customEventPackage = getDefaultActivityPackage(ActivityKind.CUSTOM_EVENT);
        customEventPackage.setPath("/custom_event");
        customEventPackage.setSuffix("");

        customEventPackage.setParameters(parameters);
        return customEventPackage;
    }

    // Serialize the event fields when queuing the event so retries send the original values.
    ActivityPackage buildAnalyticsEventPackage(String tagId, Map<String, String> fields) {
        Map<String, String> parameters = getEventParameters();
        PackageBuilder.addString(parameters, "analytics_event_tag_id", tagId);
        PackageBuilder.addString(parameters, "analytics_event_fields", new JSONObject(fields).toString());
        ActivityPackage analyticsEventPackage = getDefaultActivityPackage(ActivityKind.ANALYTICS_EVENT);
        analyticsEventPackage.setPath("/analytics_event");
        analyticsEventPackage.setSuffix("");

        analyticsEventPackage.setParameters(parameters);
        return analyticsEventPackage;
    }

    // Records the capture clocks supplied by the lifecycle owner, including replayed observations.
    private void addSdkEvidence(Map<String, String> parameters) {
        PackageBuilder.addString(parameters, "sdk_event_id", UUID.randomUUID().toString());
        PackageBuilder.addString(parameters, "sdk_install_id", sdkInstallId);
        PackageBuilder.addLong(parameters, "sdk_created_at_ms", createdAt);
        if (createdElapsedRealtimeMillis >= 0) {
            PackageBuilder.addLong(parameters, "sdk_created_elapsed_ms", createdElapsedRealtimeMillis);
        }
    }

    private Map<String, String> getEventParameters() {
        Map<String, String> parameters = new HashMap<>();
        addSdkEvidence(parameters);

        if (deviceInfo.oaidParameters != null) {
            PackageBuilder.addString(parameters, "oaid", deviceInfo.oaidParameters.get("oaid"));
        }
        if (!skipPlayIdsRead) {
            deviceInfo.reloadPlayIds(attribioConfig);
        }

        PackageBuilder.addString(parameters, "android_uuid", activityUuid);
        PackageBuilder.addString(parameters, "gps_adid", deviceInfo.playAdId);
        PackageBuilder.addString(parameters, "app_id", attribioConfig.appId);
        PackageBuilder.addString(parameters, "app_version", deviceInfo.appVersion);
        PackageBuilder.addString(parameters, "display_height", deviceInfo.displayHeight);
        PackageBuilder.addString(parameters, "display_width", deviceInfo.displayWidth);
        PackageBuilder.addString(parameters, "package_name", deviceInfo.packageName);
        PackageBuilder.addString(parameters, "app_page", sessionPageName);
        PackageBuilder.addLong(parameters, "session_count", sessionCount);
        return parameters;
    }

    private ActivityPackage getDefaultActivityPackage(ActivityKind activityKind) {
        ActivityPackage activityPackage = new ActivityPackage(activityKind);
        activityPackage.setClientSdk(deviceInfo.clientSdk);
        return activityPackage;
    }

    public static void addString(Map<String, String> parameters, String key, String value) {
        if (parameters == null) {
            return;
        }
        if (TextUtils.isEmpty(value)) {
            return;
        }
        parameters.put(key, value);
    }

    public static void addBoolean(Map<String, String> parameters, String key, Boolean value) {
        if (parameters == null) {
            return;
        }
        if (value == null) {
            return;
        }
        int intValue = value ? 1 : 0;
        PackageBuilder.addLong(parameters, key, intValue);
    }

    public static void addLong(Map<String, String> parameters, String key, long value) {
        if (parameters == null) {
            return;
        }
        if (value < 0) {
            return;
        }
        String valueString = Long.toString(value);
        PackageBuilder.addString(parameters, key, valueString);
    }

    public static void addDouble(Map<String, String> parameters, String key, double value) {
        if (parameters != null && value >= 0) {
            addString(parameters, key, Double.toString(value));
        }
    }
}

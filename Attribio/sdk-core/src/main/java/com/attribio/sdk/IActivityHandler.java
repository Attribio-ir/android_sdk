package com.attribio.sdk;

import android.content.Context;

import java.util.Map;

public interface IActivityHandler {
    void init(AttribioConfig config);

    void onResume();

    void onPause();

    void trackPageView(String pageName);

    void trackCustomEvent(String eventId);

    void trackAnalyticsEvent(String tagId, Map<String, String> fields);

    void finishedTrackingActivity(ResponseData responseData);

    void setEnabled(boolean enabled);

    boolean isEnabled();
    void isEnabled(OnIsEnabledListener onIsEnabledListener);

    void processDeeplink(AttribioDeeplink deeplink, long clickTime);

    void processAndResolveDeeplink(AttribioDeeplink deeplink, long clickTime, OnDeeplinkResolvedListener callback);

    void processRemoteTriggers(ResponseData responseData);

    boolean updateAttributionI(AttribioAttribution attribution);

    void launchSessionResponseTasks(SessionResponseData sessionResponseData);

    void setOfflineMode(boolean enabled);

    void teardown();

    void gdprForgetMe();

    void endFirstSessionDelay();

    void setCoppaComplianceInDelay(final boolean isCoppaComplianceEnabled);

    void setPlayStoreKidsComplianceInDelay(final boolean isPlayStoreKidsComplianceEnabled);

    void setExternalDeviceIdInDelay(final String externalDeviceId);

    void gotOptOutResponse();

    Context getContext();

    void getAdid(OnAdidReadListener onAdidReadListener);

    void getAdidWithTimeout(long timeoutInMilliSec, OnAdidReadListener onAdidReadListener);

    void getAttribution(OnAttributionReadListener onAttributionReadListener);

    void getAttributionWithTimeout(long timeoutInMilliSec, OnAttributionReadListener onAttributionReadListener);

    void getThirdPartySharingSettingsWithTimeout(long timeoutInMilliSec, OnThirdPartySharingSettingsReadListener onThirdPartySharingSettingsReadListener);

    AttribioConfig getAttribioConfig();

    DeviceInfo getDeviceInfo();

    ActivityState getActivityState();

    FirstSessionDelayManager getFirstSessionDelayManager();

    ActivityHandler.InternalState getInternalState();

}

package com.attribio.sdk;

import android.content.Context;

import java.util.ArrayList;
import java.util.List;

public class AttribioConfig {
    String basePath;
    String gdprPath;
    String subscriptionPath;
    String purchaseVerificationPath;
    Context context;
    String appId;
    String environment;
    String processName;
    String sdkPrefix;
    String defaultTracker;
    OnAttributionChangedListener onAttributionChangedListener;
    OnThirdPartySharingSettingsChangedListener onThirdPartySharingSettingsChangedListener;
    OnEventTrackingSucceededListener onEventTrackingSucceededListener;
    OnEventTrackingFailedListener onEventTrackingFailedListener;
    OnSessionTrackingSucceededListener onSessionTrackingSucceededListener;
    OnSessionTrackingFailedListener onSessionTrackingFailedListener;
    OnDeferredDeeplinkResponseListener onDeferredDeeplinkResponseListener;
    OnRemoteTriggerListener onRemoteTriggerListener;
    boolean isSendingInBackgroundEnabled;
    AttribioInstance.PreLaunchActions preLaunchActions;
    ILogger logger;
    Boolean startEnabled;
    boolean startOffline;
    String externalDeviceId;
    boolean isPreinstallTrackingEnabled;
    Boolean isCostDataInAttributionEnabled;
    List<String> urlStrategyDomains;
    boolean useSubdomains;
    boolean isDataResidency;
    String preinstallFilePath;
    boolean coppaComplianceEnabled;
    boolean playStoreKidsComplianceEnabled;
    String fbAppId;
    boolean isDeviceIdsReadingOnceEnabled;
    OnDeeplinkResolvedListener cachedDeeplinkResolutionCallback;
    ArrayList<OnAdidReadListener> cachedAdidReadCallbacks = new ArrayList<>();
    ArrayList<AttribioTimeoutCallback> cachedAdidReadTimeoutCallbacks = new ArrayList<>();
    Integer eventDeduplicationIdsMaxSize;
    ArrayList<OnAttributionReadListener> cachedAttributionReadCallbacks = new ArrayList<>();
    ArrayList<AttribioTimeoutCallback> cachedAttributionReadTimeoutCallbacks = new ArrayList<>();
    ArrayList<AttribioTimeoutCallback> cachedThirdPartySharingTimeoutCallbacks = new ArrayList<>();
    boolean isFirstSessionDelayEnabled;
    AttribioStoreInfo storeInfo;
    boolean isAppSetIdReadingEnabled;
    boolean isFbIdReadingEnabled;

    public static final String ENVIRONMENT_SANDBOX = "sandbox";
    public static final String ENVIRONMENT_PRODUCTION = "production";

    public AttribioConfig(Context context, String appId, String environment) {
        init(context, appId, environment, false);
    }

    public AttribioConfig(Context context, String appId, String environment, boolean allowSuppressLogLevel) {
        init(context, appId, environment, allowSuppressLogLevel);
    }

    // Beware that some of these values might be null. isValid() would check their validity later.
    private void init(Context context, String appId, String environment, boolean allowSuppressLogLevel) {
        logger = AttribioFactory.getLogger();
        // default values
        if (allowSuppressLogLevel && AttribioConfig.ENVIRONMENT_PRODUCTION.equals(environment)) {
            setLogLevel(LogLevel.SUPPRESS, environment);
        } else {
            setLogLevel(LogLevel.INFO, environment);
        }

        // Always use application context
        if (context != null) {
            context = context.getApplicationContext();
        }

        this.context = context;
        this.appId = appId;
        this.environment = environment;

        // default values
        this.isSendingInBackgroundEnabled = false;
        this.isPreinstallTrackingEnabled = false;
        // Each read binds to Google Play services and can take seconds, which would delay every event.
        this.isDeviceIdsReadingOnceEnabled = true;
        this.coppaComplianceEnabled = false;
        this.playStoreKidsComplianceEnabled = false;
        this.isFirstSessionDelayEnabled = false;
        this.isAppSetIdReadingEnabled = true;
        this.isFbIdReadingEnabled = true;
    }

    public void setLogLevel(LogLevel logLevel) {
        setLogLevel(logLevel, environment);
    }

    private void setLogLevel(LogLevel logLevel, String environment) {
        logger.setLogLevel(logLevel, AttribioConfig.ENVIRONMENT_PRODUCTION.equals(environment));
    }

    public void setSdkPrefix(String sdkPrefix) {
        this.sdkPrefix = sdkPrefix;
    }

    public void setProcessName(String processName) {
        this.processName = processName;
    }

    public void setDefaultTracker(String defaultTracker) {
        this.defaultTracker = defaultTracker;
    }

    public void setExternalDeviceId(String externalDeviceId) {
        this.externalDeviceId = externalDeviceId;
    }

    public void setPreinstallFilePath(String preinstallFilePath) {
        this.preinstallFilePath = preinstallFilePath;
    }

    public void enableCoppaCompliance() {
        this.coppaComplianceEnabled = true;
    }

    public void enablePlayStoreKidsCompliance() {
        this.playStoreKidsComplianceEnabled = true;
    }

    public void setFbAppId(String fbAppId) {
        this.fbAppId = fbAppId;
    }

    public void setEventDeduplicationIdsMaxSize(Integer eventDeduplicationIdsMaxSize) {
        this.eventDeduplicationIdsMaxSize = eventDeduplicationIdsMaxSize;
    }

    public void setUrlStrategy(List<String> domains, boolean useSubdomains, boolean isDataResidency) {
        if (domains == null || domains.isEmpty()) {
            logger.error("Invalid URL strategy domains array");
            return;
        }
        this.urlStrategyDomains = domains;
        this.useSubdomains = useSubdomains;
        this.isDataResidency = isDataResidency;
    }

    public void enablePreinstallTracking() {
        this.isPreinstallTrackingEnabled = true;
    }

    public void enableCostDataInAttribution() {
        this.isCostDataInAttributionEnabled = true;
    }

    public void enableSendingInBackground() {
        this.isSendingInBackgroundEnabled = true;
    }

    public void enableDeviceIdsReadingOnce() {
        this.isDeviceIdsReadingOnceEnabled = true;
    }

    public void enableFirstSessionDelay() {
        this.isFirstSessionDelayEnabled = true;
    }

    public void setStoreInfo(AttribioStoreInfo storeInfo) {
        this.storeInfo = storeInfo;
    }

    public void setOnAttributionChangedListener(OnAttributionChangedListener onAttributionChangedListener) {
        this.onAttributionChangedListener = onAttributionChangedListener;
    }

    public void setOnThirdPartySharingSettingsChangedListener(OnThirdPartySharingSettingsChangedListener onThirdPartySharingSettingsChangedListener) {
        this.onThirdPartySharingSettingsChangedListener = onThirdPartySharingSettingsChangedListener;
    }

    public void setOnEventTrackingSucceededListener(OnEventTrackingSucceededListener onEventTrackingSucceededListener) {
        this.onEventTrackingSucceededListener = onEventTrackingSucceededListener;
    }

    public void setOnEventTrackingFailedListener(OnEventTrackingFailedListener onEventTrackingFailedListener) {
        this.onEventTrackingFailedListener = onEventTrackingFailedListener;
    }

    public void setOnSessionTrackingSucceededListener(OnSessionTrackingSucceededListener onSessionTrackingSucceededListener) {
        this.onSessionTrackingSucceededListener = onSessionTrackingSucceededListener;
    }

    public void setOnSessionTrackingFailedListener(OnSessionTrackingFailedListener onSessionTrackingFailedListener) {
        this.onSessionTrackingFailedListener = onSessionTrackingFailedListener;
    }

    public void setOnDeferredDeeplinkResponseListener(OnDeferredDeeplinkResponseListener onDeferredDeeplinkResponseListener) {
        this.onDeferredDeeplinkResponseListener = onDeferredDeeplinkResponseListener;
    }

    public void setOnRemoteTriggerListener(OnRemoteTriggerListener onRemoteTriggerListener) {
        this.onRemoteTriggerListener = onRemoteTriggerListener;
    }

    public void disableAppSetIdReading() {
        this.isAppSetIdReadingEnabled = false;
    }

    public void disableFbIdReading() {
        this.isFbIdReadingEnabled = false;
    }

    public Context getContext() {
        return context;
    }

    public String getAppId() {
        return appId;
    }

    public String getEnvironment() {
        return environment;
    }

    public String getProcessName() {
        return processName;
    }

    public String getSdkPrefix() {
        return sdkPrefix;
    }

    public String getDefaultTracker() {
        return defaultTracker;
    }

    public String getExternalDeviceId() {
        return externalDeviceId;
    }

    public boolean isPreinstallTrackingEnabled() {
        return isPreinstallTrackingEnabled;
    }

    public Boolean getCostDataInAttributionEnabled() {
        return isCostDataInAttributionEnabled;
    }

    public boolean isSendingInBackgroundEnabled() {
        return isSendingInBackgroundEnabled;
    }

    public Integer getEventDeduplicationIdsMaxSize() {
        return eventDeduplicationIdsMaxSize;
    }

    public List<String> getUrlStrategyDomains() {
        return urlStrategyDomains;
    }

    public String getPreinstallFilePath() {
        return preinstallFilePath;
    }

    public boolean isCoppaComplianceEnabled() {
        return coppaComplianceEnabled;
    }

    public boolean isPlayStoreKidsComplianceEnabled() {
        return playStoreKidsComplianceEnabled;
    }

    public String getFbAppId() {
        return fbAppId;
    }

    public boolean isDeviceIdsReadingOnceEnabled() {
        return isDeviceIdsReadingOnceEnabled;
    }

    public AttribioStoreInfo getStoreInfo() {
        return storeInfo;
    }

    public OnAttributionChangedListener getOnAttributionChangedListener() {
        return onAttributionChangedListener;
    }

    public OnThirdPartySharingSettingsChangedListener getOnThirdPartySharingSettingsChangedListener() {
        return onThirdPartySharingSettingsChangedListener;
    }

    public OnEventTrackingSucceededListener getOnEventTrackingSucceededListener() {
        return onEventTrackingSucceededListener;
    }

    public OnEventTrackingFailedListener getOnEventTrackingFailedListener() {
        return onEventTrackingFailedListener;
    }

    public OnSessionTrackingSucceededListener getOnSessionTrackingSucceededListener() {
        return onSessionTrackingSucceededListener;
    }

    public OnSessionTrackingFailedListener getOnSessionTrackingFailedListener() {
        return onSessionTrackingFailedListener;
    }

    public OnDeferredDeeplinkResponseListener getOnDeeplinkResponseListener() {
        return onDeferredDeeplinkResponseListener;
    }

    public OnRemoteTriggerListener getOnRemoteTriggerListener() {
        return onRemoteTriggerListener;
    }

    public ILogger getLogger() {
        return logger;
    }

    public boolean isAppSetIdReadingEnabled() {
        return isAppSetIdReadingEnabled;
    }

    public boolean isFbIdReadingEnabled() {
        return isFbIdReadingEnabled;
    }

    private boolean checkContext(Context context) {
        if (context == null) {
            logger.error("Missing context");
            return false;
        }

        if (!Util.checkPermission(context, android.Manifest.permission.INTERNET)) {
            logger.error("Missing permission: INTERNET");
            return false;
        }

        return true;
    }

    private boolean checkAppId(String appId) {
        if (appId == null) {
            logger.error("Missing App Id");
            return false;
        }

        // The tracker panel issues app ids of "t" and 8 letters or digits.
        if (appId.length() != 9) {
            logger.error("Malformed App Id '%s'", appId);
            return false;
        }

        return true;
    }

    private boolean checkEnvironment(String environment) {
        if (environment == null) {
            logger.error("Missing environment");
            return false;
        }

        if (environment.equals(AttribioConfig.ENVIRONMENT_SANDBOX)) {
            logger.warnInProduction("SANDBOX: Attribio is running in Sandbox mode. " +
                    "Use this setting for testing. " +
                    "Don't forget to set the environment to `production` before publishing!");
            return true;
        }
        if (environment.equals(AttribioConfig.ENVIRONMENT_PRODUCTION)) {
            logger.warnInProduction(
                    "PRODUCTION: Attribio is running in Production mode. " +
                            "Use this setting only for the build that you want to publish. " +
                            "Set the environment to `sandbox` if you want to test your app!");
            return true;
        }

        logger.error("Unknown environment '%s'", environment);
        return false;
    }

    public boolean isValid() {
        if (!checkAppId(appId)) {
            return false;
        }
        if (!checkEnvironment(environment)) {
            return false;
        }
        if (!checkContext(context)) {
            return false;
        }
        return true;
    }
}

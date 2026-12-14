package com.attribio.sdk.webbridge;

import android.net.Uri;
import android.os.Build;
import android.util.Base64;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import android.app.Application;
import android.content.Context;

import com.attribio.sdk.ILogger;
import com.attribio.sdk.Attribio;
import com.attribio.sdk.AttribioAttribution;
import com.attribio.sdk.AttribioConfig;
import com.attribio.sdk.AttribioEventFailure;
import com.attribio.sdk.AttribioEventSuccess;
import com.attribio.sdk.AttribioFactory;
import com.attribio.sdk.AttribioRemoteTrigger;
import com.attribio.sdk.AttribioSessionFailure;
import com.attribio.sdk.AttribioSessionSuccess;
import com.attribio.sdk.AttribioStoreInfo;
import com.attribio.sdk.AttribioThirdPartySharingResult;
import com.attribio.sdk.LogLevel;
import com.attribio.sdk.OnAdidReadListener;
import com.attribio.sdk.OnAmazonAdIdReadListener;
import com.attribio.sdk.OnAttributionChangedListener;
import com.attribio.sdk.OnAttributionReadListener;
import com.attribio.sdk.OnDeferredDeeplinkResponseListener;
import com.attribio.sdk.OnEventTrackingFailedListener;
import com.attribio.sdk.OnEventTrackingSucceededListener;
import com.attribio.sdk.OnGoogleAdIdReadListener;
import com.attribio.sdk.OnRemoteTriggerListener;
import com.attribio.sdk.OnSdkVersionReadListener;
import com.attribio.sdk.OnIsEnabledListener;
import com.attribio.sdk.OnSessionTrackingFailedListener;
import com.attribio.sdk.OnSessionTrackingSucceededListener;
import com.attribio.sdk.OnThirdPartySharingSettingsChangedListener;
import com.attribio.sdk.OnThirdPartySharingSettingsReadListener;

import org.json.JSONArray;
import org.json.JSONObject;

import java.security.SecureRandom;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

public class AttribioBridgeInstance {
    private static final String LOG_LEVEL_VERBOSE = "VERBOSE";
    private static final String LOG_LEVEL_DEBUG = "DEBUG";
    private static final String LOG_LEVEL_INFO = "INFO";
    private static final String LOG_LEVEL_WARN = "WARN";
    private static final String LOG_LEVEL_ERROR = "ERROR";
    private static final String LOG_LEVEL_ASSERT = "ASSERT";
    private static final String LOG_LEVEL_SUPPRESS = "SUPPRESS";

    private static final String JAVASCRIPT_INTERFACE_NAME = "AttribioBridge";
    private static final String FB_JAVASCRIPT_INTERFACE_NAME_PREFIX = "fbmq_";

    private WebView webView;
    private Application application;
    private boolean isInitialized = false;
    private boolean isOpeningDeferredDeeplinkEnabled = true;

    private String attribioSdkPrefix = null;
    private boolean isBridgeSecurityEnabled = false;
    private String bridgeSecurityToken = null;

    AttribioBridgeInstance() {}

    AttribioBridgeInstance(Application application, WebView webView) {
        this.application = application;
        setWebView(webView);
    }

    private boolean isInitialized() {
        if (webView == null) {
            AttribioBridgeUtil.getLogger().error("Webview missing. Call AttribioBridge.setWebView before");
            return false;
        }
        if (application == null) {
            AttribioBridgeUtil.getLogger().error("Application context missing. Call AttribioBridge.setApplicationContext before");
            return false;
        }
        return true;
    }

    private boolean isBridgeAuthorized(String token) {
        if (!isBridgeSecurityEnabled) {
            return true;
        }
        if (bridgeSecurityToken == null) {
            return false;
        }
        return bridgeSecurityToken.equals(token);
    }

    private void enableBridgeSecurity() {
        if (!isBridgeSecurityEnabled) {
            isBridgeSecurityEnabled = true;
        }
        if (bridgeSecurityToken == null) {
            bridgeSecurityToken = generateBridgeToken();
        }
        AttribioBridgeUtil.sendBridgeTokenToWebView(webView, bridgeSecurityToken);
    }

    private String generateBridgeToken() {
        byte[] tokenBytes = new byte[16];
        new SecureRandom().nextBytes(tokenBytes);
        return Base64.encodeToString(tokenBytes, Base64.NO_WRAP);
    }

    @JavascriptInterface
    public void initSdk(String attribioConfigString) {
        initSdk(attribioConfigString, null);
    }

    @JavascriptInterface
    public void initSdk(String attribioConfigString, String bridgeToken) {
        if (!isBridgeAuthorized(bridgeToken)) {
            return;
        }
        // Initialise SDK only if it's not already initialised.
        if (isInitialized) {
            AttribioBridgeUtil.getLogger().warn("Attribio bridge is already initialized. Ignoring further attempts");
            return;
        }
        if (!isInitialized()) {
            return;
        }

        try {
            AttribioBridgeUtil.getLogger().verbose("Web bridge onCreate attribioConfigString: " + attribioConfigString);

            JSONObject jsonAttribioConfig = new JSONObject(attribioConfigString);
            Object appTokenField = jsonAttribioConfig.get("appToken");
            Object environmentField = jsonAttribioConfig.get("environment");
            Object allowSuppressLogLevelField = jsonAttribioConfig.get("allowSuppressLogLevel");
            Object isSendingInBackgroundEnabledField = jsonAttribioConfig.get("isSendingInBackgroundEnabled");
            Object logLevelField = jsonAttribioConfig.get("logLevel");
            Object sdkPrefixField = jsonAttribioConfig.get("sdkPrefix");
            Object processNameField = jsonAttribioConfig.get("processName");
            Object defaultTrackerField = jsonAttribioConfig.get("defaultTracker");
            Object externalDeviceIdField = jsonAttribioConfig.get("externalDeviceId");
            Object attributionCallbackNameField = jsonAttribioConfig.get("attributionCallbackName");
            Object thirdPartySharingSettingsChangedCallbackNameField = jsonAttribioConfig.get("thirdPartySharingSettingsChangedCallbackName");
            Object isCostDataInAttributionEnabledField = jsonAttribioConfig.get("isCostDataInAttributionEnabled");
            Object eventSuccessCallbackNameField = jsonAttribioConfig.get("eventSuccessCallbackName");
            Object eventFailureCallbackNameField = jsonAttribioConfig.get("eventFailureCallbackName");
            Object sessionSuccessCallbackNameField = jsonAttribioConfig.get("sessionSuccessCallbackName");
            Object sessionFailureCallbackNameField = jsonAttribioConfig.get("sessionFailureCallbackName");
            Object isOpeningDeferredDeeplinkEnabledField = jsonAttribioConfig.get("isOpeningDeferredDeeplinkEnabled");
            Object deferredDeeplinkCallbackNameField = jsonAttribioConfig.get("deferredDeeplinkCallbackName");
            Object remoteTriggerCallbackNameField = jsonAttribioConfig.get("remoteTriggerCallbackName");
            Object urlStrategyDomainsField = jsonAttribioConfig.get("urlStrategyDomains");
            Object useSubdomainsField = jsonAttribioConfig.get("useSubdomains");
            Object isDataResidencyField = jsonAttribioConfig.get("isDataResidency");
            Object isPreinstallTrackingEnabledField = jsonAttribioConfig.get("isPreinstallTrackingEnabled");
            Object preinstallFilePathField = jsonAttribioConfig.get("preinstallFilePath");
            Object coppaComplianceEnabledField = jsonAttribioConfig.get("coppaComplianceEnabled");
            Object playStoreKidsComplianceEnabledField = jsonAttribioConfig.get("playStoreKidsComplianceEnabled");
            Object fbAppIdField = jsonAttribioConfig.get("fbAppId");
            Object shouldReadDeviceIdsOnceField = jsonAttribioConfig.get("shouldReadDeviceIdsOnce");
            Object eventDeduplicationIdsMaxSizeField = jsonAttribioConfig.get("eventDeduplicationIdsMaxSize");
            Object isFirstSessionDelayEnabledField = jsonAttribioConfig.get("isFirstSessionDelayEnabled");
            Object storeInfoField = jsonAttribioConfig.get("storeInfo");
            Object isAppSetIdReadingEnabledField = jsonAttribioConfig.get("isAppSetIdReadingEnabled");
            Object isFbIdReadingEnabledField = jsonAttribioConfig.get("isFbIdReadingEnabled");

            String appId = AttribioBridgeUtil.fieldToString(appTokenField);
            String environment = AttribioBridgeUtil.fieldToString(environmentField);
            Boolean allowSuppressLogLevel = AttribioBridgeUtil.fieldToBoolean(allowSuppressLogLevelField);

            AttribioConfig attribioConfig;
            if (allowSuppressLogLevel == null) {
                attribioConfig = new AttribioConfig(application.getApplicationContext(), appId, environment);
            } else {
                attribioConfig = new AttribioConfig(application.getApplicationContext(), appId, environment, allowSuppressLogLevel.booleanValue());
            }

            if (!attribioConfig.isValid()) {
                return;
            }

            // Send in the background
            Boolean isSendingInBackgroundEnabled = AttribioBridgeUtil.fieldToBoolean(isSendingInBackgroundEnabledField);
            if (isSendingInBackgroundEnabled != null) {
                if (isSendingInBackgroundEnabled) {
                    attribioConfig.enableSendingInBackground();
                }
            }

            // Log level
            String logLevelString = AttribioBridgeUtil.fieldToString(logLevelField);
            if (logLevelString != null) {
                if (logLevelString.equalsIgnoreCase(LOG_LEVEL_VERBOSE)) {
                    attribioConfig.setLogLevel(LogLevel.VERBOSE);
                } else if (logLevelString.equalsIgnoreCase(LOG_LEVEL_DEBUG)) {
                    attribioConfig.setLogLevel(LogLevel.DEBUG);
                } else if (logLevelString.equalsIgnoreCase(LOG_LEVEL_INFO)) {
                    attribioConfig.setLogLevel(LogLevel.INFO);
                } else if (logLevelString.equalsIgnoreCase(LOG_LEVEL_WARN)) {
                    attribioConfig.setLogLevel(LogLevel.WARN);
                } else if (logLevelString.equalsIgnoreCase(LOG_LEVEL_ERROR)) {
                    attribioConfig.setLogLevel(LogLevel.ERROR);
                } else if (logLevelString.equalsIgnoreCase(LOG_LEVEL_ASSERT)) {
                    attribioConfig.setLogLevel(LogLevel.ASSERT);
                } else if (logLevelString.equalsIgnoreCase(LOG_LEVEL_SUPPRESS)) {
                    attribioConfig.setLogLevel(LogLevel.SUPPRESS);
                }
            }

            // SDK prefix
            String sdkPrefix = AttribioBridgeUtil.fieldToString(sdkPrefixField);
            if (sdkPrefix != null) {
                attribioConfig.setSdkPrefix(sdkPrefix);
                attribioSdkPrefix = sdkPrefix;
            }

            // Main process name
            String processName = AttribioBridgeUtil.fieldToString(processNameField);
            if (processName != null) {
                attribioConfig.setProcessName(processName);
            }

            // Default tracker
            String defaultTracker = AttribioBridgeUtil.fieldToString(defaultTrackerField);
            if (defaultTracker != null) {
                attribioConfig.setDefaultTracker(defaultTracker);
            }

            // External device ID
            String externalDeviceId = AttribioBridgeUtil.fieldToString(externalDeviceIdField);
            if (externalDeviceId != null) {
                attribioConfig.setExternalDeviceId(externalDeviceId);
            }

            // Attribution callback name
            final String attributionCallbackName = AttribioBridgeUtil.fieldToString(attributionCallbackNameField);
            if (attributionCallbackName != null) {
                attribioConfig.setOnAttributionChangedListener(new OnAttributionChangedListener() {
                    @Override
                    public void onAttributionChanged(AttribioAttribution attribution) {
                        AttribioBridgeUtil.execAttributionCallbackCommand(webView, attributionCallbackName, attribution);
                    }
                });
            }

            // Third party sharing settings changed callback name
            final String thirdPartySharingSettingsChangedCallbackName =
                    AttribioBridgeUtil.fieldToString(thirdPartySharingSettingsChangedCallbackNameField);
            if (thirdPartySharingSettingsChangedCallbackName != null) {
                attribioConfig.setOnThirdPartySharingSettingsChangedListener(new OnThirdPartySharingSettingsChangedListener() {
                    @Override
                    public void onThirdPartySharingSettingsChanged(AttribioThirdPartySharingResult attribioThirdPartySharingResult) {
                        AttribioBridgeUtil.execThirdPartySharingSettingsCallbackCommand(
                                webView, thirdPartySharingSettingsChangedCallbackName, attribioThirdPartySharingResult);
                    }
                });
            }

            // Needs cost
            Boolean isCostDataInAttributionEnabled = AttribioBridgeUtil.fieldToBoolean(isCostDataInAttributionEnabledField);
            if (isCostDataInAttributionEnabled != null) {
                if (isCostDataInAttributionEnabled) {
                    attribioConfig.enableCostDataInAttribution();
                }
            }

            // Event success callback
            final String eventSuccessCallbackName = AttribioBridgeUtil.fieldToString(eventSuccessCallbackNameField);
            if (eventSuccessCallbackName != null) {
                attribioConfig.setOnEventTrackingSucceededListener(new OnEventTrackingSucceededListener() {
                    public void onEventTrackingSucceeded(AttribioEventSuccess eventSuccessResponseData) {
                        AttribioBridgeUtil.execEventSuccessCallbackCommand(webView, eventSuccessCallbackName, eventSuccessResponseData);
                    }
                });
            }

            // Event failure callback
            final String eventFailureCallbackName = AttribioBridgeUtil.fieldToString(eventFailureCallbackNameField);
            if (eventFailureCallbackName != null) {
                attribioConfig.setOnEventTrackingFailedListener(new OnEventTrackingFailedListener() {
                    public void onEventTrackingFailed(AttribioEventFailure eventFailureResponseData) {
                        AttribioBridgeUtil.execEventFailureCallbackCommand(webView, eventFailureCallbackName, eventFailureResponseData);
                    }
                });
            }

            // Session success callback
            final String sessionSuccessCallbackName = AttribioBridgeUtil.fieldToString(sessionSuccessCallbackNameField);
            if (sessionSuccessCallbackName != null) {
                attribioConfig.setOnSessionTrackingSucceededListener(new OnSessionTrackingSucceededListener() {
                    @Override
                    public void onSessionTrackingSucceeded(AttribioSessionSuccess sessionSuccessResponseData) {
                        AttribioBridgeUtil.execSessionSuccessCallbackCommand(webView, sessionSuccessCallbackName, sessionSuccessResponseData);
                    }
                });
            }

            // Session failure callback
            final String sessionFailureCallbackName = AttribioBridgeUtil.fieldToString(sessionFailureCallbackNameField);
            if (sessionFailureCallbackName != null) {
                attribioConfig.setOnSessionTrackingFailedListener(new OnSessionTrackingFailedListener() {
                    @Override
                    public void onSessionTrackingFailed(AttribioSessionFailure failureResponseData) {
                        AttribioBridgeUtil.execSessionFailureCallbackCommand(webView, sessionFailureCallbackName, failureResponseData);
                    }
                });
            }

            // Should deferred deeplink be opened?
            Boolean isOpeningDeferredDeeplinkEnabledObject = AttribioBridgeUtil.fieldToBoolean(isOpeningDeferredDeeplinkEnabledField);
            if (isOpeningDeferredDeeplinkEnabledObject != null) {
                isOpeningDeferredDeeplinkEnabled = isOpeningDeferredDeeplinkEnabledObject;
            }

            // Deferred deeplink callback
            final String deferredDeeplinkCallbackName = AttribioBridgeUtil.fieldToString(deferredDeeplinkCallbackNameField);
            if (deferredDeeplinkCallbackName != null) {
                attribioConfig.setOnDeferredDeeplinkResponseListener(new OnDeferredDeeplinkResponseListener() {
                    @Override
                    public boolean launchReceivedDeeplink(Uri deeplink) {
                        AttribioBridgeUtil.execSingleValueCallback(webView, deferredDeeplinkCallbackName, deeplink.toString());
                        return isOpeningDeferredDeeplinkEnabled;
                    }
                });
            }

            // Remote trigger callback
            final String remoteTriggerCallbackName = AttribioBridgeUtil.fieldToString(remoteTriggerCallbackNameField);
            if (remoteTriggerCallbackName != null) {
                attribioConfig.setOnRemoteTriggerListener(new OnRemoteTriggerListener() {
                    @Override
                    public void onRemoteTrigger(AttribioRemoteTrigger remoteTrigger) {
                        AttribioBridgeUtil.execRemoteTriggerCallbackCommand(webView, remoteTriggerCallbackName, remoteTrigger);
                    }
                });
            }

            // Set url strategy
            String[] urlStrategyDomainsArray = AttribioBridgeUtil.jsonArrayToArray((JSONArray) urlStrategyDomainsField);
            List<String> urlStrategyDomains = Arrays.asList(urlStrategyDomainsArray);

            Boolean useSubdomains = AttribioBridgeUtil.fieldToBoolean(useSubdomainsField);
            Boolean isDataResidency = AttribioBridgeUtil.fieldToBoolean(isDataResidencyField);
            if (urlStrategyDomains != null && !urlStrategyDomains.isEmpty() && useSubdomains != null && isDataResidency != null) {
                attribioConfig.setUrlStrategy(urlStrategyDomains,useSubdomains,isDataResidency);
            }

            // Preinstall tracking
            Boolean isPreinstallTrackingEnabled = AttribioBridgeUtil.fieldToBoolean(isPreinstallTrackingEnabledField);
            if (isPreinstallTrackingEnabled != null) {
                if (isPreinstallTrackingEnabled) {
                    attribioConfig.enablePreinstallTracking();
                }
            }

            // Preinstall secondary file path
            String preinstallFilePath = AttribioBridgeUtil.fieldToString(preinstallFilePathField);
            if (preinstallFilePath != null) {
                attribioConfig.setPreinstallFilePath(preinstallFilePath);
            }

            // Coppa compliance
            Boolean coppaCompliantEnabled = AttribioBridgeUtil.fieldToBoolean(coppaComplianceEnabledField);
            if (coppaCompliantEnabled != null) {
                if (coppaCompliantEnabled) {
                    attribioConfig.enableCoppaCompliance();
                }
            }

            // PlayStore Kids compliance
            Boolean playStoreKidsComplianceEnabled = AttribioBridgeUtil.fieldToBoolean(playStoreKidsComplianceEnabledField);
            if (playStoreKidsComplianceEnabled != null) {
                if (playStoreKidsComplianceEnabled) {
                    attribioConfig.enablePlayStoreKidsCompliance();
                }
            }

            // FB App ID
            String fbAppId = AttribioBridgeUtil.fieldToString(fbAppIdField);
            if (fbAppId != null) {
                attribioConfig.setFbAppId(fbAppId);
            }

            // read device info once
            Boolean shouldReadDeviceIdsOnce = AttribioBridgeUtil.fieldToBoolean(shouldReadDeviceIdsOnceField);
            if (shouldReadDeviceIdsOnce != null && shouldReadDeviceIdsOnce.booleanValue()) {
                attribioConfig.enableDeviceIdsReadingOnce();
            }

            Integer eventDeduplicationIdsMaxSize = AttribioBridgeUtil.fieldToInteger(eventDeduplicationIdsMaxSizeField);
            if (eventDeduplicationIdsMaxSize != null) {
                attribioConfig.setEventDeduplicationIdsMaxSize(eventDeduplicationIdsMaxSize);
            }

            // First session delay
            Boolean isFirstSessionDelayEnabled = AttribioBridgeUtil.fieldToBoolean(isFirstSessionDelayEnabledField);
            if (isFirstSessionDelayEnabled != null) {
                if (isFirstSessionDelayEnabled) {
                    attribioConfig.enableFirstSessionDelay();
                }
            }

            // store info
            String storeInfoString = AttribioBridgeUtil.fieldToString(storeInfoField);

            try {
                JSONObject jsonStoreInfo = new JSONObject(storeInfoString);

                Object storeNameField = jsonStoreInfo.get("storeName");
                Object storeAppIdField = jsonStoreInfo.get("storeAppId");

                String storeName = AttribioBridgeUtil.fieldToString(storeNameField);
                String storeAppId = AttribioBridgeUtil.fieldToString(storeAppIdField);
                AttribioStoreInfo storeInfo = new AttribioStoreInfo(storeName);
                storeInfo.setStoreAppId(storeAppId);

                // set store info
                attribioConfig.setStoreInfo(storeInfo);
            } catch (Exception e) {
                AttribioFactory.getLogger().error("AttribioBridgeInstance storeInfo: %s", e.getMessage());
            }

            // AppSetId reading
            Boolean isAppSetIdReadingEnabled = AttribioBridgeUtil.fieldToBoolean(isAppSetIdReadingEnabledField);
            if (isAppSetIdReadingEnabled != null) {
                if (!isAppSetIdReadingEnabled) {
                    attribioConfig.disableAppSetIdReading();
                }
            }

            // FbId reading
            Boolean isFbIdReadingEnabled = AttribioBridgeUtil.fieldToBoolean(isFbIdReadingEnabledField);
            if (isFbIdReadingEnabled != null) {
                if (!isFbIdReadingEnabled) {
                    attribioConfig.disableFbIdReading();
                }
            }

            enableBridgeSecurity();

            Attribio.initSdk(attribioConfig);

            isInitialized = true;

        } catch (Exception e) {
            AttribioFactory.getLogger().error("AttribioBridgeInstance onCreate: %s", e.getMessage());
        }
    }

    @JavascriptInterface
    public void requestBridgeToken() {
        if (webView == null) {
            return;
        }
        enableBridgeSecurity();
    }

    @JavascriptInterface
    public void onResume() {
        onResume(null);
    }

    @JavascriptInterface
    public void onResume(String bridgeToken) {
        if (!isBridgeAuthorized(bridgeToken)) {
            return;
        }
        if (!isInitialized()) {
            return;
        }
        Attribio.onResume();
    }

    @JavascriptInterface
    public void onPause() {
        onPause(null);
    }

    @JavascriptInterface
    public void onPause(String bridgeToken) {
        if (!isBridgeAuthorized(bridgeToken)) {
            return;
        }
        if (!isInitialized()) {
            return;
        }
        Attribio.onPause();
    }

    @JavascriptInterface
    public void enable() {
        enable(null);
    }

    @JavascriptInterface
    public void enable(String bridgeToken) {
        if (!isBridgeAuthorized(bridgeToken)) {
            return;
        }
        if (!isInitialized()) {
            return;
        }
        Attribio.enable();
    }

    @JavascriptInterface
    public void disable() {
        disable(null);
    }

    @JavascriptInterface
    public void disable(String bridgeToken) {
        if (!isBridgeAuthorized(bridgeToken)) {
            return;
        }
        if (!isInitialized()) {
            return;
        }
        Attribio.disable();
    }

    @JavascriptInterface
    public void isEnabled(String callback) {
        isEnabled(callback, null);
    }

    @JavascriptInterface
    public void isEnabled(String callback, String bridgeToken) {
        if (!isBridgeAuthorized(bridgeToken)) {
            return;
        }
        if (!isInitialized()) {
            return;
        }
        Attribio.isEnabled(application.getApplicationContext(),new OnIsEnabledListener() {
            @Override
            public void onIsEnabledRead(boolean isEnabled) {
                AttribioBridgeUtil.execSingleValueCallback(webView, callback, String.valueOf(isEnabled));
            }
        });
    }

    @JavascriptInterface
    public void switchToOfflineMode() {
        switchToOfflineMode(null);
    }

    @JavascriptInterface
    public void switchToOfflineMode(String bridgeToken) {
        if (!isBridgeAuthorized(bridgeToken)) {
            return;
        }
        if (!isInitialized()) {
            return;
        }
        Attribio.switchToOfflineMode();
    }

    @JavascriptInterface
    public void switchBackToOnlineMode() {
        switchBackToOnlineMode(null);
    }

    @JavascriptInterface
    public void switchBackToOnlineMode(String bridgeToken) {
        if (!isBridgeAuthorized(bridgeToken)) {
            return;
        }
        if (!isInitialized()) {
            return;
        }
        Attribio.switchBackToOnlineMode();
    }

    @JavascriptInterface
    public void gdprForgetMe() {
        gdprForgetMe(null);
    }

    @JavascriptInterface
    public void gdprForgetMe(String bridgeToken) {
        if (!isBridgeAuthorized(bridgeToken)) {
            return;
        }
        if (!isInitialized()) {
            return;
        }
        Attribio.gdprForgetMe(application.getApplicationContext());
    }

    @JavascriptInterface
    public void endFirstSessionDelay() {
        endFirstSessionDelay(null);
    }

    @JavascriptInterface
    public void endFirstSessionDelay(String bridgeToken) {
        if (!isBridgeAuthorized(bridgeToken)) {
            return;
        }
        if (!isInitialized()) {
            return;
        }
        Attribio.endFirstSessionDelay();
    }

    @JavascriptInterface
    public void enableCoppaComplianceInDelay() {
        enableCoppaComplianceInDelay(null);
    }

    @JavascriptInterface
    public void enableCoppaComplianceInDelay(String bridgeToken) {
        if (!isBridgeAuthorized(bridgeToken)) {
            return;
        }
        if (!isInitialized()) {
            return;
        }
        Attribio.enableCoppaComplianceInDelay();
    }

    @JavascriptInterface
    public void disableCoppaComplianceInDelay() {
        disableCoppaComplianceInDelay(null);
    }

    @JavascriptInterface
    public void disableCoppaComplianceInDelay(String bridgeToken) {
        if (!isBridgeAuthorized(bridgeToken)) {
            return;
        }
        if (!isInitialized()) {
            return;
        }
        Attribio.disableCoppaComplianceInDelay();
    }

    @JavascriptInterface
    public void enablePlayStoreKidsComplianceInDelay() {
        enablePlayStoreKidsComplianceInDelay(null);
    }

    @JavascriptInterface
    public void enablePlayStoreKidsComplianceInDelay(String bridgeToken) {
        if (!isBridgeAuthorized(bridgeToken)) {
            return;
        }
        if (!isInitialized()) {
            return;
        }
        Attribio.enablePlayStoreKidsComplianceInDelay();
    }

    @JavascriptInterface
    public void disablePlayStoreKidsComplianceInDelay() {
        disablePlayStoreKidsComplianceInDelay(null);
    }

    @JavascriptInterface
    public void disablePlayStoreKidsComplianceInDelay(String bridgeToken) {
        if (!isBridgeAuthorized(bridgeToken)) {
            return;
        }
        if (!isInitialized()) {
            return;
        }
        Attribio.disablePlayStoreKidsComplianceInDelay();
    }

    @JavascriptInterface
    public void setExternalDeviceIdInDelay(String externalDeviceId) {
        setExternalDeviceIdInDelay(externalDeviceId, null);
    }

    @JavascriptInterface
    public void setExternalDeviceIdInDelay(String externalDeviceId, String bridgeToken) {
        if (!isBridgeAuthorized(bridgeToken)) {
            return;
        }
        if (!isInitialized()) {
            return;
        }
        Attribio.setExternalDeviceIdInDelay(externalDeviceId);
    }

    @JavascriptInterface
    public void getGoogleAdId(final String callback) {
        getGoogleAdId(callback, null);
    }

    @JavascriptInterface
    public void getGoogleAdId(final String callback, String bridgeToken) {
        if (!isBridgeAuthorized(bridgeToken)) {
            return;
        }
        if (!isInitialized()) {
            return;
        }
        Attribio.getGoogleAdId(application.getApplicationContext(), new OnGoogleAdIdReadListener() {
            @Override
            public void onGoogleAdIdRead(String googleAdId) {
                AttribioBridgeUtil.execSingleValueCallback(webView, callback, googleAdId);
            }
        });
    }

    @JavascriptInterface
    public void getOaid(final String callback) {
        getOaid(callback, null);
    }

    // Read through reflection like the core SDK, so the bridge needs no oaid plugin; without it, or when
    // AttribioOaid.readOaid() was not called, the callback gets null.
    @JavascriptInterface
    public void getOaid(final String callback, String bridgeToken) {
        if (!isBridgeAuthorized(bridgeToken)) {
            return;
        }
        if (!isInitialized()) {
            return;
        }
        final Context context = application.getApplicationContext();
        new Thread(new Runnable() {
            @Override
            public void run() {
                String oaid = null;
                try {
                    Map<?, ?> oaidParameters = (Map<?, ?>) Class.forName("com.attribio.sdk.oaid.Util")
                            .getMethod("getOaidParameters", Context.class, ILogger.class)
                            .invoke(null, context, AttribioBridgeUtil.getLogger());
                    if (oaidParameters != null) {
                        oaid = (String) oaidParameters.get("oaid");
                    }
                } catch (Throwable t) {
                    AttribioBridgeUtil.getLogger().debug("OAID not read: %s", t.getMessage());
                }
                AttribioBridgeUtil.execSingleValueCallback(webView, callback, oaid);
            }
        }).start();
    }

    @JavascriptInterface
    public void getAmazonAdId(final String callbackSuccess) {
        getAmazonAdId(callbackSuccess, null);
    }

    @JavascriptInterface
    public void getAmazonAdId(final String callbackSuccess, String bridgeToken) {
        if (!isBridgeAuthorized(bridgeToken)) {
            return;
        }
        if (!isInitialized()) {
            return;
        }
        Attribio.getAmazonAdId(application.getApplicationContext(),new OnAmazonAdIdReadListener() {
            @Override
            public void onAmazonAdIdRead(String adid) {
                AttribioBridgeUtil.execSingleValueCallback(webView, callbackSuccess, adid);
            }
        });
    }

    @JavascriptInterface
    public void getAdid(final String callback) {
        getAdid(callback, null);
    }

    @JavascriptInterface
    public void getAdid(final String callback, String bridgeToken) {
        if (!isBridgeAuthorized(bridgeToken)) {
            return;
        }
        if (!isInitialized()) {
            return;
        }
        Attribio.getAdid(new OnAdidReadListener() {
            @Override
            public void onAdidRead(String adid) {
                AttribioBridgeUtil.execSingleValueCallback(webView, callback, adid);
            }
        });
    }

    @JavascriptInterface
    public void getAdidWithTimeout(final long timeoutInMilliSec, final String callback) {
        getAdidWithTimeout(timeoutInMilliSec, callback, null);
    }

    @JavascriptInterface
    public void getAdidWithTimeout(final long timeoutInMilliSec, final String callback, String bridgeToken) {
        if (!isBridgeAuthorized(bridgeToken)) {
            return;
        }
        if (!isInitialized()) {
            return;
        }
        Attribio.getAdidWithTimeout(application.getApplicationContext(), timeoutInMilliSec,
                new OnAdidReadListener() {
                    @Override
                    public void onAdidRead(String adid) {
                        AttribioBridgeUtil.execAdidCallbackCommand(webView, callback, adid);
                    }
                });
    }

    @JavascriptInterface
    public void getAttribution(final String callback) {
        getAttribution(callback, null);
    }

    @JavascriptInterface
    public void getAttribution(final String callback, String bridgeToken) {
        if (!isBridgeAuthorized(bridgeToken)) {
            return;
        }
        if (!isInitialized()) {
            return;
        }
        Attribio.getAttribution(new OnAttributionReadListener() {
            @Override
            public void onAttributionRead(AttribioAttribution attribution) {
                AttribioBridgeUtil.execAttributionCallbackCommand(webView, callback, attribution);
            }

        });
    }

    @JavascriptInterface
    public void getAttributionWithTimeout(final long timeoutInMilliSec, final String callback) {
        getAttributionWithTimeout(timeoutInMilliSec, callback, null);
    }

    @JavascriptInterface
    public void getAttributionWithTimeout(final long timeoutInMilliSec, final String callback, String bridgeToken) {
        if (!isBridgeAuthorized(bridgeToken)) {
            return;
        }
        if (!isInitialized()) {
            return;
        }
        Attribio.getAttributionWithTimeout(application.getApplicationContext(), timeoutInMilliSec,
                new OnAttributionReadListener() {
                    @Override
                    public void onAttributionRead(AttribioAttribution attribution) {
                        AttribioBridgeUtil.execAttributionCallbackCommand(webView, callback, attribution);
                    }
                });
    }

    @JavascriptInterface
    public void getThirdPartySharingSettingsWithTimeout(final long timeoutInMilliSec, final String callback) {
        getThirdPartySharingSettingsWithTimeout(timeoutInMilliSec, callback, null);
    }

    @JavascriptInterface
    public void getThirdPartySharingSettingsWithTimeout(final long timeoutInMilliSec, final String callback, String bridgeToken) {
        if (!isBridgeAuthorized(bridgeToken)) {
            return;
        }
        if (!isInitialized()) {
            return;
        }
        Attribio.getThirdPartySharingSettingsWithTimeout(application.getApplicationContext(), timeoutInMilliSec,
                new OnThirdPartySharingSettingsReadListener() {
                    @Override
                    public void onThirdPartySharingSettingsRead(AttribioThirdPartySharingResult attribioThirdPartySharingResult) {
                        AttribioBridgeUtil.execThirdPartySharingSettingsCallbackCommand(webView, callback, attribioThirdPartySharingResult);
                    }
                });
    }

    @JavascriptInterface
    public void getSdkVersion(final String callback) {
        getSdkVersion(callback, null);
    }

    @JavascriptInterface
    public void getSdkVersion(final String callback, String bridgeToken) {
        if (!isBridgeAuthorized(bridgeToken)) {
            return;
        }
        if (!isInitialized()) {
            return;
        }
        Attribio.getSdkVersion(new OnSdkVersionReadListener() {
            @Override
            public void onSdkVersionRead(String sdkVersion) {
                AttribioBridgeUtil.execSingleValueCallback(webView, callback, sdkVersion);
            }
        });
    }

    @JavascriptInterface
    public void teardown() {
        teardown(null);
    }

    @JavascriptInterface
    public void teardown(String bridgeToken) {
        if (!isBridgeAuthorized(bridgeToken)) {
            return;
        }
        isInitialized = false;
        isOpeningDeferredDeeplinkEnabled = true;
        isBridgeSecurityEnabled = false;
        bridgeSecurityToken = null;
    }

    public void setWebView(WebView webView) {
        this.webView = webView;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR1) {
            webView.addJavascriptInterface(this, JAVASCRIPT_INTERFACE_NAME);
        }
        enableBridgeSecurity();
    }

    public void setApplicationContext(Application application) {
        this.application = application;
    }

    public void unregister() {
        if (!isInitialized()) {
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.HONEYCOMB) {
            this.webView.removeJavascriptInterface(JAVASCRIPT_INTERFACE_NAME);
        }


        application = null;
        webView = null;
        isInitialized = false;
        isBridgeSecurityEnabled = false;
        bridgeSecurityToken = null;
    }

}

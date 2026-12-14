package com.attribio.testapp;

import static com.attribio.testapp.MainActivity.baseUrl;
import static com.attribio.testapp.MainActivity.gdprUrl;

import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.util.SparseArray;

import com.attribio.sdk.Attribio;
import com.attribio.sdk.AttribioAttribution;
import com.attribio.sdk.AttribioConfig;
import com.attribio.sdk.AttribioDeeplink;
import com.attribio.sdk.AttribioEventFailure;
import com.attribio.sdk.AttribioEventSuccess;
import com.attribio.sdk.AttribioRemoteTrigger;
import com.attribio.sdk.AttribioSessionFailure;
import com.attribio.sdk.AttribioSessionSuccess;
import com.attribio.sdk.AttribioStoreInfo;
import com.attribio.sdk.AttribioTestOptions;
import com.attribio.sdk.AttribioThirdPartySharingResult;
import com.attribio.sdk.LogLevel;
import com.attribio.sdk.OnAttributionChangedListener;
import com.attribio.sdk.OnDeeplinkResolvedListener;
import com.attribio.sdk.OnDeferredDeeplinkResponseListener;
import com.attribio.sdk.OnEventTrackingFailedListener;
import com.attribio.sdk.OnEventTrackingSucceededListener;
import com.attribio.sdk.OnLastDeeplinkReadListener;
import com.attribio.sdk.OnRemoteTriggerListener;
import com.attribio.sdk.OnSessionTrackingFailedListener;
import com.attribio.sdk.OnSessionTrackingSucceededListener;
import com.attribio.sdk.OnThirdPartySharingSettingsChangedListener;
import com.attribio.test_options.TestConnectionOptions;

import java.util.HashMap;
import java.util.List;
import java.util.Map;


public class AttribioCommandExecutor {
    private static final String TAG = "AttribioCommandExecutor";
    private Context context;
    private String basePath;
    private String gdprPath;
    private String subscriptionPath;
    private String purchaseVerificationPath;
    private SparseArray<AttribioConfig> savedConfigs = new SparseArray<>();
    private Command command;

    public AttribioCommandExecutor(Context context) {
        this.context = context;
    }

    public void executeCommand(final Command sentCommand) {
        new Handler(Looper.getMainLooper()).post(() -> {
            command = sentCommand;
            switch (sentCommand.methodName) {
                // case "factory": factory(); break;
                case "testOptions": testOptions(); break;
                case "config": config(); break;
                case "start": start(); break;
                case "resume": resume(); break;
                case "pause": pause(); break;
                case "setEnabled": setEnabled(); break;
                case "setOfflineMode": setOfflineMode(); break;
                // case "teardown": teardown(); break;
                case "openDeeplink": openDeeplink(); break;
                case "gdprForgetMe": gdprForgetMe(); break;
                case "processDeeplink" : processDeeplink(); break;
                case "attributionGetter" : attributionGetter(); break;
                case "attributionGetterWithTimeout" : attributionGetterWithTimeout(); break;
                case "adidGetter" : adidGetter(); break;
                case "adidGetterWithTimeout" : adidGetterWithTimeout(); break;
                case "getLastDeeplink" : getLastDeeplink(); break;
                case "endFirstSessionDelay" : endFirstSessionDelay(); break;
                case "coppaComplianceInDelay" : coppaComplianceInDelay(); break;
                case "playStoreKidsComplianceInDelay" : playStoreKidsComplianceInDelay(); break;
                case "externalDeviceIdInDelay" : externalDeviceIdInDelay(); break;
                case "sdkVersionGetter" : sdkVersionGetter(); break;
                case "googleAdIdGetter" : googleAdIdGetter(); break;
                case "amazonAdIdGetter" : amazonAdIdGetter(); break;
                case "tpsSettingsGetter" : tpsSettingsGetter(); break;
                //case "testBegin": testBegin(); break;
                // case "testEnd": testEnd(); break;
            }
        });
    }
/*
    private void factory() {
        if (command.containsParameter("basePath")) {
            this.basePath = command.getFirstParameterValue("basePath");
        }
        if (command.containsParameter("timerInterval")) {
            long timerInterval = Long.parseLong(command.getFirstParameterValue("timerInterval"));
            AttribioFactory.setTimerInterval(timerInterval);
        }
        if (command.containsParameter("timerStart")) {
            long timerStart = Long.parseLong(command.getFirstParameterValue("timerStart"));
            AttribioFactory.setTimerStart(timerStart);
        }
        if (command.containsParameter("sessionInterval")) {
            long sessionInterval = Long.parseLong(command.getFirstParameterValue("sessionInterval"));
            AttribioFactory.setSessionInterval(sessionInterval);
        }
        if (command.containsParameter("subsessionInterval")) {
            long subsessionInterval = Long.parseLong(command.getFirstParameterValue("subsessionInterval"));
            AttribioFactory.setSubsessionInterval(subsessionInterval);
        }
    }
*/

    private void testOptions() {
        AttribioTestOptions testOptions = new AttribioTestOptions();
        testOptions.baseUrl = baseUrl;
        testOptions.gdprUrl = gdprUrl;
        testOptions.subscriptionUrl = baseUrl; // TODO: for now, consider making it separate
        testOptions.purchaseVerificationUrl = baseUrl; // TODO: for now, consider making it separate
        if (command.containsParameter("basePath")) {
            basePath = command.getFirstParameterValue("basePath");
            gdprPath = command.getFirstParameterValue("basePath");
            subscriptionPath = command.getFirstParameterValue("basePath");
            purchaseVerificationPath = command.getFirstParameterValue("basePath");
        }
        if (command.containsParameter("timerInterval")) {
            long timerInterval = Long.parseLong(command.getFirstParameterValue("timerInterval"));
            testOptions.timerIntervalInMilliseconds = timerInterval;
        }
        if (command.containsParameter("timerStart")) {
            long timerStart = Long.parseLong(command.getFirstParameterValue("timerStart"));
            testOptions.timerStartInMilliseconds = timerStart;
        }
        if (command.containsParameter("sessionInterval")) {
            long sessionInterval = Long.parseLong(command.getFirstParameterValue("sessionInterval"));
            testOptions.sessionIntervalInMilliseconds = sessionInterval;
        }
        if (command.containsParameter("subsessionInterval")) {
            long subsessionInterval = Long.parseLong(command.getFirstParameterValue("subsessionInterval"));
            testOptions.subsessionIntervalInMilliseconds = subsessionInterval;
        }
        if (command.containsParameter("tryInstallReferrer")) {
            String tryInstallReferrerString = command.getFirstParameterValue("tryInstallReferrer");
            Boolean tryInstallReferrerBoolean = Util.strictParseStringToBoolean(tryInstallReferrerString);
            if (tryInstallReferrerBoolean != null) {
                testOptions.tryInstallReferrer = tryInstallReferrerBoolean;
            }
        }
        if (command.containsParameter("noBackoffWait")) {
            String noBackoffWaitString = command.getFirstParameterValue("noBackoffWait");
            Boolean noBackoffWaitBoolean = Util.strictParseStringToBoolean(noBackoffWaitString);
            if (noBackoffWaitBoolean != null) {
                testOptions.noBackoffWait = noBackoffWaitBoolean;
            }
        }
        if (command.containsParameter("doNotIgnoreSystemLifecycleBootstrap")) {
            String doNotIgnoreSystemLifecycleBootstrapString =
              command.getFirstParameterValue("doNotIgnoreSystemLifecycleBootstrap");
            Boolean doNotIgnoreSystemLifecycleBootstrap =
              Util.strictParseStringToBoolean(doNotIgnoreSystemLifecycleBootstrapString);
            if (doNotIgnoreSystemLifecycleBootstrap != null
              && doNotIgnoreSystemLifecycleBootstrap.booleanValue())
            {
                testOptions.ignoreSystemLifecycleBootstrap = false;
            }
        }

        boolean useTestConnectionOptions = false;
        if (command.containsParameter("teardown")) {
            List<String> teardownOptions = command.parameters.get("teardown");
            for (String teardownOption : teardownOptions) {
                if (teardownOption.equals("resetSdk")) {
                    testOptions.teardown = true;
                    testOptions.basePath = basePath;
                    testOptions.gdprPath = gdprPath;
                    testOptions.subscriptionPath = subscriptionPath;
                    testOptions.purchaseVerificationPath = purchaseVerificationPath;
                    useTestConnectionOptions = true;
                    testOptions.tryInstallReferrer = false;
                }
                if (teardownOption.equals("deleteState")) {
                    testOptions.context = this.context;
                }
                if (teardownOption.equals("resetTest")) {
                    savedConfigs.clear();
                    testOptions.timerIntervalInMilliseconds = (long) -1;
                    testOptions.timerStartInMilliseconds = (long) -1;
                    testOptions.sessionIntervalInMilliseconds = (long) -1;
                    testOptions.subsessionIntervalInMilliseconds = (long) -1;
                }
                if (teardownOption.equals("sdk")) {
                    testOptions.teardown = true;
                    testOptions.basePath = null;
                    testOptions.gdprPath = null;
                    testOptions.subscriptionPath = null;
                    testOptions.purchaseVerificationPath = null;
                }
                if (teardownOption.equals("test")) {
                    savedConfigs = null;
                    testOptions.timerIntervalInMilliseconds = (long) -1;
                    testOptions.timerStartInMilliseconds = (long) -1;
                    testOptions.sessionIntervalInMilliseconds = (long) -1;
                    testOptions.subsessionIntervalInMilliseconds = (long) -1;
                }
            }
        }
        Attribio.setTestOptions(testOptions);
        if (useTestConnectionOptions) {
            TestConnectionOptions.setTestConnectionOptions();
        }
    }

    private void config() {
        int configNumber = 0;
        if (command.parameters.containsKey("configName")) {
            String configName = command.getFirstParameterValue("configName");
            configNumber = Integer.parseInt(configName.substring(configName.length() - 1));
        }

        AttribioConfig attribioConfig;

        if (savedConfigs.indexOfKey(configNumber) >= 0) {
            attribioConfig = savedConfigs.get(configNumber);
        } else {
            String environment = command.getFirstParameterValue("environment");
            String appId = command.getFirstParameterValue("appToken");
            Context context = this.context;
            if ("null".equalsIgnoreCase(command.getFirstParameterValue("context"))) {
                context = null;
            }
            attribioConfig = new AttribioConfig(context, appId, environment);
//            String logLevel = command.getFirstParameterValue("logLevel");
//            attribioConfig.setLogLevel(LogLevel.valueOf(logLevel));
            attribioConfig.setLogLevel(LogLevel.VERBOSE);

            savedConfigs.put(configNumber, attribioConfig);
        }

        if (command.containsParameter("logLevel")) {
            String logLevelS = command.getFirstParameterValue("logLevel");
            LogLevel logLevel = null;
            switch (logLevelS) {
                case "verbose": logLevel = LogLevel.VERBOSE;
                    break;
                case "debug": logLevel = LogLevel.DEBUG;
                    break;
                case "info": logLevel = LogLevel.INFO;
                    break;
                case "warn": logLevel = LogLevel.WARN;
                    break;
                case "error": logLevel = LogLevel.ERROR;
                    break;
                case "assert": logLevel = LogLevel.ASSERT;
                    break;
                case "suppress": logLevel = LogLevel.SUPPRESS;
                    break;
            }
            Log.d("TestApp", logLevel.toString());
            attribioConfig.setLogLevel(logLevel);
        }

        if (command.containsParameter("sdkPrefix")) {
            String sdkPrefix = command.getFirstParameterValue("sdkPrefix");
            attribioConfig.setSdkPrefix(sdkPrefix);
        }

        if (command.containsParameter("defaultTracker")) {
            String defaultTracker = command.getFirstParameterValue("defaultTracker");
            attribioConfig.setDefaultTracker(defaultTracker);
        }

        if (command.containsParameter("needsCost")) {
            String isCostDataInAttributionEnabledS = command.getFirstParameterValue("needsCost");
            boolean isCostDataInAttributionEnabled = "true".equals(isCostDataInAttributionEnabledS);
            if (isCostDataInAttributionEnabled) {
                attribioConfig.enableCostDataInAttribution();
            }
        }

        if (command.containsParameter("sendInBackground")) {
            String isSendingInBackgroundEnabledS = command.getFirstParameterValue("sendInBackground");
            boolean isSendingInBackgroundEnabled = "true".equals(isSendingInBackgroundEnabledS);
            if (isSendingInBackgroundEnabled) {
                attribioConfig.enableSendingInBackground();
            }
        }

        if (command.containsParameter("eventDeduplicationIdsMaxSize")) {
            String eventDeduplicationIdsMaxSizeS = command.getFirstParameterValue("eventDeduplicationIdsMaxSize");
            int eventDeduplicationIdsMaxSize = Integer.parseInt(eventDeduplicationIdsMaxSizeS);
            attribioConfig.setEventDeduplicationIdsMaxSize(eventDeduplicationIdsMaxSize);
        }

        if (command.containsParameter("externalDeviceId")) {
            String externalDeviceId = command.getFirstParameterValue("externalDeviceId");
            attribioConfig.setExternalDeviceId(externalDeviceId);
        }

        if (command.containsParameter("coppaCompliant")) {
            String coppaCompliantS = command.getFirstParameterValue("coppaCompliant");
            boolean coppaCompliant = "true".equals(coppaCompliantS);
            if (coppaCompliant) {
                attribioConfig.enableCoppaCompliance();
            }
        }

        if (command.containsParameter("playStoreKids")) {
            String playStoreKidsS = command.getFirstParameterValue("playStoreKids");
            boolean playStoreKids = "true".equals(playStoreKidsS);
            if (playStoreKids) {
                attribioConfig.enablePlayStoreKidsCompliance();
            }
        }

        if (command.containsParameter("storeName")) {
            AttribioStoreInfo storeInfo;
            String storeName = command.getFirstParameterValue("storeName");
            storeInfo = new AttribioStoreInfo(storeName);

            if (command.containsParameter("storeAppId")) {
                String storeAppId = command.getFirstParameterValue("storeAppId");
                storeInfo.setStoreAppId(storeAppId);
            }
            attribioConfig.setStoreInfo(storeInfo);
        }

        if(command.containsParameter("deferredDeeplinkCallback")) {
            attribioConfig.setOnDeferredDeeplinkResponseListener(new OnDeferredDeeplinkResponseListener() {
                @Override
                public boolean launchReceivedDeeplink(Uri deeplink) {
                    if (deeplink == null) {
                        Log.d("TestApp", "Deeplink Response, uri = null");
                        return false;
                    }

                    Log.d("TestApp", "Deeplink Response, uri = " + deeplink.toString());

                    return deeplink.toString().startsWith("attribiotest");
                }
            });
        }

        if (command.containsParameter("attributionCallbackSendAll")) {
            final String localBasePath = basePath;
            attribioConfig.setOnAttributionChangedListener(new OnAttributionChangedListener() {
                @Override
                public void onAttributionChanged(AttribioAttribution attribution) {
                    Log.d("TestApp", "attribution = " + attribution.toString());

                    // TODO: do we wanna map actual backend param names into the toMap() method?
                    // MainActivity.testLibrary.setInfoToSend(attribution.toMap());
                    Map<String, String> fields = new HashMap<>();
                    if (attribution.trackerToken != null) fields.put("tracker_token", attribution.trackerToken);
                    if (attribution.trackerName != null) fields.put("tracker_name", attribution.trackerName);
                    if (attribution.network != null) fields.put("network", attribution.network);
                    if (attribution.campaign != null) fields.put("campaign", attribution.campaign);
                    if (attribution.adgroup != null) fields.put("adgroup", attribution.adgroup);
                    if (attribution.creative != null) fields.put("creative", attribution.creative);
                    if (attribution.clickLabel != null) fields.put("click_label", attribution.clickLabel);
                    if (attribution.costType != null) fields.put("cost_type", attribution.costType);
                    if (attribution.costAmount != null) fields.put("cost_amount", attribution.costAmount.toString());
                    if (attribution.costCurrency != null) fields.put("cost_currency", attribution.costCurrency);
                    if (attribution.fbInstallReferrer != null) fields.put("fb_install_referrer", attribution.fbInstallReferrer);
                    if (attribution.jsonResponse != null) fields.put("json_response", attribution.jsonResponse);
                    MainActivity.testLibrary.setInfoToSend(fields);
                    MainActivity.testLibrary.sendInfoToServer(localBasePath);
                }
            });
        }

        if (command.containsParameter("thirdPartySharingSettingsChangedCallbackSendAll")) {
            final String localBasePath = basePath;
            attribioConfig.setOnThirdPartySharingSettingsChangedListener(new OnThirdPartySharingSettingsChangedListener() {
                @Override
                public void onThirdPartySharingSettingsChanged(AttribioThirdPartySharingResult result) {
                    Map<String, String> fields = new HashMap<>();
                    if (result != null && result.getThirdPartySharingSettingsJson() != null) {
                        fields.put("third_party_sharing_settings", result.getThirdPartySharingSettingsJson());
                    }
                    MainActivity.testLibrary.setInfoToSend(fields);
                    MainActivity.testLibrary.sendInfoToServer(localBasePath);
                }
            });
        }

        if (command.containsParameter("sessionCallbackSendSuccess")) {
            final String localBasePath = basePath;
            attribioConfig.setOnSessionTrackingSucceededListener(new OnSessionTrackingSucceededListener() {
                @Override
                public void onSessionTrackingSucceeded(AttribioSessionSuccess sessionSuccessResponseData) {
                    Log.d("TestApp", "session_success = " + sessionSuccessResponseData.toString());

                    MainActivity.testLibrary.addInfoToSend("message", sessionSuccessResponseData.message);
                    MainActivity.testLibrary.addInfoToSend("timestamp", sessionSuccessResponseData.timestamp);
                    MainActivity.testLibrary.addInfoToSend("adid", sessionSuccessResponseData.adid);
                    if (sessionSuccessResponseData.jsonResponse != null) {
                        MainActivity.testLibrary.addInfoToSend("jsonResponse", sessionSuccessResponseData.jsonResponse.toString());
                    }
                    MainActivity.testLibrary.sendInfoToServer(localBasePath);
                }
            });
        }

        if (command.containsParameter("sessionCallbackSendFailure")) {
            final String localBasePath = basePath;
            attribioConfig.setOnSessionTrackingFailedListener(new OnSessionTrackingFailedListener() {
                @Override
                public void onSessionTrackingFailed(AttribioSessionFailure sessionFailureResponseData) {
                    Log.d("TestApp", "session_fail = " + sessionFailureResponseData.toString());

                    MainActivity.testLibrary.addInfoToSend("message", sessionFailureResponseData.message);
                    MainActivity.testLibrary.addInfoToSend("timestamp", sessionFailureResponseData.timestamp);
                    MainActivity.testLibrary.addInfoToSend("adid", sessionFailureResponseData.adid);
                    MainActivity.testLibrary.addInfoToSend("willRetry", String.valueOf(sessionFailureResponseData.willRetry));
                    if (sessionFailureResponseData.jsonResponse != null) {
                        MainActivity.testLibrary.addInfoToSend("jsonResponse", sessionFailureResponseData.jsonResponse.toString());
                    }
                    MainActivity.testLibrary.sendInfoToServer(localBasePath);
                }
            });
        }

        if (command.containsParameter("eventCallbackSendSuccess")) {
            final String localBasePath = basePath;
            attribioConfig.setOnEventTrackingSucceededListener(new OnEventTrackingSucceededListener() {
                @Override
                public void onEventTrackingSucceeded(AttribioEventSuccess eventSuccessResponseData) {
                    Log.d("TestApp", "event_success = " + eventSuccessResponseData.toString());

                    MainActivity.testLibrary.addInfoToSend("message", eventSuccessResponseData.message);
                    MainActivity.testLibrary.addInfoToSend("timestamp", eventSuccessResponseData.timestamp);
                    MainActivity.testLibrary.addInfoToSend("adid", eventSuccessResponseData.adid);
                    MainActivity.testLibrary.addInfoToSend("eventToken", eventSuccessResponseData.eventToken);
                    MainActivity.testLibrary.addInfoToSend("callbackId", eventSuccessResponseData.callbackId);
                    if (eventSuccessResponseData.jsonResponse != null ) {
                        MainActivity.testLibrary.addInfoToSend("jsonResponse", eventSuccessResponseData.jsonResponse.toString());
                    }
                    MainActivity.testLibrary.sendInfoToServer(localBasePath);
                }
            });
        }

        if (command.containsParameter("eventCallbackSendFailure")) {
            final String localBasePath = basePath;
            attribioConfig.setOnEventTrackingFailedListener(new OnEventTrackingFailedListener() {
                @Override
                public void onEventTrackingFailed(AttribioEventFailure eventFailureResponseData) {
                    Log.d("TestApp", "event_fail = " + eventFailureResponseData.toString());

                    MainActivity.testLibrary.addInfoToSend("message", eventFailureResponseData.message);
                    MainActivity.testLibrary.addInfoToSend("timestamp", eventFailureResponseData.timestamp);
                    MainActivity.testLibrary.addInfoToSend("adid", eventFailureResponseData.adid);
                    MainActivity.testLibrary.addInfoToSend("eventToken", eventFailureResponseData.eventToken);
                    MainActivity.testLibrary.addInfoToSend("callbackId", eventFailureResponseData.callbackId);
                    MainActivity.testLibrary.addInfoToSend("willRetry", String.valueOf(eventFailureResponseData.willRetry));
                    if (eventFailureResponseData.jsonResponse != null) {
                        MainActivity.testLibrary.addInfoToSend("jsonResponse", eventFailureResponseData.jsonResponse.toString());
                    }
                    MainActivity.testLibrary.sendInfoToServer(localBasePath);
                }
            });
        }

        if (command.containsParameter("deferredDeeplinkCallback")) {
            String launchDeferredDeeplinkS = command.getFirstParameterValue("deferredDeeplinkCallback");
            final boolean launchDeferredDeeplink = "true".equals(launchDeferredDeeplinkS);
            final String localBasePath = basePath;
            attribioConfig.setOnDeferredDeeplinkResponseListener(new OnDeferredDeeplinkResponseListener() {
                @Override
                public boolean launchReceivedDeeplink(Uri deeplink) {
                    Log.d("TestApp", "deferred_deep_link = " + deeplink.toString());
                    MainActivity.testLibrary.addInfoToSend("deeplink", deeplink.toString());
                    MainActivity.testLibrary.sendInfoToServer(localBasePath);
                    return launchDeferredDeeplink;
                }
            });
        }

        if (command.containsParameter("remoteTriggerCallback")) {
            Log.d("TestApp", "remoteTriggerCallback detected");
            final String localBasePath = basePath;
            attribioConfig.setOnRemoteTriggerListener(new OnRemoteTriggerListener() {
                @Override
                public void onRemoteTrigger(AttribioRemoteTrigger trigger) {
                    Log.d("TestApp", "Remote trigger callback called!");
                    Log.d("TestApp", String.format("onRemoteTrigger label: %s, payload: %s", trigger.getLabel(), trigger.getPayload()));
                    MainActivity.testLibrary.addInfoToSend("label", trigger.getLabel());

                    if (trigger.getPayload() != null) {
                        MainActivity.testLibrary.addInfoToSend("payload", trigger.getPayload().toString());
                    } else {
                        Log.d("TestApp", "Remote trigger payload is null");
                        MainActivity.testLibrary.addInfoToSend("payload", "null");
                    }

                    MainActivity.testLibrary.sendInfoToServer(localBasePath);
                }
            });
        }

        if (command.containsParameter("firstSessionDelayEnabled")) {
            String firstSessionDelayEnabledS = command.getFirstParameterValue("firstSessionDelayEnabled");
            boolean firstSessionDelayEnabled = "true".equals(firstSessionDelayEnabledS);
            if (firstSessionDelayEnabled) {
                attribioConfig.enableFirstSessionDelay();
            }
        }

        if (command.containsParameter("appSetIdReadingEnabled")) {
            String appSetIdReadingEnabledS = command.getFirstParameterValue("appSetIdReadingEnabled");
            boolean appSetIdReadingEnabled = "true".equals(appSetIdReadingEnabledS);
            if (!appSetIdReadingEnabled) {
                attribioConfig.disableAppSetIdReading();
            }
        }

        if (command.containsParameter("fbIdReadingEnabled")) {
            String fbIdReadingEnabledS = command.getFirstParameterValue("fbIdReadingEnabled");
            boolean fbIdReadingEnabled = "true".equals(fbIdReadingEnabledS);
            if (!fbIdReadingEnabled) {
                attribioConfig.disableFbIdReading();
            }
        }
    }

    private void start() {
        config();
        int configNumber = 0;
        if (command.parameters.containsKey("configName")) {
            String configName = command.getFirstParameterValue("configName");
            configNumber = Integer.parseInt(configName.substring(configName.length() - 1));
        }

        AttribioConfig attribioConfig = savedConfigs.get(configNumber);

        //attribioConfig.setBasePath(basePath);
        Attribio.initSdk(attribioConfig);

        this.savedConfigs.remove(0);
    }

    private void pause() {
        Attribio.onPause();
    }

    private void resume() {
        Attribio.onResume();
    }

    private void setEnabled() {
        Boolean enabled = Boolean.valueOf(command.getFirstParameterValue("enabled"));
        if (enabled){
            Attribio.enable();
        }else {
            Attribio.disable();
        }
    }

    private void setOfflineMode() {
        Boolean enabled = Boolean.valueOf(command.getFirstParameterValue("enabled"));
        if (enabled) {
            Attribio.switchToOfflineMode();
        }else {
            Attribio.switchBackToOnlineMode();
        }
    }

/*
    private void teardown() throws NullPointerException {
        String deleteStateString = command.getFirstParameterValue("deleteState");
        boolean deleteState = Boolean.parseBoolean(deleteStateString);

        Log.d("TestApp", "calling teardown with delete state");
        AttribioFactory.teardown(this.context, deleteState);
    }
*/
    private void openDeeplink() {
        String deeplink = command.getFirstParameterValue("deeplink");
        String referrer = command.getFirstParameterValue("referrer");

        AttribioDeeplink attribioDeeplink = new AttribioDeeplink(Uri.parse(deeplink));
        if (referrer != null) {
            attribioDeeplink.setReferrer(Uri.parse(referrer));
        }

        Attribio.processDeeplink(attribioDeeplink, this.context);
    }

    private void gdprForgetMe() {
        Attribio.gdprForgetMe(this.context);
    }

    private void processDeeplink() {
        String deeplink = command.getFirstParameterValue("deeplink");
        Uri deeplinkUri = Uri.parse(deeplink);
        final String localBasePath = basePath;
        AttribioDeeplink attribioDeeplink = new AttribioDeeplink(deeplinkUri);
        Attribio.processAndResolveDeeplink(attribioDeeplink, context, new OnDeeplinkResolvedListener() {
            @Override
            public void onDeeplinkResolved(String resolvedLink) {
                MainActivity.testLibrary.addInfoToSend("resolved_link", resolvedLink);
                MainActivity.testLibrary.sendInfoToServer(localBasePath);
            }
        });
    }

    private void attributionGetter() {
        String testCallbackId = command.getFirstParameterValue("testCallbackId");

        Attribio.getAttribution(attribution -> {
            Map<String, String> fields = new HashMap<>();
            fields.put("test_callback_id", testCallbackId);
            if (attribution.trackerToken != null)
                fields.put("tracker_token", attribution.trackerToken);
            if (attribution.trackerName != null)
                fields.put("tracker_name", attribution.trackerName);
            if (attribution.network != null)
                fields.put("network", attribution.network);
            if (attribution.campaign != null)
                fields.put("campaign", attribution.campaign);
            if (attribution.adgroup != null)
                fields.put("adgroup", attribution.adgroup);
            if (attribution.creative != null)
                fields.put("creative", attribution.creative);
            if (attribution.clickLabel != null)
                fields.put("click_label", attribution.clickLabel);
            if (attribution.costType != null)
                fields.put("cost_type", attribution.costType);
            if (attribution.costAmount != null)
                fields.put("cost_amount", attribution.costAmount.toString());
            if (attribution.costCurrency != null)
                fields.put("cost_currency", attribution.costCurrency);
            if (attribution.fbInstallReferrer != null)
                fields.put("fb_install_referrer", attribution.fbInstallReferrer);
            if (attribution.jsonResponse != null)
                fields.put("json_response", attribution.jsonResponse);

            MainActivity.testLibrary.setInfoToSend(fields);
            MainActivity.testLibrary.sendInfoToServer(basePath);
        });
    }

    private void attributionGetterWithTimeout() {
        long timeout = Long.parseLong(command.getFirstParameterValue("timeout"));
        String testCallbackId = command.getFirstParameterValue("testCallbackId");

        Attribio.getAttributionWithTimeout(context, timeout, attribution -> {
            Map<String, String> fields = new HashMap<>();
            fields.put("test_callback_id", testCallbackId);
            if (attribution != null) {
                if (attribution.trackerToken != null)
                    fields.put("tracker_token", attribution.trackerToken);
                if (attribution.trackerName != null)
                    fields.put("tracker_name", attribution.trackerName);
                if (attribution.network != null)
                    fields.put("network", attribution.network);
                if (attribution.campaign != null)
                    fields.put("campaign", attribution.campaign);
                if (attribution.adgroup != null)
                    fields.put("adgroup", attribution.adgroup);
                if (attribution.creative != null)
                    fields.put("creative", attribution.creative);
                if (attribution.clickLabel != null)
                    fields.put("click_label", attribution.clickLabel);
                if (attribution.costType != null)
                    fields.put("cost_type", attribution.costType);
                if (attribution.costAmount != null)
                    fields.put("cost_amount", attribution.costAmount.toString());
                if (attribution.costCurrency != null)
                    fields.put("cost_currency", attribution.costCurrency);
                if (attribution.fbInstallReferrer != null)
                    fields.put("fb_install_referrer", attribution.fbInstallReferrer);
                if (attribution.jsonResponse != null)
                    fields.put("json_response", attribution.jsonResponse);

                MainActivity.testLibrary.setInfoToSend(fields);
            } else {
                MainActivity.testLibrary.addInfoToSend("attribution", "null");
            }

            MainActivity.testLibrary.sendInfoToServer(basePath);
        });
    }

    private void adidGetter() {
        String testCallbackId = command.getFirstParameterValue("testCallbackId");

        Attribio.getAdid(adid -> {
            MainActivity.testLibrary.addInfoToSend("adid", adid);
            MainActivity.testLibrary.addInfoToSend("test_callback_id", testCallbackId);
            MainActivity.testLibrary.sendInfoToServer(basePath);
        });
    }

    private void adidGetterWithTimeout() {
        long timeout = Long.parseLong(command.getFirstParameterValue("timeout"));
        String testCallbackId = command.getFirstParameterValue("testCallbackId");

        Attribio.getAdidWithTimeout(context, timeout, adid -> {
            if (adid != null) {
                MainActivity.testLibrary.addInfoToSend("adid", adid);
            } else {
                MainActivity.testLibrary.addInfoToSend("adid", "null");
            }
            MainActivity.testLibrary.addInfoToSend("test_callback_id", testCallbackId);
            MainActivity.testLibrary.sendInfoToServer(basePath);
        });
    }

    private void tpsSettingsGetter() {
        long timeout = Long.parseLong(command.getFirstParameterValue("timeout"));
        String testCallbackId = command.getFirstParameterValue("testCallbackId");

        Attribio.getThirdPartySharingSettingsWithTimeout(context, timeout, attribioThirdPartySharingResult -> {
            Map<String, String> fields = new HashMap<>();
            if (attribioThirdPartySharingResult != null) {
                fields.put("third_party_sharing", attribioThirdPartySharingResult.getThirdPartySharingSettingsJson());
            }
            MainActivity.testLibrary.setInfoToSend(fields);
            MainActivity.testLibrary.addInfoToSend("test_callback_id", testCallbackId);
            MainActivity.testLibrary.sendInfoToServer(basePath);
        });
    }

    private void getLastDeeplink() {
        String testCallbackId = command.getFirstParameterValue("testCallbackId");
        final String localBasePath = basePath;

        Attribio.getLastDeeplink(context, new OnLastDeeplinkReadListener() {
            @Override
            public void onLastDeeplinkRead(Uri deeplink) {
                MainActivity.testLibrary.addInfoToSend("last_deeplink", deeplink == null ? "" : deeplink.toString());
                MainActivity.testLibrary.addInfoToSend("test_callback_id", testCallbackId);
                MainActivity.testLibrary.sendInfoToServer(localBasePath);
            }
        });
    }

    private void endFirstSessionDelay() {
        Attribio.endFirstSessionDelay();
    }

    private void coppaComplianceInDelay() {
        String isEnabledString = command.getFirstParameterValue("isEnabled");
        if ("true".equals(isEnabledString)) {
            Attribio.enableCoppaComplianceInDelay();
        }
        if ("false".equals(isEnabledString)) {
            Attribio.disableCoppaComplianceInDelay();
        }
    }

    private void playStoreKidsComplianceInDelay() {
        String isEnabledString = command.getFirstParameterValue("isEnabled");
        if ("true".equals(isEnabledString)) {
            Attribio.enablePlayStoreKidsComplianceInDelay();
        }
        if ("false".equals(isEnabledString)) {
            Attribio.disablePlayStoreKidsComplianceInDelay();
        }
    }

    private void externalDeviceIdInDelay() {
        String externalDeviceId = command.getFirstParameterValue("externalDeviceId");
        Attribio.setExternalDeviceIdInDelay(externalDeviceId);
    }

    private void sdkVersionGetter() {
        String testCallbackId = command.getFirstParameterValue("testCallbackId");

        Attribio.getSdkVersion(sdkVersion -> {
            MainActivity.testLibrary.addInfoToSend("sdk_version", sdkVersion);
            MainActivity.testLibrary.addInfoToSend("test_callback_id", testCallbackId);
            MainActivity.testLibrary.sendInfoToServer(basePath);
        });
    }

    private void googleAdIdGetter() {
        String testCallbackId = command.getFirstParameterValue("testCallbackId");

        Attribio.getGoogleAdId(context, googleAdId -> {
            MainActivity.testLibrary.addInfoToSend("gps_adid", googleAdId);
            MainActivity.testLibrary.addInfoToSend("test_callback_id", testCallbackId);
            MainActivity.testLibrary.sendInfoToServer(basePath);
        });
    }

    private void amazonAdIdGetter() {
        String testCallbackId = command.getFirstParameterValue("testCallbackId");

        Attribio.getAmazonAdId(context, amazonAdId -> {
            MainActivity.testLibrary.addInfoToSend("fire_adid", amazonAdId);
            MainActivity.testLibrary.addInfoToSend("test_callback_id", testCallbackId);
            MainActivity.testLibrary.sendInfoToServer(basePath);
        });
    }
/*
    private void testBegin() {
        if (command.containsParameter("teardown")) {
            this.basePath = command.getFirstParameterValue("basePath");
        }

        AttribioTestOptions teardownOption = new AttribioTestOptions();
        teardownOption.teardown = true;
        teardownOption.context = this.context;

        AttribioFactory.teardown(this.context);
        AttribioFactory.setTimerInterval(-1);
        AttribioFactory.setTimerStart(-1);
        AttribioFactory.setSessionInterval(-1);
        AttribioFactory.setSubsessionInterval(-1);
        savedConfigs = new HashMap<Integer, AttribioConfig>();
    }

    private void testEnd() {
        AttribioFactory.teardown(this.context, true);
    }
    */
}

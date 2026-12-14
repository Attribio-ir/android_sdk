package com.attribio.sdk;

import android.net.Uri;
import android.content.Context;
import android.os.Handler;

import com.attribio.sdk.scheduler.AsyncTaskExecutor;
import com.attribio.sdk.scheduler.SingleThreadCachedScheduler;
import com.attribio.sdk.scheduler.ThreadExecutor;

import java.util.List;
import java.util.ArrayList;
import java.util.Map;

/**
 * Class used to forward instructions to SDK which user gives as part of Attribio class interface.
 */
public class AttribioInstance {
    public static class PreLaunchActions {
        public List<IRunActivityHandler> preLaunchActionsArray;

        public PreLaunchActions() {
            preLaunchActionsArray = new ArrayList<>();
        }
    }

    /**
     * Is SDK enabled or not.
     */
    private Boolean startEnabled = null;

    /**
     * Is SDK offline or not.
     */
    private boolean startOffline = false;

    /**
     * ActivityHandler instance.
     */
    private IActivityHandler activityHandler;

    private PreLaunchActions preLaunchActions = new PreLaunchActions();

    private OnDeeplinkResolvedListener cachedDeeplinkResolutionCallback;

    private final ArrayList<OnAdidReadListener> cachedAdidReadCallbacks = new ArrayList<>();
    private final ArrayList<AttribioTimeoutCallback> cachedAdidReadTimeoutCallbacks = new ArrayList<>();
    private final ArrayList<OnAttributionReadListener> cachedAttributionReadCallbacks = new ArrayList<>();
    private final ArrayList<AttribioTimeoutCallback> cachedAttributionReadTimeoutCallbacks = new ArrayList<>();
    private final ArrayList<AttribioTimeoutCallback> cachedThirdPartySharingTimeoutCallbacks = new ArrayList<>();
    /**
     * Base path for Attribio packages.
     */
    private String basePath;

    /**
     * Path for GDPR package.
     */
    private String gdprPath;

    /**
     * Path for subscription package.
     */
    private String subscriptionPath;

    /**
     * Path for purchase verification package.
     */
    private String purchaseVerificationPath;

    /**
     * Called upon SDK initialisation.
     *
     * @param attribioConfig AttribioConfig object used for SDK initialisation
     */
    public void initSdk(final AttribioConfig attribioConfig) {
        if (attribioConfig == null) {
            AttribioFactory.getLogger().error("AttribioConfig missing");
            return;
        }
        if (!attribioConfig.isValid()) {
            AttribioFactory.getLogger().error("AttribioConfig not initialized correctly");
            return;
        }
        if (activityHandler != null) {
            AttribioFactory.getLogger().error("Attribio already initialized");
            return;
        }

        CrashReporter.initialize(
                attribioConfig.context, AttribioConfig.ENVIRONMENT_SANDBOX.equals(attribioConfig.environment));

        attribioConfig.preLaunchActions = preLaunchActions;
        attribioConfig.startEnabled = startEnabled;
        attribioConfig.startOffline = startOffline;
        attribioConfig.basePath = this.basePath;
        attribioConfig.gdprPath = this.gdprPath;
        attribioConfig.subscriptionPath = this.subscriptionPath;
        attribioConfig.purchaseVerificationPath = this.purchaseVerificationPath;
        attribioConfig.cachedDeeplinkResolutionCallback = cachedDeeplinkResolutionCallback;
        attribioConfig.cachedAdidReadCallbacks = cachedAdidReadCallbacks;
        attribioConfig.cachedAdidReadTimeoutCallbacks = cachedAdidReadTimeoutCallbacks;
        attribioConfig.cachedAttributionReadCallbacks = cachedAttributionReadCallbacks;
        attribioConfig.cachedAttributionReadTimeoutCallbacks = cachedAttributionReadTimeoutCallbacks;
        attribioConfig.cachedThirdPartySharingTimeoutCallbacks = cachedThirdPartySharingTimeoutCallbacks;

        activityHandler = AttribioFactory.getActivityHandler(attribioConfig);
        setSendingReferrersAsNotSent(attribioConfig.context);
    }

    /**
     * Called to track a page view that isn't an Activity (e.g. a Fragment or Compose screen).
     * Activity page views are tracked automatically.
     *
     * @param pageName name of the viewed page
     */
    public void trackPageView(final String pageName) {
        if (!checkActivityHandler("trackPageView")) {
            return;
        }
        activityHandler.trackPageView(pageName);
    }

    /**
     * Called to track a custom event, e.g. a purchase or a sign up.
     *
     * @param eventId id of the custom event
     */
    public void trackCustomEvent(final String eventId) {
        if (!checkActivityHandler("trackCustomEvent")) {
            return;
        }
        activityHandler.trackCustomEvent(eventId);
    }

    /**
     * Called to track an analytics event with its fields. Like a custom event it is a tag made in the panel, but it is
     * never attributed to a tracking link or used for audiences.
     *
     * @param tagId  id of the event's tag in the panel
     * @param fields the event's fields, e.g. "package" to "cab.snapp"; may be null
     */
    public void trackAnalyticsEvent(final String tagId, final Map<String, String> fields) {
        if (!checkActivityHandler("trackAnalyticsEvent")) {
            return;
        }
        activityHandler.trackAnalyticsEvent(tagId, fields);
    }

    /**
     * Called upon each Activity's onResume() method call.
     */
    public void onResume() {
        if (!checkActivityHandler("onResume")) {
            return;
        }
        activityHandler.onResume();
    }

    /**
     * Called upon each Activity's onPause() method call.
     */
    public void onPause() {
        if (!checkActivityHandler("onPause")) {
            return;
        }
        activityHandler.onPause();
    }

    /**
     * Called to enable SDK.
     *
     */
    public void enable() {
        this.startEnabled = true;
        if (checkActivityHandler(true, "enabled mode", "disabled mode")) {
            activityHandler.setEnabled(true);
        }
    }
    /**
     * Called to disable SDK.
     *
     */
    public void disable() {
        this.startEnabled = false;
        if (checkActivityHandler(false, "enabled mode", "disabled mode")) {
            activityHandler.setEnabled(false);
        }
    }

    /**
     * Get information if SDK is enabled or not.
     *
     * @param context Application context
     * @param isEnabledListener Callback to get triggered once information is obtained
     */
    public void isEnabled(final Context context, final OnIsEnabledListener isEnabledListener) {
        if (!checkActivityHandler("isEnabled")) {
            new AsyncTaskExecutor<Context,Boolean>(){
                @Override
                protected Boolean doInBackground(Context... contexts) {
                    return Util.isEnabledFromActivityStateFile(contexts[0]);
                }

                @Override
                protected void onPostExecute(Boolean isEnabled) {
                    isEnabledListener.onIsEnabledRead(isEnabled);
                }
            }.execute(context);
            return;
        }
        activityHandler.isEnabled(isEnabledListener);
    }

    /**
     * Called to process deeplink.
     *
     * @param attribioDeeplink     Deeplink object to process
     * @param context Application context
     */
    public void processDeeplink(final AttribioDeeplink attribioDeeplink, final Context context) {
        // Check for deeplink validity. If invalid, return.
        if (attribioDeeplink == null || !attribioDeeplink.isValid()) {
            AttribioFactory.getLogger().warn(
                    "Skipping deeplink processing (null or empty)");
            return;
        }

        cacheDeeplink(attribioDeeplink.url, context);

        long clickTime = System.currentTimeMillis();
        if (!checkActivityHandler("processDeeplink", true)) {
            saveDeeplink(attribioDeeplink, clickTime, context);
            return;
        }

        activityHandler.processDeeplink(attribioDeeplink, clickTime);
    }

    /**
     * Process the deeplink that has opened an app and potentially get a resolved link.
     *
     * @param attribioDeeplink      Deeplink object to process
     * @param callback Callback where either resolved or echoed deeplink will be sent.
     * @param context  Application context
     */
    public void processAndResolveDeeplink(AttribioDeeplink attribioDeeplink, Context context, OnDeeplinkResolvedListener callback) {
        // Check for deeplink validity. If invalid, return.
        if (attribioDeeplink == null || !attribioDeeplink.isValid()) {
            AttribioFactory.getLogger().warn(
                    "Skipping deeplink processing (null or empty)");
            return;
        }

        // if resolution result is not wanted, fallback to default method
        if (callback == null) {
            processDeeplink(attribioDeeplink, context);
            return;
        }

        cacheDeeplink(attribioDeeplink.url, context);

        // if deeplink processing is triggered prior to SDK being initialized
        long clickTime = System.currentTimeMillis();
        if (!checkActivityHandler("processAndResolveDeeplink", true)) {
            saveDeeplink(attribioDeeplink, clickTime, context);
            this.cachedDeeplinkResolutionCallback = callback;
            return;
        }

        // if deeplink processing was triggered with SDK being initialized
        activityHandler.processAndResolveDeeplink(attribioDeeplink, clickTime, callback);
    }

    /**
     * Called to set SDK to offline or online mode.
     *
     */
    public void switchToOfflineMode() {
        if (!checkActivityHandler(true, "offline mode", "online mode")) {
            this.startOffline = true;
        } else {
            activityHandler.setOfflineMode(true);
        }
    }

    /**
     * Called to set SDK to online or online mode.
     *
     */
    public void switchBackToOnlineMode() {
        if (!checkActivityHandler(false, "offline mode", "online mode")) {
            this.startOffline = false;
        } else {
            activityHandler.setOfflineMode(false);
        }
    }

    /**
     * Called to teardown SDK state.
     * Used only for Attribio tests, shouldn't be used in client apps.
     */
    public void teardown() {
        if (!checkActivityHandler("teardown")) {
            return;
        }
        activityHandler.teardown();
        activityHandler = null;
    }

    /**
     * Called to forget the user in accordance with GDPR law.
     *
     * @param context Application context
     */
    public void gdprForgetMe(final Context context) {
        saveGdprForgetMe(context);
        if (checkActivityHandler("gdpr", true)) {
            if (activityHandler.isEnabled()) {
                activityHandler.gdprForgetMe();
            }
        }
    }

    /**
     * Called to get value of unique Attribio device identifier.
     *
     * @param onAdidReadListener Callback to get triggered once identifier is obtained.
     */
    public void getAdid(OnAdidReadListener onAdidReadListener) {
        if (!checkActivityHandler("getAdid")) {
            cachedAdidReadCallbacks.add(onAdidReadListener);
            return;
        }
        activityHandler.getAdid(onAdidReadListener);
    }

    /**
     * Called to get value of unique Attribio device identifier.
     *
     * @param context Application context
     * @param timeoutInMilliSec  Timeout in milliseconds.
     * @param onAdidReadListener Callback to get triggered once identifier is obtained.
     */
    public void getAdidWithTimeout(Context context, long timeoutInMilliSec, OnAdidReadListener onAdidReadListener) {
        if (!checkActivityHandler("getAdidWithTimeout")) {
            ThreadExecutor executor = new SingleThreadCachedScheduler("getAdidWithTimeout");
            executor.submit(new Runnable() {
                @Override
                public void run() {
                    String adid = Util.getAdidFromActivityStateFile(context);
                    if (adid != null) {
                        new Handler(context.getMainLooper()).post(new Runnable() {
                            @Override
                            public void run() {
                                onAdidReadListener.onAdidRead(adid);
                            }
                        });
                        return;
                    }

                    // adid not found locally
                    ActivityHandler.queueGetAdidWithTimeout(timeoutInMilliSec, onAdidReadListener, cachedAdidReadTimeoutCallbacks, context);
                }
            });
            return;
        }
        activityHandler.getAdidWithTimeout(timeoutInMilliSec, onAdidReadListener);
    }

    /**
     * Called to get user's current attribution value.
     *
     * @param attributionReadListener Callback to get triggered once attribution is obtained.
     */
    public void getAttribution(OnAttributionReadListener attributionReadListener) {
        if (!checkActivityHandler("getAttribution")) {
            cachedAttributionReadCallbacks.add(attributionReadListener);
            return;
        }
        activityHandler.getAttribution(attributionReadListener);
    }

    /**
     * Called to get user's current attribution value.
     *
     * @param context Application context
     * @param timeoutInMilliSec       Timeout in milliseconds.
     * @param attributionReadListener Callback to get triggered once attribution is obtained.
     */
    public void getAttributionWithTimeout(Context context, long timeoutInMilliSec, OnAttributionReadListener attributionReadListener) {
        if (!checkActivityHandler("getAttributionWithTimeout")) {
            ThreadExecutor executor = new SingleThreadCachedScheduler("getAttributionWithTimeout");
            executor.submit(new Runnable() {
                @Override
                public void run() {
                    AttribioAttribution attribioAttribution = Util.getAttributionFromAttributionFile(context);
                    if (attribioAttribution != null) {
                        new Handler(context.getMainLooper()).post(new Runnable() {
                            @Override
                            public void run() {
                                attributionReadListener.onAttributionRead(attribioAttribution);
                            }
                        });
                    } else {
                        // attribution not found locally
                        ActivityHandler.queueGetAttributionWithTimeout(timeoutInMilliSec, attributionReadListener, cachedAttributionReadTimeoutCallbacks, context);
                    }
                }
            });
            return;
        }
        activityHandler.getAttributionWithTimeout(timeoutInMilliSec, attributionReadListener);
    }

    /**
     * Called to get user's current third party sharing settings.
     *
     * @param context                                 Application context
     * @param timeoutInMilliSec                       Timeout in milliseconds. If third party sharing settings
     *                                                are not available within this time, the callback will return null.
     * @param listener Callback to get triggered once third party sharing settings are obtained
     */
    public void getThirdPartySharingSettingsWithTimeout(Context context, long timeoutInMilliSec, OnThirdPartySharingSettingsReadListener listener) {
        if (!checkActivityHandler("getThirdPartySharingSettings")) {
            ThreadExecutor executor = new SingleThreadCachedScheduler("getThirdPartySharingSettings");
            executor.submit(new Runnable() {
                @Override
                public void run() {
                    AttribioThirdPartySharingResult attribioThirdPartySharingResult = SharedPreferencesManager.getDefaultInstance(context).getThirdPartySharingResult();
                    if (attribioThirdPartySharingResult != null) {
                        new Handler(context.getMainLooper()).post(new Runnable() {
                            @Override
                            public void run() {
                                listener.onThirdPartySharingSettingsRead(attribioThirdPartySharingResult);
                            }
                        });
                    } else {
                        // third party sharing settings not found locally
                        ActivityHandler.queueGetThirdPartySharingSettingsWithTimeout(timeoutInMilliSec, listener, cachedThirdPartySharingTimeoutCallbacks, context);
                    }
                }
            });
            return;
        }
        activityHandler.getThirdPartySharingSettingsWithTimeout(timeoutInMilliSec, listener);
    }

    /**
     * Called to get native SDK version string.
     *
     * @param onSdkVersionReadListener Callback to get triggered once SDK version is obtained.
     */
    public void getSdkVersion(final OnSdkVersionReadListener onSdkVersionReadListener) {
        new AsyncTaskExecutor<Void, String>() {
            @Override
            protected String doInBackground(Void... voids) {
                return Util.getSdkVersion();
            }

            @Override
            protected void onPostExecute(String sdkVersion) {
                onSdkVersionReadListener.onSdkVersionRead(sdkVersion);
            }
        }.execute();
    }

    /**
     * Called to get Google Install Referrer.
     *
     * @param context Application context
     * @param onGooglePlayInstallReferrerReadListener Callback to obtain install referrer.
     */
    public void getGooglePlayInstallReferrer(final Context context, final OnGooglePlayInstallReferrerReadListener onGooglePlayInstallReferrerReadListener) {
        InstallReferrer installReferrer = new InstallReferrer(context, new InstallReferrerReadListener() {
            @Override
            public void onInstallReferrerRead(ReferrerDetails referrerDetails, String referrerApi) {
                onGooglePlayInstallReferrerReadListener.onInstallReferrerRead(new GooglePlayInstallReferrerDetails(referrerDetails));
            }

            @Override
            public void onFail(String message) {
                onGooglePlayInstallReferrerReadListener.onFail(message);
            }
        });
        installReferrer.startConnection();
    }


    /**
     * Called to get value of Amazon Advertising Identifier.
     *
     * @param context                  Application context
     * @param onAmazonAdIdReadListener Callback to get triggered once identifier is obtained
     */
    public void getAmazonAdId(final Context context, final OnAmazonAdIdReadListener onAmazonAdIdReadListener) {
        DeviceInfo.getFireAdvertisingIdBypassConditions(context.getContentResolver(),onAmazonAdIdReadListener);
    }

    public void endFirstSessionDelay() {
        if (!checkActivityHandler("endFirstSessionDelay")) {
            return;
        }

        activityHandler.endFirstSessionDelay();
    }

    public void enableCoppaComplianceInDelay() {
        if (!checkActivityHandler("enableCoppaComplianceInDelay")) {
            return;
        }

        activityHandler.setCoppaComplianceInDelay(true);
    }

    public void disableCoppaComplianceInDelay() {
        if (!checkActivityHandler("disableCoppaComplianceInDelay")) {
            return;
        }

        activityHandler.setCoppaComplianceInDelay(false);
    }

    public void enablePlayStoreKidsComplianceInDelay() {
        if (!checkActivityHandler("enablePlayStoreKidsComplianceInDelay")) {
            return;
        }

        activityHandler.setPlayStoreKidsComplianceInDelay(true);
    }

    public void disablePlayStoreKidsComplianceInDelay() {
        if (!checkActivityHandler("disablePlayStoreKidsComplianceInDelay")) {
            return;
        }

        activityHandler.setPlayStoreKidsComplianceInDelay(false);
    }

    public void setExternalDeviceIdInDelay(final String externalDeviceId) {
        if (!checkActivityHandler("setExternalDeviceIdInDelay")) {
            return;
        }

        activityHandler.setExternalDeviceIdInDelay(externalDeviceId);
    }

    /**
     * Called to get last opened deeplink.
     *
     * @param context Application context
     * @param onLastDeeplinkReadListener Callback to obtain last opened deeplink.
     */
    public void getLastDeeplink(final Context context, final OnLastDeeplinkReadListener onLastDeeplinkReadListener) {
        new AsyncTaskExecutor<Void, Uri>() {
            @Override
            protected Uri doInBackground(Void... voids) {
                String cachedDeeplink = getCachedDeeplink(context);
                try {
                    return Uri.parse(cachedDeeplink);
                } catch (Exception e) {
                    return null;
                }
            }

            @Override
            protected void onPostExecute(Uri deeplink) {
                onLastDeeplinkReadListener.onLastDeeplinkRead(deeplink);
            }
        }.execute();
    }

    /**
     * Check if ActivityHandler instance is set or not.
     *
     * @return boolean indicating whether ActivityHandler instance is set or not
     */
    private boolean checkActivityHandler(final String action) {
        return checkActivityHandler(action, false);
    }

    /**
     * Check if ActivityHandler instance is set or not.
     *
     * @param status       Is SDK enabled or not
     * @param trueMessage  Log message to display in case SDK is enabled
     * @param falseMessage Log message to display in case SDK is disabled
     * @return boolean indicating whether ActivityHandler instance is set or not
     */
    private boolean checkActivityHandler(final boolean status, final String trueMessage, final String falseMessage) {
        if (status) {
            return checkActivityHandler(trueMessage, true);
        } else {
            return checkActivityHandler(falseMessage, true);
        }
    }

    /**
     * Check if ActivityHandler instance is set or not.
     *
     * @param action Log message to indicate action that was asked to perform when SDK was disabled
     * @return boolean indicating whether ActivityHandler instance is set or not
     */
    private boolean checkActivityHandler(final String action, final boolean actionSaved) {
        if (activityHandler != null) {
            return true;
        }

        if (action == null) {
            AttribioFactory.getLogger().error("Attribio not initialized correctly");
            return false;
        }

        if (actionSaved) {
            AttribioFactory.getLogger().warn(
                    "Attribio not initialized, but %s saved for launch",
                    action);
        } else {
            AttribioFactory.getLogger().warn(
                    "Attribio not initialized, can't perform %s",
                    action);
        }
        return false;
    }

    /**
     * Save GDPR forget me choice to shared preferences.
     *
     * @param context Application context
     */
    private void saveGdprForgetMe(final Context context) {
        SharedPreferencesManager.getDefaultInstance(context).setGdprForgetMe();
    }

    /**
     * Save deeplink to shared preferences.
     *
     * @param deeplink  Deeplink Uri object
     * @param clickTime Time when processDeeplink(Uri, Context) method was called
     * @param context   Application context
     */
    private void saveDeeplink(final AttribioDeeplink deeplink, final long clickTime, final Context context) {
        SharedPreferencesManager.getDefaultInstance(context).saveDeeplink(deeplink, clickTime);
    }

    /**
     * Cache deeplink to shared preferences.
     *
     * @param deeplink  Deeplink Uri object
     * @param context   Application context
     */
    private void cacheDeeplink(final Uri deeplink, final Context context) {
        SharedPreferencesManager.getDefaultInstance(context).cacheDeeplink(deeplink);
    }

    /**
     * Get cached deeplink from shared preferences.
     *
     * @param context   Application context
     */
    private String getCachedDeeplink(final Context context) {
        return SharedPreferencesManager.getDefaultInstance(context).getCachedDeeplink();
    }

    /**
     * Flag stored referrers as still not sent.
     *
     * @param context Application context
     */
    private void setSendingReferrersAsNotSent(final Context context) {
        ThreadExecutor executor = new SingleThreadCachedScheduler("AttribioInstance");
        executor.submit(() ->  SharedPreferencesManager.getDefaultInstance(context).setSendingReferrersAsNotSent());
    }

    /**
     * Check if AttribioInstance enable flag is set or not.
     *
     * @return boolean indicating whether AttribioInstance is enabled or not
     */
    private boolean isInstanceEnabled() {
        return this.startEnabled == null || this.startEnabled;
    }

    /**
     * Used for testing purposes only. Do NOT use this method.
     *
     * @param testOptions Attribio integration tests options
     */
    public void setTestOptions(AttribioTestOptions testOptions) {
        if (testOptions.basePath != null) {
            this.basePath = testOptions.basePath;
        }
        if (testOptions.gdprPath != null) {
            this.gdprPath = testOptions.gdprPath;
        }
        if (testOptions.subscriptionPath != null) {
            this.subscriptionPath = testOptions.subscriptionPath;
        }
        if (testOptions.purchaseVerificationPath != null) {
            this.purchaseVerificationPath = testOptions.purchaseVerificationPath;
        }
        if (testOptions.baseUrl != null) {
            AttribioFactory.setBaseUrl(testOptions.baseUrl);
        }
        if (testOptions.gdprUrl != null) {
            AttribioFactory.setGdprUrl(testOptions.gdprUrl);
        }
        if (testOptions.subscriptionUrl != null) {
            AttribioFactory.setSubscriptionUrl(testOptions.subscriptionUrl);
        }
        if (testOptions.purchaseVerificationUrl != null) {
            AttribioFactory.setPurchaseVerificationUrl(testOptions.purchaseVerificationUrl);
        }
        if (testOptions.timerIntervalInMilliseconds != null) {
            AttribioFactory.setTimerInterval(testOptions.timerIntervalInMilliseconds);
        }
        if (testOptions.timerStartInMilliseconds != null) {
            AttribioFactory.setTimerStart(testOptions.timerIntervalInMilliseconds);
        }
        if (testOptions.sessionIntervalInMilliseconds != null) {
            AttribioFactory.setSessionInterval(testOptions.sessionIntervalInMilliseconds);
        }
        if (testOptions.subsessionIntervalInMilliseconds != null) {
            AttribioFactory.setSubsessionInterval(testOptions.subsessionIntervalInMilliseconds);
        }
        if (testOptions.tryInstallReferrer != null) {
            AttribioFactory.setTryInstallReferrer(testOptions.tryInstallReferrer);
        }
        if (testOptions.noBackoffWait != null) {
            AttribioFactory.setPackageHandlerBackoffStrategy(BackoffStrategy.NO_WAIT);
            AttribioFactory.setSdkClickBackoffStrategy(BackoffStrategy.NO_WAIT);
        }
        if (testOptions.ignoreSystemLifecycleBootstrap != null) {
            AttribioFactory.setIgnoreSystemLifecycleBootstrap(
              testOptions.ignoreSystemLifecycleBootstrap.booleanValue());
        }
        if (testOptions.allowUrlStrategyFallback != null) {
            AttribioFactory.setAllowUrlStrategyFallback(
                    testOptions.allowUrlStrategyFallback.booleanValue());
        }
    }
}

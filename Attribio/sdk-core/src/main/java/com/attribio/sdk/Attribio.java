package com.attribio.sdk;

import android.content.Context;
import android.net.Uri;

import java.util.Map;

/**
 * The main interface to Attribio.
 * Use the methods of this class to tell Attribio about the usage of your app.
 * See the README for details.
 */
public class Attribio {
    /**
     * Singleton Attribio SDK instance.
     */
    private static AttribioInstance defaultInstance;

    /**
     * Private constructor.
     */
    private Attribio() {
    }

    /**
     * Method used to obtain Attribio SDK singleton instance.
     *
     * @return Attribio SDK singleton instance.
     */
    public static synchronized AttribioInstance getDefaultInstance() {
        @SuppressWarnings("unused")
        String VERSION = "!SDK-VERSION-STRING!:com.attribio.sdk:attribio-android:5.7.0";

        if (defaultInstance == null) {
            defaultInstance = new AttribioInstance();
        }
        return defaultInstance;
    }

    /**
     * Called upon SDK initialisation.
     *
     * @param attribioConfig AttribioConfig object used for SDK initialisation
     */
    public static void initSdk(AttribioConfig attribioConfig) {
        AttribioInstance attribioInstance = Attribio.getDefaultInstance();
        attribioInstance.initSdk(attribioConfig);
    }

    /**
     * Called to track a page view that isn't an Activity (e.g. a Fragment or Compose screen).
     * Activity page views are tracked automatically.
     *
     * @param pageName name of the viewed page
     */
    public static void trackPageView(String pageName) {
        AttribioInstance attribioInstance = Attribio.getDefaultInstance();
        attribioInstance.trackPageView(pageName);
    }

    /**
     * Called to track a custom event, e.g. a purchase or a sign up.
     *
     * @param eventId id of the custom event
     */
    public static void trackCustomEvent(String eventId) {
        AttribioInstance attribioInstance = Attribio.getDefaultInstance();
        attribioInstance.trackCustomEvent(eventId);
    }

    /**
     * Called to track an analytics event with its fields. Like a custom event it is a tag made in the panel, but it is
     * never attributed to a tracking link or used for audiences.
     *
     * @param tagId  id of the event's tag in the panel
     * @param fields the event's fields, e.g. "package" to "cab.snapp"; may be null
     */
    public static void trackAnalyticsEvent(String tagId, Map<String, String> fields) {
        AttribioInstance attribioInstance = Attribio.getDefaultInstance();
        attribioInstance.trackAnalyticsEvent(tagId, fields);
    }

    /**
     * Called upon each Activity's onResume() method call.
     */
    public static void onResume() {
        AttribioInstance attribioInstance = Attribio.getDefaultInstance();
        attribioInstance.onResume();
    }

    /**
     * Called upon each Activity's onPause() method call.
     */
    public static void onPause() {
        AttribioInstance attribioInstance = Attribio.getDefaultInstance();
        attribioInstance.onPause();
    }

    /**
     * Called to enable SDK.
     *
     */
    public static void enable() {
        AttribioInstance attribioInstance = Attribio.getDefaultInstance();
        attribioInstance.enable();
    }
    /**
     * Called to disable SDK.
     *
     */
    public static void disable() {
        AttribioInstance attribioInstance = Attribio.getDefaultInstance();
        attribioInstance.disable();
    }

    /**
     * Get information if SDK is enabled or not.
     *
     * @param context Application context
     * @param isEnabledListener Callback to get triggered once information is obtained
     */
    public static void isEnabled(final Context context, final OnIsEnabledListener isEnabledListener) {
        if (context == null) {
            AttribioFactory.getLogger().error("null context");
            return;
        }
        if (isEnabledListener == null) {
            AttribioFactory.getLogger().error("Callback for getting isEnabled can't be null");
            return;
        }

        AttribioInstance attribioInstance = Attribio.getDefaultInstance();
        attribioInstance.isEnabled(extractApplicationContext(context), isEnabledListener);
    }

    /**
     * Get information if the payload originates from Attribio.
     *
     * @return boolean indicating whether payload originates from Attribio or not.
     */
    public static boolean isAttribioUninstallDetectionPayload(Map<String, String> payload) {
        return Util.isAttribioUninstallDetectionPayload(payload);
    }

    /**
     * Called to process deeplink.
     *
     * @param attribioDeeplink Deeplink object to process
     * @param context Application context
     */
    public static void processDeeplink(AttribioDeeplink attribioDeeplink, Context context) {
        AttribioInstance attribioInstance = Attribio.getDefaultInstance();
        attribioInstance.processDeeplink(attribioDeeplink, extractApplicationContext(context));
    }

    /**
     * Process the deeplink that has opened an app and potentially get a resolved link.
     *
     * @param attribioDeeplink Deeplink object to process
     * @param callback  Callback where either resolved or echoed deeplink will be sent.
     * @param context Application context
     */
    public static void processAndResolveDeeplink(AttribioDeeplink attribioDeeplink, Context context, OnDeeplinkResolvedListener callback) {
        AttribioInstance attribioInstance = Attribio.getDefaultInstance();
        attribioInstance.processAndResolveDeeplink(attribioDeeplink, extractApplicationContext(context), callback);
    }

    /**
     * Called to set SDK to offline mode.
     *
     */
    public static void switchToOfflineMode() {
        AttribioInstance attribioInstance = Attribio.getDefaultInstance();
        attribioInstance.switchToOfflineMode();
    }
    /**
     * Called to set SDK to online mode.
     *
     */
    public static void switchBackToOnlineMode() {
        AttribioInstance attribioInstance = Attribio.getDefaultInstance();
        attribioInstance.switchBackToOnlineMode();
    }

    /**
     * Called to forget the user in accordance with GDPR law.
     *
     * @param context Application context
     */
    public static void gdprForgetMe(final Context context) {
        AttribioInstance attribioInstance = Attribio.getDefaultInstance();
        attribioInstance.gdprForgetMe(extractApplicationContext(context));
    }

    /**
     * Called to get value of Google Play Advertising Identifier.
     *
     * @param context                  Application context
     * @param onGoogleAdIdReadListener Callback to get triggered once identifier is obtained
     */
    public static void getGoogleAdId(final Context context,final OnGoogleAdIdReadListener onGoogleAdIdReadListener) {
        if (onGoogleAdIdReadListener == null) {
            AttribioFactory.getLogger().error("onGoogleAdIdReadListener cannot be null");
            return;
        }
        if (context == null) {
            AttribioFactory.getLogger().error("getGoogleAdId: null context");
            return;
        }
        Util.getGoogleAdId(context.getApplicationContext(), onGoogleAdIdReadListener);
    }

    /**
     * Adds the device's advertising ids as the `yektanet_gaid` and `yektanet_oaid` query params the Attribio web SDK
     * reads, e.g. to the launch url of a Trusted Web Activity, whose pages the web SDK tracks.
     *
     * Safe to call on the main thread. The ids are read on background threads and cached, so only the first launch
     * waits, for at most {@code timeoutMs}; the OAID is waited for only when there is no Google advertising id. The
     * OAID needs the sdk-plugin-oaid plugin and {@code AttribioOaid.readOaid}.
     *
     * @param context   Application context
     * @param builder   Builder of the url the ids are added to
     * @param timeoutMs How long to wait for ids that are not cached yet
     */
    public static void appendAdvertisingIds(final Context context, final Uri.Builder builder, long timeoutMs) {
        if (context == null || builder == null) {
            AttribioFactory.getLogger().error("appendAdvertisingIds: null context or builder");
            return;
        }
        WebAdvertisingIds.instance.startRead(context.getApplicationContext());
        WebAdvertisingIds.instance.waitForIds(timeoutMs);
        WebAdvertisingIds.instance.appendTo(builder);
    }

    /**
     * Called to get value of Amazon Advertising Identifier.
     *
     * @param context                  Application context
     * @param onAmazonAdIdReadListener Callback to get triggered once identifier is obtained
     */
    public static void getAmazonAdId(final Context context,final OnAmazonAdIdReadListener onAmazonAdIdReadListener) {
        if (onAmazonAdIdReadListener == null) {
            AttribioFactory.getLogger().error("onAmazonAdIdReadListener cannot be null");
            return;
        }
        Context appContext = extractApplicationContext(context);

        if (appContext == null) {
            AttribioFactory.getLogger().error("getAmazonAdId: null context");
            return;
        }
        AttribioInstance attribioInstance = Attribio.getDefaultInstance();
        attribioInstance.getAmazonAdId(appContext, onAmazonAdIdReadListener);
    }

    /**
     * Called to get value of unique Attribio device identifier.
     *
     * @param onAdidReadListener Callback to get triggered once identifier is obtained.
     */
    public static void getAdid(final OnAdidReadListener onAdidReadListener) {
        if (onAdidReadListener == null) {
            AttribioFactory.getLogger().error("Callback for getting adid can't be null");
            return;
        }
        AttribioInstance attribioInstance = Attribio.getDefaultInstance();
        attribioInstance.getAdid(onAdidReadListener);
    }

    /**
     * Called to get value of unique Attribio device identifier with a timeout
     *
     * @param context            Application context
     * @param timeoutInMilliSec  Timeout in milliseconds. If adid is not available within this time,
     *                           the callback will return null adid.
     * @param onAdidReadListener Callback to get triggered once identifier is obtained.
     */
    public static void getAdidWithTimeout(final Context context, final long timeoutInMilliSec,
                                          final OnAdidReadListener onAdidReadListener) {
        if (context == null) {
            AttribioFactory.getLogger().error("Context for getting adid can't be null");
            return;
        }
        if (timeoutInMilliSec < 0) {
            AttribioFactory.getLogger().error("Timeout value for getting adid can't be negative");
            return;
        }
        if (onAdidReadListener == null) {
            AttribioFactory.getLogger().error("Callback for getting adid can't be null");
            return;
        }

        AttribioInstance attribioInstance = Attribio.getDefaultInstance();
        attribioInstance.getAdidWithTimeout(extractApplicationContext(context), timeoutInMilliSec, onAdidReadListener);
    }

    /**
     * Called to get user's current attribution value.
     *
     *  @param attributionReadListener Callback to get triggered once attribution is obtained
     */
    public static void getAttribution(final OnAttributionReadListener attributionReadListener) {
        if (attributionReadListener == null) {
            AttribioFactory.getLogger().error("Callback for getting attribution can't be null");
            return;
        }
        AttribioInstance attribioInstance = Attribio.getDefaultInstance();
        attribioInstance.getAttribution(attributionReadListener);
    }

    /**
     * Called to get user's current attribution value.
     *
     * @param context                 Application context
     * @param timeoutInMilliSec       Timeout in milliseconds. If attribution is not available within this time,
     *                                the callback will return null attribution.
     * @param attributionReadListener Callback to get triggered once attribution is obtained
     */
    public static void getAttributionWithTimeout(final Context context, final long timeoutInMilliSec,
                                                 final OnAttributionReadListener attributionReadListener) {
        if (context == null) {
            AttribioFactory.getLogger().error("Context for getting attribution can't be null");
            return;
        }
        if (timeoutInMilliSec < 0) {
            AttribioFactory.getLogger().error("Timeout value for getting attribution can't be negative");
            return;
        }
        if (attributionReadListener == null) {
            AttribioFactory.getLogger().error("Callback for getting attribution can't be null");
            return;
        }

        AttribioInstance attribioInstance = Attribio.getDefaultInstance();
        attribioInstance.getAttributionWithTimeout(extractApplicationContext(context), timeoutInMilliSec, attributionReadListener);
    }

    /**
     * Called to get user's current third party sharing settings.
     *
     * @param context                                 Application context
     * @param timeoutInMilliSec                       Timeout in milliseconds. If third party sharing settings
     *                                                are not available within this time, the callback will return null.
     * @param listener Callback to get triggered once third party sharing settings are obtained
     */
    public static void getThirdPartySharingSettingsWithTimeout(final Context context, final long timeoutInMilliSec,
                                                               final OnThirdPartySharingSettingsReadListener listener) {
        if (listener == null) {
            AttribioFactory.getLogger().error("Callback for getting third party sharing settings can't be null");
            return;
        }
        if (context == null) {
            AttribioFactory.getLogger().error("Context for getting third party sharing settings can't be null");
            listener.onThirdPartySharingSettingsRead(null);
            return;
        }
        if (timeoutInMilliSec < 0) {
            AttribioFactory.getLogger().error("Timeout value for getting third party sharing settings can't be negative");
            listener.onThirdPartySharingSettingsRead(null);
            return;
        }
        AttribioInstance attribioInstance = Attribio.getDefaultInstance();
        attribioInstance.getThirdPartySharingSettingsWithTimeout(extractApplicationContext(context), timeoutInMilliSec, listener);
    }

    /**
     * Called to get Google Install Referrer.
     *
     * @param context Application context
     * @param onGooglePlayInstallReferrerReadListener Callback to obtain install referrer.
     */
    public static void getGooglePlayInstallReferrer(final Context context, final OnGooglePlayInstallReferrerReadListener onGooglePlayInstallReferrerReadListener) {
        if (onGooglePlayInstallReferrerReadListener == null) {
            AttribioFactory.getLogger().error("onGooglePlayInstallReferrerReadListener cannot be null");
            return;
        }
        if (context == null) {
            AttribioFactory.getLogger().error("null context");
            return;
        }
        AttribioInstance attribioInstance = Attribio.getDefaultInstance();
        attribioInstance.getGooglePlayInstallReferrer(context ,onGooglePlayInstallReferrerReadListener);
    }

    /**
     * Called to get last opened deeplink.
     *
     * @param context Application context
     * @param onLastDeeplinkReadListener Callback to obtain last opened deeplink.
     */
    public static void getLastDeeplink(final Context context, final OnLastDeeplinkReadListener onLastDeeplinkReadListener) {
        if (onLastDeeplinkReadListener == null) {
            AttribioFactory.getLogger().error("onLastDeeplinkReadListener cannot be null");
            return;
        }
        if (context == null) {
            AttribioFactory.getLogger().error("null context");
            return;
        }
        AttribioInstance attribioInstance = Attribio.getDefaultInstance();
        attribioInstance.getLastDeeplink(context, onLastDeeplinkReadListener);
    }

    /**
     * Called to get native SDK version string.
     *
     * @param onSdkVersionReadListener Callback to get triggered once SDK version is obtained
     */
    public static void getSdkVersion(final OnSdkVersionReadListener onSdkVersionReadListener) {
        if (onSdkVersionReadListener == null) {
            AttribioFactory.getLogger().error("onSdkVersionReadListener cannot be null");
            return;
        }
        AttribioInstance attribioInstance = Attribio.getDefaultInstance();
        attribioInstance.getSdkVersion(onSdkVersionReadListener);
    }

    /**
     * Called to end the delay for first session to be sent to Attribio.
     *
     */
    public static void endFirstSessionDelay() {
        Attribio.getDefaultInstance().endFirstSessionDelay();
    }

    /**
     * Called to enable COPPA (Children's Online Privacy Protection Act) compliance
     * for the application when is in first session delay.
     *
     */
    public static void enableCoppaComplianceInDelay() {
        Attribio.getDefaultInstance().enableCoppaComplianceInDelay();
    }

    /**
     * Called to disable COPPA (Children's Online Privacy Protection Act) compliance
     * for the application when is in first session delay.
     *
     */
    public static void disableCoppaComplianceInDelay() {
        Attribio.getDefaultInstance().disableCoppaComplianceInDelay();
    }

    /**
     * Called to enable Play Store Kids App compliance for the application
     * when is in first session delay.
     *
     */
    public static void enablePlayStoreKidsComplianceInDelay() {
        Attribio.getDefaultInstance().enablePlayStoreKidsComplianceInDelay();
    }

    /**
     * Called to disable Play Store Kids App compliance for the application
     * when is in first session delay.
     *
     */
    public static void disablePlayStoreKidsComplianceInDelay() {
        Attribio.getDefaultInstance().disablePlayStoreKidsComplianceInDelay();
    }

    /**
     * Called to set a custom defined unique device ID (optional) when is in first session delay.
     * Note: Make sure to have a UNIQUE external ID for each user / device.
     *
     * @param externalDeviceId   External device ID
     */
    public static void setExternalDeviceIdInDelay(final String externalDeviceId) {
        Attribio.getDefaultInstance().setExternalDeviceIdInDelay(externalDeviceId);
    }

    /**
     * Used for testing purposes only. Do NOT use this method.
     *
     * @param testOptions Attribio integration tests options
     */
    public static void setTestOptions(AttribioTestOptions testOptions) {
        if (testOptions.teardown != null && testOptions.teardown.booleanValue()) {
            if (defaultInstance != null) {
                defaultInstance.teardown();
            }
            defaultInstance = null;
            AttribioFactory.teardown(testOptions.context);
        }

        AttribioInstance attribioInstance = Attribio.getDefaultInstance();
        attribioInstance.setTestOptions(testOptions);
    }

    private static Context extractApplicationContext(final Context context) {
        if (context == null) {
            return null;
        }

        return context.getApplicationContext();
    }
}

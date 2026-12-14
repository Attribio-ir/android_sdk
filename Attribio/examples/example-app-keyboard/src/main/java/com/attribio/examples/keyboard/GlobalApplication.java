package com.attribio.examples.keyboard;

import android.app.Application;
import android.net.Uri;
import android.util.Log;

import com.attribio.sdk.Attribio;
import com.attribio.sdk.AttribioAttribution;
import com.attribio.sdk.AttribioConfig;
import com.attribio.sdk.AttribioEventFailure;
import com.attribio.sdk.AttribioEventSuccess;
import com.attribio.sdk.AttribioSessionFailure;
import com.attribio.sdk.AttribioSessionSuccess;
import com.attribio.sdk.LogLevel;
import com.attribio.sdk.OnAttributionChangedListener;
import com.attribio.sdk.OnDeferredDeeplinkResponseListener;
import com.attribio.sdk.OnEventTrackingFailedListener;
import com.attribio.sdk.OnEventTrackingSucceededListener;
import com.attribio.sdk.OnSessionTrackingFailedListener;
import com.attribio.sdk.OnSessionTrackingSucceededListener;

public class GlobalApplication extends Application {
    @Override
    public void onCreate() {
        super.onCreate();

        // Configure attribio SDK.
        String appId = "2fm9gkqu";
        String environment = AttribioConfig.ENVIRONMENT_SANDBOX;

        AttribioConfig config = new AttribioConfig(this, appId, environment);

        // Change the log level.
        config.setLogLevel(LogLevel.VERBOSE);

        // Set attribution delegate.
        config.setOnAttributionChangedListener(new OnAttributionChangedListener() {
            @Override
            public void onAttributionChanged(AttribioAttribution attribution) {
                Log.d("example", "Attribution callback called!");
                Log.d("example", "Attribution: " + attribution.toString());
            }
        });

        // Set event success tracking delegate.
        config.setOnEventTrackingSucceededListener(new OnEventTrackingSucceededListener() {
            @Override
            public void onEventTrackingSucceeded(AttribioEventSuccess eventSuccessResponseData) {
                Log.d("example", "Event success callback called!");
                Log.d("example", "Event success data: " + eventSuccessResponseData.toString());
            }
        });

        // Set event failure tracking delegate.
        config.setOnEventTrackingFailedListener(new OnEventTrackingFailedListener() {
            @Override
            public void onEventTrackingFailed(AttribioEventFailure eventFailureResponseData) {
                Log.d("example", "Event failure callback called!");
                Log.d("example", "Event failure data: " + eventFailureResponseData.toString());
            }
        });

        // Set session success tracking delegate.
        config.setOnSessionTrackingSucceededListener(new OnSessionTrackingSucceededListener() {
            @Override
            public void onSessionTrackingSucceeded(AttribioSessionSuccess sessionSuccessResponseData) {
                Log.d("example", "Session success callback called!");
                Log.d("example", "Session success data: " + sessionSuccessResponseData.toString());
            }
        });

        // Set session failure tracking delegate.
        config.setOnSessionTrackingFailedListener(new OnSessionTrackingFailedListener() {
            @Override
            public void onSessionTrackingFailed(AttribioSessionFailure sessionFailureResponseData) {
                Log.d("example", "Session failure callback called!");
                Log.d("example", "Session failure data: " + sessionFailureResponseData.toString());
            }
        });

        // Evaluate deferred deeplink to be launched.
        config.setOnDeferredDeeplinkResponseListener(new OnDeferredDeeplinkResponseListener() {
            @Override
            public boolean launchReceivedDeeplink(Uri deeplink) {
                Log.d("example", "Deferred deeplink callback called!");
                Log.d("example", "Deeplink URL: " + deeplink);

                return true;
            }
        });

        // Set default tracker.
        // config.setDefaultTracker("{YourDefaultTracker}");

        // Set process name.
        // config.setProcessName("com.attribio.examples");

        // Allow to send in the background.
        config.enableSendingInBackground();

        // Enable IMEI reading ONLY IF:
        // - IMEI plugin is added to your app.
        // - Your app is NOT distributed in Google Play Store.
        // AttribioImei.readImei();

        // Enable OAID reading ONLY IF:
        // - OAID plugin is added to your app.
        // - Your app is NOT distributed in Google Play Store & supports OAID.
        // AttribioOaid.readOaid();

        // Initialise the attribio SDK.
        Attribio.initSdk(config);

        // Put the SDK in offline mode.
        // Attribio.switchToOfflineMode();

        // Disable the SDK
        // Attribio.disable();

        // Send push notification token.
    }
}

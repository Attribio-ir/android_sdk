package com.attribio.examples

import android.app.Application
import android.util.Log
import com.attribio.sdk.Attribio
import com.attribio.sdk.AttribioConfig
import com.attribio.sdk.LogLevel

class GlobalApplication : Application() {
    override fun onCreate() {
        super.onCreate()

        // Configure attribio SDK.
        val appId = "2fm9gkqu"
        val environment = AttribioConfig.ENVIRONMENT_SANDBOX

        val config = AttribioConfig(this, appId, environment)

        // Change the log level.
        config.setLogLevel(LogLevel.VERBOSE)

        // Set attribution delegate.
        config.setOnAttributionChangedListener { attribution ->
            Log.d("example", "Attribution callback called!")
            Log.d("example", "Attribution: $attribution")
        }

        // Set event success tracking delegate.
        config.setOnEventTrackingSucceededListener { eventSuccessResponseData ->
            Log.d("example", "Event success callback called!")
            Log.d("example", "Event success data: $eventSuccessResponseData")
        }

        // Set event failure tracking delegate.
        config.setOnEventTrackingFailedListener { eventFailureResponseData ->
            Log.d("example", "Event failure callback called!")
            Log.d("example", "Event failure data: $eventFailureResponseData")
        }

        // Set session success tracking delegate.
        config.setOnSessionTrackingSucceededListener { sessionSuccessResponseData ->
            Log.d("example", "Session success callback called!")
            Log.d("example", "Session success data: $sessionSuccessResponseData")
        }

        // Set session failure tracking delegate.
        config.setOnSessionTrackingFailedListener { sessionFailureResponseData ->
            Log.d("example", "Session failure callback called!")
            Log.d("example", "Session failure data: $sessionFailureResponseData")
        }

        // Evaluate deferred deeplink to be launched.
        config.setOnDeferredDeeplinkResponseListener { deeplink ->
            Log.d("example", "Deferred deeplink callback called!")
            Log.d("example", "Deeplink URL: $deeplink")

            true
        }

        // Allow to send in the background.
        config.enableSendingInBackground()

        // Enable IMEI reading ONLY IF:
        // - IMEI plugin is added to your app.
        // - Your app is NOT distributed in Google Play Store.
        // AttribioImei.readImei()

        // Enable OAID reading ONLY IF:
        // - OAID plugin is added to your app.
        // - Your app is NOT distributed in Google Play Store & supports OAID.
        // AttribioOaid.readOaid()

        // Initialise the attribio SDK.
        Attribio.initSdk(config)
    }
}

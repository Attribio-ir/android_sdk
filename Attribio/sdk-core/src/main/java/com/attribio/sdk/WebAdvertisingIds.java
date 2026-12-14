package com.attribio.sdk;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;

import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Advertising ids of the device for the web pages an app opens, e.g. in a Trusted Web Activity, since the Attribio
 * web SDK cannot read them from a page.
 */
class WebAdvertisingIds {
    private static final String PREFS_NAME = "yektanet_web_advertising_ids";
    private static final String KEY_GOOGLE_AD_ID = "google_ad_id";
    private static final String KEY_OAID = "oaid";

    static final WebAdvertisingIds instance = new WebAdvertisingIds();

    final CountDownLatch googleAdIdLatch = new CountDownLatch(1);
    final CountDownLatch oaidLatch = new CountDownLatch(1);
    volatile String googleAdId;
    volatile String oaid;
    private boolean isReadStarted = false;

    /**
     * Starts reading the ids on background threads, once per process. The ids cached by the last launch are used
     * meanwhile, and replaced once read, so a reset id is picked up from the next launch.
     */
    synchronized void startRead(final Context context) {
        if (isReadStarted) {
            return;
        }
        isReadStarted = true;

        final SharedPreferences preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        googleAdId = preferences.getString(KEY_GOOGLE_AD_ID, null);
        oaid = preferences.getString(KEY_OAID, null);

        // Separate threads, since each read can block for seconds on a device without its provider.
        new Thread(new Runnable() {
            @Override
            public void run() {
                String readGoogleAdId = Util.getGoogleAdId(context);
                if (readGoogleAdId != null) {
                    googleAdId = readGoogleAdId;
                    preferences.edit().putString(KEY_GOOGLE_AD_ID, readGoogleAdId).apply();
                }
                googleAdIdLatch.countDown();
            }
        }, "attribio-web-google-ad-id").start();
        new Thread(new Runnable() {
            @Override
            public void run() {
                // Null unless the app uses sdk-plugin-oaid and called AttribioOaid.readOaid.
                Map<String, String> oaidParameters = Reflection.getOaidParameters(context, AttribioFactory.getLogger());
                String readOaid = oaidParameters != null ? oaidParameters.get("oaid") : null;
                if (readOaid != null) {
                    oaid = readOaid;
                    preferences.edit().putString(KEY_OAID, readOaid).apply();
                }
                oaidLatch.countDown();
            }
        }, "attribio-web-oaid").start();
    }

    /**
     * Waits up to {@code timeoutMs} in total for the ids that are not known yet. The OAID is only waited for when
     * there is no Google advertising id, since the web SDK sends the OAID only then.
     */
    void waitForIds(long timeoutMs) {
        long deadlineNanos = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMs);
        if (googleAdId == null) {
            await(googleAdIdLatch, deadlineNanos);
        }
        if (googleAdId == null && oaid == null) {
            await(oaidLatch, deadlineNanos);
        }
    }

    private static void await(CountDownLatch latch, long deadlineNanos) {
        try {
            latch.await(Math.max(0, deadlineNanos - System.nanoTime()), TimeUnit.NANOSECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** Adds the known ids as the `yektanet_gaid` and `yektanet_oaid` query params the web SDK reads. */
    void appendTo(Uri.Builder builder) {
        if (googleAdId != null) {
            builder.appendQueryParameter("yektanet_gaid", googleAdId);
        }
        if (oaid != null) {
            builder.appendQueryParameter("yektanet_oaid", oaid);
        }
    }
}

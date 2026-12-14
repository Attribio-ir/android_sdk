package com.attribio.sdk.network;

import android.net.Uri;

import com.attribio.sdk.ActivityKind;
import com.attribio.sdk.ActivityPackage;
import com.attribio.sdk.AttribioFactory;
import com.attribio.sdk.Constants;
import com.attribio.sdk.ILogger;
import com.attribio.sdk.ResponseData;
import com.attribio.sdk.Util;
import com.attribio.sdk.scheduler.SingleThreadCachedScheduler;
import com.attribio.sdk.scheduler.ThreadExecutor;
import com.attribio.sdk.network.UtilNetworking.IHttpsURLConnectionProvider;
import com.attribio.sdk.network.UtilNetworking.IConnectionOptions;

import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.text.ParsePosition;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;
import java.util.Map;
import java.util.UUID;

import javax.net.ssl.HttpsURLConnection;

public class ActivityPackageSender implements IActivityPackageSender {
    private String clientSdk;

    private ILogger logger;
    private ThreadExecutor executor;
    private IHttpsURLConnectionProvider httpsURLConnectionProvider;
    private IConnectionOptions connectionOptions;
    private int connectionTimeout;

    public ActivityPackageSender(final String clientSdk, final int connectionTimeout) {
        this.clientSdk = clientSdk;
        this.connectionTimeout = connectionTimeout;

        logger = AttribioFactory.getLogger();
        executor = new SingleThreadCachedScheduler("ActivityPackageSender");
        httpsURLConnectionProvider = AttribioFactory.getHttpsURLConnectionProvider();
        connectionOptions = AttribioFactory.getConnectionOptions();
    }

    @Override
    public void sendActivityPackage(final ActivityPackage activityPackage,
                                    final Map<String, String> sendingParameters,
                                    final ResponseDataCallbackSubscriber responseCallback)
    {
        executor.submit(new Runnable() {
            @Override
            public void run() {
                responseCallback.onResponseDataCallback(
                        sendActivityPackageSync(activityPackage, sendingParameters));
            }
        });
    }

    @Override
    public ResponseData sendActivityPackageSync(final ActivityPackage activityPackage,
                                                final Map<String, String> sendingParameters)
    {
        // Discard unsupported packages restored from older SDK versions.
        String analyticsEventTag = analyticsEventTag(activityPackage);
        if (analyticsEventTag == null) {
            logger.debug("Discarding unsupported event type: %s",
                    activityPackage.getActivityKind());
            ResponseData responseData =
                    ResponseData.buildResponseData(activityPackage, sendingParameters, null);
            responseData.willRetry = false;
            return responseData;
        }

        return sendAnalyticsEvent(activityPackage, sendingParameters, analyticsEventTag);
    }

    // The persistent queue retries transient failures. This lets a first-open event
    // survive temporary network loss or an app restart.
    private ResponseData sendAnalyticsEvent(final ActivityPackage activityPackage,
                                            final Map<String, String> sendingParameters,
                                            final String analyticsEventTag) {
        ResponseData responseData = ResponseData.buildResponseData(activityPackage, sendingParameters, null);

        Map<String, String> params = activityPackage.getParameters();
        Uri.Builder uriBuilder = Uri.parse(Constants.ANALYTICS_EVENT_URL).buildUpon();
        boolean diagnostic = activityPackage.getActivityKind() == ActivityKind.SDK_DIAGNOSTIC;
        appendQueryParameterIfNotEmpty(uriBuilder, "aa", "APP_EVENT");
        appendQueryParameterIfNotEmpty(uriBuilder, "aef", params.get("app_id"));
        if (!diagnostic) {
            appendQueryParameterIfNotEmpty(uriBuilder, "ba", advertisingId(params));
            appendQueryParameterIfNotEmpty(uriBuilder, "ai", sessionToken(params));
        }
        appendQueryParameterIfNotEmpty(uriBuilder, "abe", analyticsEventTag);
        if (activityPackage.getActivityKind() == ActivityKind.CUSTOM_EVENT) {
            appendQueryParameterIfNotEmpty(uriBuilder, "abf", params.get("custom_event_id"));
        } else if (activityPackage.getActivityKind() == ActivityKind.ANALYTICS_EVENT) {
            // Its own tag type, APP_ANALYTICS, keeps it from being attributed or targeted. Its fields become the
            // event's `extra_data`.
            appendQueryParameterIfNotEmpty(uriBuilder, "abf", params.get("analytics_event_tag_id"));
            appendQueryParameterIfNotEmpty(uriBuilder, "acs", params.get("analytics_event_fields"));
        } else if (!diagnostic) {
            appendQueryParameterIfNotEmpty(uriBuilder, "abj", "true");
        }
        if (!diagnostic && isFirstInSession(activityPackage)) {
            appendQueryParameterIfNotEmpty(uriBuilder, "fis", "true");
        }
        // the first app open is queued before any page view, so it is the install's first-ever event
        if ("FIRST_APP_OPEN".equals(analyticsEventTag)) {
            appendQueryParameterIfNotEmpty(uriBuilder, "ffu", "true");
        }
        appendQueryParameterIfNotEmpty(uriBuilder, "al", params.get("display_width"));
        appendQueryParameterIfNotEmpty(uriBuilder, "am", params.get("display_height"));
        appendQueryParameterIfNotEmpty(uriBuilder, "apn", params.get("package_name"));
        appendQueryParameterIfNotEmpty(uriBuilder, "apv", params.get("app_version"));
        appendQueryParameterIfNotEmpty(uriBuilder, "app", params.get("app_page"));
        String capturedClientSdk = activityPackage.getClientSdk();
        if (capturedClientSdk == null) capturedClientSdk = clientSdk;
        appendQueryParameterIfNotEmpty(uriBuilder, "skv", capturedClientSdk);
        appendQueryParameterIfNotEmpty(uriBuilder, "skt", sdkType(capturedClientSdk));
        for (String key : new String[] {"sdk_event_id", "sdk_install_id", "sdk_created_at_ms",
                "sdk_created_elapsed_ms", "sdk_identifier_source", "sdk_gaid_lookup_status",
                "sdk_initialization_kind"}) {
            appendQueryParameterIfNotEmpty(uriBuilder, key, params.get(key));
        }

        HttpsURLConnection connection = null;
        try {
            URL url = new URL(uriBuilder.build().toString());
            connection = httpsURLConnectionProvider.generateHttpsURLConnection(url);
            connectionOptions.applyConnectionOptions(connection, clientSdk, connectionTimeout);
            connection.setRequestMethod("GET");

            int responseCode = connection.getResponseCode();
            responseData.success = responseCode == HttpsURLConnection.HTTP_OK;
            responseData.willRetry = isRetryableResponse(responseCode);
            if (responseData.willRetry) {
                responseData.retryIn = retryAfterMillis(connection.getHeaderField("Retry-After"),
                        System.currentTimeMillis());
            }
            logger.debug("Analytics request completed with HTTP status %d", responseCode);
        } catch (final Throwable t) {
            // Exception messages can contain the complete request URL.
            logger.warn("Analytics event transport failed: %s", t.getClass().getSimpleName());
            responseData.message = "Analytics event transport failed";
            responseData.willRetry = true;
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }

        return responseData;
    }

    // Temporary throttling and timeout responses retain the same queued event.
    static boolean isRetryableResponse(int responseCode) {
        return responseCode == 408 || responseCode == 429 || (responseCode >= 500 && responseCode < 600);
    }

    // Returns a future server delay, or null when local backoff should decide.
    static Long retryAfterMillis(String value, long nowMillis) {
        if (value == null) {
            return null;
        }
        value = value.trim();
        try {
            if (value.matches("[0-9]+")) {
                long seconds = Long.parseLong(value);
                return seconds > 0 && seconds <= Long.MAX_VALUE / 1000 ? seconds * 1000 : null;
            }
            SimpleDateFormat format = new SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss zzz", Locale.US);
            format.setTimeZone(TimeZone.getTimeZone("GMT"));
            format.setLenient(false);
            ParsePosition position = new ParsePosition(0);
            Date date = format.parse(value, position);
            return date != null && position.getIndex() == value.length() && date.getTime() > nowMillis
                    ? date.getTime() - nowMillis : null;
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private static void appendQueryParameterIfNotEmpty(final Uri.Builder uriBuilder, final String key,
                                                        final String value) {
        if (value != null && !value.isEmpty()) {
            uriBuilder.appendQueryParameter(key, value);
        }
    }

    // Wrapper SDKs prefix clientSdk with their platform, e.g. flutter5.8.0@android1.0.0.
    static String sdkType(final String clientSdk) {
        String sdkPrefixPlatform = Util.getSdkPrefixPlatform(clientSdk);
        if ("flutter".equals(sdkPrefixPlatform)) {
            return "FLUTTER";
        }
        if ("react-native".equals(sdkPrefixPlatform)) {
            return "REACT_NATIVE";
        }
        return "ANDROID";
    }

    // Returns the analytics event type, or null for a package from a retired API.
    static String analyticsEventTag(final ActivityPackage activityPackage) {
        if (activityPackage.getActivityKind() == ActivityKind.SDK_DIAGNOSTIC) {
            return "SDK_INITIALIZED";
        }
        if (isFirstSessionPackage(activityPackage)) {
            return "FIRST_APP_OPEN";
        }
        if (activityPackage.getActivityKind() == ActivityKind.PAGE_VIEW) {
            return "APP_VIEW";
        }
        if (activityPackage.getActivityKind() == ActivityKind.CUSTOM_EVENT) {
            return "MANUAL";
        }
        if (activityPackage.getActivityKind() == ActivityKind.ANALYTICS_EVENT) {
            return "APP_ANALYTICS";
        }
        return null;
    }

    // The first app open is always the first event of the first session; a page view carries the flag
    // set by ActivityHandler when it is the first page view of a later session.
    static boolean isFirstInSession(final ActivityPackage activityPackage) {
        return isFirstSessionPackage(activityPackage)
                || "1".equals(activityPackage.getParameters().get("first_in_session"));
    }

    // Derived from the device uuid and session count instead of stored, so it is the same for every
    // event (and retry) within one SDK session, and changes when a new session starts.
    static String sessionToken(final Map<String, String> params) {
        String seed = params.get("android_uuid") + ":" + params.get("session_count");
        return UUID.nameUUIDFromBytes(seed.getBytes(StandardCharsets.UTF_8)).toString();
    }

    // Falls back to the OAID, present only when the oaid plugin is added and enabled, on devices
    // without Google Play Services.
    static String advertisingId(final Map<String, String> params) {
        String gpsAdid = params.get("gps_adid");
        if (gpsAdid != null && !gpsAdid.isEmpty()) {
            return gpsAdid;
        }
        return params.get("oaid");
    }

    static boolean isFirstSessionPackage(final ActivityPackage activityPackage) {
        if (activityPackage.getActivityKind() != ActivityKind.SESSION) {
            return false;
        }
        return "1".equals(activityPackage.getParameters().get("session_count"));
    }
}

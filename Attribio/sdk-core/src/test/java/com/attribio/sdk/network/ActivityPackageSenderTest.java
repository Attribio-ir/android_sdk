package com.attribio.sdk.network;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.attribio.sdk.ActivityKind;
import com.attribio.sdk.ActivityPackage;

import org.junit.Test;

import java.util.HashMap;
import java.util.Map;

public class ActivityPackageSenderTest {

    private static ActivityPackage packageOf(ActivityKind kind, String sessionCount) {
        ActivityPackage activityPackage = new ActivityPackage(kind);
        Map<String, String> parameters = new HashMap<>();
        if (sessionCount != null) {
            parameters.put("session_count", sessionCount);
        }
        activityPackage.setParameters(parameters);
        return activityPackage;
    }

    @Test
    public void firstSession_isAllowed() {
        assertTrue(ActivityPackageSender.isFirstSessionPackage(
                packageOf(ActivityKind.SESSION, "1")));
    }

    @Test
    public void laterSession_isBlocked() {
        assertFalse(ActivityPackageSender.isFirstSessionPackage(
                packageOf(ActivityKind.SESSION, "2")));
    }

    @Test
    public void nonSessionKinds_areBlocked() {
        assertFalse(ActivityPackageSender.isFirstSessionPackage(
                packageOf(ActivityKind.EVENT, "1")));
        assertFalse(ActivityPackageSender.isFirstSessionPackage(
                packageOf(ActivityKind.CLICK, "1")));
        assertFalse(ActivityPackageSender.isFirstSessionPackage(
                packageOf(ActivityKind.ATTRIBUTION, "1")));
    }

    @Test
    public void missingSessionCount_isBlocked() {
        assertFalse(ActivityPackageSender.isFirstSessionPackage(
                packageOf(ActivityKind.SESSION, null)));
    }

    @Test
    public void analyticsEventTag_mapsSentKinds() {
        assertEquals("FIRST_APP_OPEN", ActivityPackageSender.analyticsEventTag(
                packageOf(ActivityKind.SESSION, "1")));
        assertEquals("APP_VIEW", ActivityPackageSender.analyticsEventTag(
                packageOf(ActivityKind.PAGE_VIEW, "3")));
        assertEquals("MANUAL", ActivityPackageSender.analyticsEventTag(
                packageOf(ActivityKind.CUSTOM_EVENT, "3")));
        assertEquals("APP_ANALYTICS", ActivityPackageSender.analyticsEventTag(
                packageOf(ActivityKind.ANALYTICS_EVENT, "3")));
    }

    @Test
    public void analyticsEvent_isNeverFirstOpenOrFirstInSession() {
        ActivityPackage analyticsEvent = packageOf(ActivityKind.ANALYTICS_EVENT, "1");

        assertFalse(ActivityPackageSender.isFirstSessionPackage(analyticsEvent));
        assertFalse(ActivityPackageSender.isFirstInSession(analyticsEvent));
    }

    @Test
    public void analyticsEventKind_survivesItsStoredName() {
        assertEquals("analytics_event", ActivityKind.ANALYTICS_EVENT.toString());
        assertEquals(ActivityKind.ANALYTICS_EVENT, ActivityKind.fromString("analytics_event"));
    }

    @Test
    public void diagnosticIsSessionlessAndNeverFirstOpen() {
        ActivityPackage diagnostic = packageOf(ActivityKind.SDK_DIAGNOSTIC, null);

        assertEquals("SDK_INITIALIZED", ActivityPackageSender.analyticsEventTag(diagnostic));
        assertFalse(ActivityPackageSender.isFirstSessionPackage(diagnostic));
        assertFalse(ActivityPackageSender.isFirstInSession(diagnostic));
        assertNull(ActivityPackageSender.advertisingId(diagnostic.getParameters()));
    }

    @Test
    public void analyticsEventTag_dropsOtherKinds() {
        assertNull(ActivityPackageSender.analyticsEventTag(packageOf(ActivityKind.SESSION, "2")));
        assertNull(ActivityPackageSender.analyticsEventTag(packageOf(ActivityKind.EVENT, "1")));
        assertNull(ActivityPackageSender.analyticsEventTag(packageOf(ActivityKind.CLICK, "1")));
    }

    @Test
    public void sessionToken_stableWithinSession_changesAcrossSessions() {
        Map<String, String> firstAppOpen = packageOf(ActivityKind.SESSION, "1").getParameters();
        firstAppOpen.put("android_uuid", "device-1");
        Map<String, String> pageViewSameSession = packageOf(ActivityKind.PAGE_VIEW, "1").getParameters();
        pageViewSameSession.put("android_uuid", "device-1");
        Map<String, String> pageViewNextSession = packageOf(ActivityKind.PAGE_VIEW, "2").getParameters();
        pageViewNextSession.put("android_uuid", "device-1");

        assertEquals(ActivityPackageSender.sessionToken(firstAppOpen),
                ActivityPackageSender.sessionToken(pageViewSameSession));
        assertNotEquals(ActivityPackageSender.sessionToken(firstAppOpen),
                ActivityPackageSender.sessionToken(pageViewNextSession));
    }

    @Test
    public void isFirstInSession_firstAppOpenAndFlaggedPageView() {
        assertTrue(ActivityPackageSender.isFirstInSession(packageOf(ActivityKind.SESSION, "1")));

        ActivityPackage flaggedPageView = packageOf(ActivityKind.PAGE_VIEW, "2");
        flaggedPageView.getParameters().put("first_in_session", "1");
        assertTrue(ActivityPackageSender.isFirstInSession(flaggedPageView));

        ActivityPackage unflaggedPageView = packageOf(ActivityKind.PAGE_VIEW, "2");
        unflaggedPageView.getParameters().put("first_in_session", "0");
        assertFalse(ActivityPackageSender.isFirstInSession(unflaggedPageView));
        assertFalse(ActivityPackageSender.isFirstInSession(packageOf(ActivityKind.PAGE_VIEW, "1")));
    }

    @Test
    public void sdkType_comesFromClientSdkPrefix() {
        assertEquals("ANDROID", ActivityPackageSender.sdkType("android1.0.0"));
        assertEquals("FLUTTER", ActivityPackageSender.sdkType("flutter5.8.0@android1.0.0"));
        assertEquals("REACT_NATIVE", ActivityPackageSender.sdkType("react-native5.8.0@android1.0.0"));
        assertEquals("ANDROID", ActivityPackageSender.sdkType("custom1.0.0@android1.0.0"));
    }

    @Test
    public void advertisingId_prefersGpsAdidAndFallsBackToOaid() {
        Map<String, String> params = new HashMap<>();
        assertNull(ActivityPackageSender.advertisingId(params));

        params.put("oaid", "oaid-1");
        assertEquals("oaid-1", ActivityPackageSender.advertisingId(params));

        params.put("gps_adid", "");
        assertEquals("oaid-1", ActivityPackageSender.advertisingId(params));

        params.put("gps_adid", "gaid-1");
        assertEquals("gaid-1", ActivityPackageSender.advertisingId(params));
    }
    @Test
    public void temporaryHttpResponses_areRetried() {
        for (int code : new int[] {408, 429, 500, 503, 599}) {
            assertTrue(ActivityPackageSender.isRetryableResponse(code));
        }
        for (int code : new int[] {200, 302, 400, 401, 404, 422, 600}) {
            assertFalse(ActivityPackageSender.isRetryableResponse(code));
        }
    }

    @Test
    public void retryAfter_acceptsSecondsAndFutureHttpDates() {
        assertEquals(Long.valueOf(120000), ActivityPackageSender.retryAfterMillis(" 120 ", 0));
        assertEquals(Long.valueOf(60000), ActivityPackageSender.retryAfterMillis(
                "Thu, 01 Jan 1970 00:01:00 GMT", 0));
        assertNull(ActivityPackageSender.retryAfterMillis("Thu, 01 Jan 1970 00:01:00 GMT", 60000));
        for (String value : new String[] {null, "", "0", "-1", "1.5", "invalid", "999999999999999999999"}) {
            assertNull(ActivityPackageSender.retryAfterMillis(value, 0));
        }
    }
}

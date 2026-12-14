package com.attribio.sdk;

import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class WebAdvertisingIdsTest {

    private static long waitMillis(WebAdvertisingIds ids, long timeoutMs) {
        long start = System.nanoTime();
        ids.waitForIds(timeoutMs);
        return (System.nanoTime() - start) / 1_000_000;
    }

    @Test
    public void waitForIds_skipsTheOaidWhenTheGoogleAdIdIsKnown() {
        WebAdvertisingIds ids = new WebAdvertisingIds();
        ids.googleAdId = "38400000-8cf0-11bd-b23e-10b96e40000d";

        assertTrue(waitMillis(ids, 2000) < 500);
    }

    @Test
    public void waitForIds_returnsOnceTheOaidIsReadWithoutAGoogleAdId() {
        WebAdvertisingIds ids = new WebAdvertisingIds();
        ids.googleAdIdLatch.countDown();
        ids.oaid = "a1b2c3d4e5f60718";

        assertTrue(waitMillis(ids, 2000) < 500);
    }

    @Test
    public void waitForIds_waitsForBothIdsWithinOneTimeout() {
        WebAdvertisingIds ids = new WebAdvertisingIds();

        long waited = waitMillis(ids, 300);

        assertTrue(waited >= 250);
        assertTrue(waited < 1000);
    }
}

package com.attribio.sdk;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.attribio.sdk.SystemLifecycle.LifecycleEvent;
import com.attribio.sdk.SystemLifecycle.TimedSystemLifecycleCallback;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

public class SystemLifecycleTest {
    private static class RecordingCallback implements TimedSystemLifecycleCallback {
        final List<LifecycleEvent> events = new ArrayList<>();

        @Override public void onActivityLifecycleEvent(LifecycleEvent event) {
            events.add(event);
        }

        @Override public void onActivityLifecycle(boolean foreground) {
            throw new AssertionError("Timed consumer received legacy lifecycle callback");
        }

        @Override public void onActivityPageResumed(String activityClassName) {
            throw new AssertionError("Timed consumer received legacy page callback");
        }
    }

    @Test public void shortVisitReplaysWhileBackgroundWithOriginalTimes() {
        SystemLifecycle lifecycle = new SystemLifecycle();
        lifecycle.captureResume("MainActivity", 1000, 50);
        lifecycle.capturePause(1100, 150);
        RecordingCallback callback = new RecordingCallback();

        lifecycle.attachAndReplayCallback(callback, true);

        assertEquals(3, callback.events.size());
        assertEquals(LifecycleEvent.Kind.RESUME, callback.events.get(0).kind);
        assertEquals(LifecycleEvent.Kind.PAGE, callback.events.get(1).kind);
        assertEquals(LifecycleEvent.Kind.PAUSE, callback.events.get(2).kind);
        assertEquals("MainActivity", callback.events.get(0).activityClassName);
        assertEquals(1000, callback.events.get(0).wallTimeMillis);
        assertEquals(100, callback.events.get(2).elapsedRealtimeMillis
                - callback.events.get(0).elapsedRealtimeMillis);
        assertFalse(lifecycle.foregroundOrElseBackgroundCached());
    }

    @Test public void severalVisitsRetainTheirPageAndOrderAcrossAttachment() {
        SystemLifecycle lifecycle = new SystemLifecycle();
        lifecycle.captureResume("FirstActivity", 1000, 50);
        lifecycle.capturePause(1100, 150);
        lifecycle.captureResume("SecondActivity", 1200, 250);
        RecordingCallback callback = new RecordingCallback();
        lifecycle.attachAndReplayCallback(callback, true);
        lifecycle.capturePause(1300, 350);

        assertEquals(6, callback.events.size());
        assertEquals("FirstActivity", callback.events.get(1).activityClassName);
        assertEquals("SecondActivity", callback.events.get(4).activityClassName);
        for (int index = 0; index < callback.events.size(); index++) {
            assertEquals(index, callback.events.get(index).sequence);
        }
        RecordingCallback replacement = new RecordingCallback();
        lifecycle.attachAndReplayCallback(replacement, true);
        assertTrue(replacement.events.isEmpty());
    }

    @Test public void overflowAfterInitialPauseRetainsFirstForegroundPageAndFinalPause() {
        SystemLifecycle lifecycle = new SystemLifecycle();
        lifecycle.capturePause(900, 0);
        lifecycle.captureResume("FirstActivity", 1000, 100);
        for (int index = 0; index < 100; index++) {
            lifecycle.capturePause(1100 + index * 2, 200 + index * 2);
            lifecycle.captureResume("LaterActivity", 1101 + index * 2, 201 + index * 2);
        }
        lifecycle.capturePause(2000, 1100);
        RecordingCallback callback = new RecordingCallback();
        lifecycle.attachAndReplayCallback(callback, true);

        assertEquals(128, callback.events.size());
        assertEquals(LifecycleEvent.Kind.RESUME, callback.events.get(0).kind);
        assertEquals("FirstActivity", callback.events.get(0).activityClassName);
        assertEquals(1000, callback.events.get(0).wallTimeMillis);
        assertEquals(100, callback.events.get(0).elapsedRealtimeMillis);
        assertEquals(LifecycleEvent.Kind.PAGE, callback.events.get(1).kind);
        assertEquals("FirstActivity", callback.events.get(1).activityClassName);
        assertEquals(1000, callback.events.get(1).wallTimeMillis);
        assertEquals(100, callback.events.get(1).elapsedRealtimeMillis);
        assertEquals(LifecycleEvent.Kind.PAUSE, callback.events.get(127).kind);
        assertEquals(2000, callback.events.get(127).wallTimeMillis);
        assertEquals(1, lifecycle.logMessageList.size());
        for (int index = 1; index < callback.events.size(); index++) {
            assertTrue(callback.events.get(index - 1).sequence < callback.events.get(index).sequence);
        }
    }

    @Test public void callbackDuringAttachmentIsDeliveredOnceAfterBacklog() throws Exception {
        SystemLifecycle lifecycle = new SystemLifecycle();
        lifecycle.captureResume("MainActivity", 1000, 50);
        CountDownLatch replayStarted = new CountDownLatch(1);
        CountDownLatch releaseReplay = new CountDownLatch(1);
        RecordingCallback callback = new RecordingCallback() {
            @Override public void onActivityLifecycleEvent(LifecycleEvent event) {
                super.onActivityLifecycleEvent(event);
                if (event.sequence == 0) {
                    replayStarted.countDown();
                    try {
                        assertTrue(releaseReplay.await(5, TimeUnit.SECONDS));
                    } catch (InterruptedException exception) {
                        throw new AssertionError(exception);
                    }
                }
            }
        };
        Thread attachment = new Thread(() -> lifecycle.attachAndReplayCallback(callback, true));
        attachment.start();
        assertTrue(replayStarted.await(5, TimeUnit.SECONDS));
        Thread pause = new Thread(() -> lifecycle.capturePause(1100, 150));
        pause.start();
        releaseReplay.countDown();
        attachment.join(5000);
        pause.join(5000);

        assertFalse(attachment.isAlive());
        assertFalse(pause.isAlive());
        assertEquals(3, callback.events.size());
        for (int index = 0; index < callback.events.size(); index++) {
            assertEquals(index, callback.events.get(index).sequence);
        }
    }

    @Test public void legacyConsumerReceivesReplayAndLiveCallbacks() {
        SystemLifecycle lifecycle = new SystemLifecycle();
        lifecycle.captureResume("MainActivity", 1000, 50);
        List<String> callbacks = new ArrayList<>();
        lifecycle.attachAndReplayCallback(new SystemLifecycle.SystemLifecycleCallback() {
            @Override public void onActivityLifecycle(boolean foreground) {
                callbacks.add(foreground ? "resume" : "pause");
            }

            @Override public void onActivityPageResumed(String activityClassName) {
                callbacks.add(activityClassName);
            }
        }, true);
        lifecycle.capturePause(1100, 150);

        assertEquals(3, callbacks.size());
        assertEquals("resume", callbacks.get(0));
        assertEquals("MainActivity", callbacks.get(1));
        assertEquals("pause", callbacks.get(2));
    }

    @Test public void ignoredBootstrapDropsOnlyStartupObservations() {
        SystemLifecycle lifecycle = new SystemLifecycle();
        lifecycle.captureResume("MainActivity", 1000, 50);
        RecordingCallback callback = new RecordingCallback();
        lifecycle.attachAndReplayCallback(callback, false);
        lifecycle.capturePause(1100, 150);

        assertEquals(1, callback.events.size());
        assertEquals(LifecycleEvent.Kind.PAUSE, callback.events.get(0).kind);
    }
}

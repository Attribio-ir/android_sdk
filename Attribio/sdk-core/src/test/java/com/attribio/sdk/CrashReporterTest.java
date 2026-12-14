package com.attribio.sdk;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import io.sentry.SentryEvent;
import io.sentry.protocol.SentryException;
import io.sentry.protocol.SentryStackFrame;
import io.sentry.protocol.SentryStackTrace;

/**
 * Unit tests for the crash attribution filter that CrashReporter feeds into Sentry's beforeSend:
 * whether a globally-captured uncaught exception is "ours" and should be reported, vs the host
 * app's own crash (which we must drop locally).
 */
public class CrashReporterTest {

    private static Throwable throwableWith(String... classNames) {
        StackTraceElement[] stackTrace = new StackTraceElement[classNames.length];
        for (int i = 0; i < classNames.length; i++) {
            stackTrace[i] = new StackTraceElement(classNames[i], "method", "Source.java", 1);
        }
        Throwable throwable = new RuntimeException("boom");
        throwable.setStackTrace(stackTrace);
        return throwable;
    }

    private static SentryStackFrame stackFrame(String className) {
        SentryStackFrame frame = new SentryStackFrame();
        frame.setModule(className);
        return frame;
    }

    @Test
    public void sdkFrameIsAttributed() {
        assertTrue(CrashReporter.isAttribioAttributable(throwableWith("com.attribio.sdk.ActivityHandler")));
    }

    @Test
    public void hostOrFrameworkCrashIsNotAttributed() {
        assertFalse(CrashReporter.isAttribioAttributable(throwableWith(
                "com.someapp.MainActivity", "android.os.Handler", "java.lang.reflect.Method")));
    }

    @Test
    public void sdkRootCauseUnderHostWrapperIsAttributed() {
        Throwable wrapper = throwableWith("android.view.View", "com.someapp.Screen");
        wrapper.initCause(throwableWith("com.attribio.sdk.PackageHandler"));
        assertTrue(CrashReporter.isAttribioAttributable(wrapper));
    }

    @Test
    public void nullAndEmptyStackTraceAreNotAttributed() {
        assertFalse(CrashReporter.isAttribioAttributable(null));
        assertFalse(CrashReporter.isAttribioAttributable(throwableWith()));
    }

    @Test
    public void hostCrashPassingThroughSdkIsNotAttributed() {
        // The throw site (topmost app frame) is the host's callback; our dispatch frame sits lower.
        assertFalse(CrashReporter.isAttribioAttributable(throwableWith(
                "com.someapp.AttributionListener", "com.attribio.sdk.ActivityHandler", "android.os.Handler")));
    }

    @Test
    public void sdkCrashSurfacingInFrameworkCodeIsAttributed() {
        // Thrown inside the framework, but the topmost APP frame is ours.
        assertTrue(CrashReporter.isAttribioAttributable(throwableWith(
                "java.util.ArrayList", "com.attribio.sdk.ActivityHandler", "com.someapp.MainActivity")));
    }

    @Test
    public void cyclicCauseChainTerminates() {
        Throwable cyclic = new RuntimeException("cycle") {
            @Override
            public synchronized Throwable getCause() {
                return this;
            }
        };
        cyclic.setStackTrace(new StackTraceElement[] {new StackTraceElement("com.someapp.A", "method", "A.java", 1)});
        assertFalse(CrashReporter.isAttribioAttributable(cyclic));
    }

    @Test
    public void scrubHostDataKeepsOnlySdkAndFrameworkFrames() {
        SentryStackTrace stacktrace = new SentryStackTrace();
        stacktrace.setFrames(new ArrayList<>(Arrays.asList(
                stackFrame("com.someapp.Main"),                 // host        -> dropped
                stackFrame("com.attribio.sdk.ActivityHandler"), // ours        -> kept, in_app=true
                stackFrame("android.os.Handler"),               // framework   -> kept, in_app=false
                stackFrame("okhttp3.internal.RealCall"))));     // third party -> dropped
        SentryException exception = new SentryException();
        exception.setStacktrace(stacktrace);
        SentryEvent event = new SentryEvent();
        event.setServerName("host-device");
        event.setExceptions(Collections.singletonList(exception));

        List<SentryStackFrame> frames =
                CrashReporter.scrubHostData(event).getExceptions().get(0).getStacktrace().getFrames();

        assertEquals(2, frames.size());
        assertEquals("com.attribio.sdk.ActivityHandler", frames.get(0).getModule());
        assertEquals(Boolean.TRUE, frames.get(0).isInApp());
        assertEquals("android.os.Handler", frames.get(1).getModule());
        assertEquals(Boolean.FALSE, frames.get(1).isInApp());
        assertNull("device/host name must not be sent", event.getServerName());
    }
}

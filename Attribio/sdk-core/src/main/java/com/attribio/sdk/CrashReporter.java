package com.attribio.sdk;

import android.content.Context;

import java.io.File;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import io.sentry.Scope;
import io.sentry.Scopes;
import io.sentry.SendCachedEnvelopeFireAndForgetIntegration;
import io.sentry.SendFireAndForgetEnvelopeSender;
import io.sentry.SentryClient;
import io.sentry.SentryEvent;
import io.sentry.SentryOptions;
import io.sentry.UncaughtExceptionHandlerIntegration;
import io.sentry.protocol.SentryException;
import io.sentry.protocol.SentryStackFrame;
import io.sentry.protocol.SentryStackTrace;

/**
 * SDK-scoped crash reporting backed by Sentry, set up for a *shared environment* — i.e. embedded
 * inside third-party host apps that may run their own Sentry. We follow Sentry's shared-environment
 * guidance (https://docs.sentry.io/platforms/android/configuration/shared-environments/):
 *
 *  - We never call io.sentry.Sentry.init, which would pollute the global Sentry state and clobber
 *    (or be clobbered by) the host app's Sentry. Instead, we build our own isolated {@link Scopes}.
 *  - We install {@link UncaughtExceptionHandlerIntegration}, which captures uncaught exceptions
 *    globally AND chains to whatever default handler was already installed (Crashlytics/host
 *    Sentry/etc.), so the host's crash reporting keeps working.
 *  - Because the handler is global, beforeSend keeps only crashes whose *topmost application frame*
 *    is Attribio SDK code (see {@link #isAttribioAttributable}) — a host app bug that merely passes
 *    through our callbacks is dropped, not collected. Kept events are then scrubbed of the host's
 *    stack frames and host identity (see {@link #scrubHostData}); everything else is dropped
 *    locally and never leaves the device.
 *  - Offline delivery (the dying-process case) is handled by Sentry itself: events are persisted to
 *    the cache dir and resent on the next init via {@link SendCachedEnvelopeFireAndForgetIntegration}.
 *    See https://docs.sentry.io/platforms/java/configuration/#configuring-offline-caching
 *
 */
class CrashReporter {
    private static final String DSN = "https://ab5e5a41b916af90ad802d79040efa2c@sentry.attribio.ir/389";

    /** Frames in this package mark a crash as attributable to the Attribio SDK. */
    private static final String SDK_PACKAGE_PREFIX = "com.attribio.sdk";

    /**
     * Platform/runtime packages that are not "application" code. Used to skip past plumbing when
     * finding a throwable's real throw site, and to retain a usable (non-host) skeleton when
     * scrubbing. Not exhaustive — anything else (host app or third-party libs) counts as app code.
     */
    private static final String[] FRAMEWORK_PACKAGE_PREFIXES = {
            "android.", "androidx.", "java.", "javax.", "kotlin.", "kotlinx.",
            "dalvik.", "libcore.", "sun.", "com.android.", "java9.", "org.json."
    };

    private static boolean initialized = false;

    static synchronized void initialize(Context context, boolean debug) {
        if (initialized) {
            return;
        }
        try {
            File cacheDir = new File(context.getCacheDir(), "attribio-sentry");
            cacheDir.mkdirs();

            // CLIENT_SDK is "android<version>"; Sentry releases are "<package>@<version>".
            String release = Constants.CLIENT_SDK.replace("android", "attribio-android@");
            SentryOptions options = buildOptions(
                    release, debug ? "development" : "production", cacheDir.getAbsolutePath());

            Scope globalScope = new Scope(options);
            Scope isolationScope = new Scope(options);
            Scope scope = new Scope(options);
            globalScope.bindClient(new SentryClient(options));
            Scopes scopes = new Scopes(scope, isolationScope, globalScope, "Attribio.CrashReporter");

            // Resend events that were cached on disk during previous (offline) crashes.
            SendCachedEnvelopeFireAndForgetIntegration sendCached =
                    new SendCachedEnvelopeFireAndForgetIntegration(
                            new SendFireAndForgetEnvelopeSender(options::getCacheDirPath));
            options.addIntegration(sendCached);
            sendCached.register(scopes, options);

            // Capture uncaught exceptions; this chains to the host's existing default handler.
            UncaughtExceptionHandlerIntegration uncaughtHandler = new UncaughtExceptionHandlerIntegration();
            options.addIntegration(uncaughtHandler);
            uncaughtHandler.register(scopes, options);

            initialized = true;
            AttribioFactory.getLogger().info("Attribio crash reporter initialized");
        } catch (Throwable t) {
            // Never let crash reporting crash the host app (e.g. an incompatible Sentry version).
            AttribioFactory.getLogger().error("Attribio crash reporter initialization failed: %s", t);
        }
    }

    private static SentryOptions buildOptions(String release, String environment, String cacheDirPath) {
        SentryOptions options = new SentryOptions();
        options.setDsn(DSN);
        options.setRelease(release);
        options.setEnvironment(environment);
        options.setEnableUncaughtExceptionHandler(true);
        options.setSendDefaultPii(false);
        options.setCacheDirPath(cacheDirPath);
        // The uncaught handler is global: keep only crashes that originate in Attribio SDK code, and
        // scrub the host's data out of the ones we do send.
        options.setBeforeSend((event, hint) ->
                isAttribioAttributable(event.getThrowable()) ? scrubHostData(event) : null);
        return options;
    }

    /**
     * True when the crash originates in Attribio SDK code. For each throwable in the cause chain we
     * look at its *topmost application frame* — the first frame that isn't platform/runtime plumbing.
     * That frame is where the throwable was actually thrown; if it's ours the crash is ours, and if
     * it's the host's the crash is theirs even when SDK frames appear deeper (e.g. an exception
     * thrown inside a host callback that we merely dispatched).
     *
     * Walking the cause chain still attributes crashes our code threw but a wrapper re-raised.
     *
     * Visible for testing.
     */
    static boolean isAttribioAttributable(Throwable throwable) {
        Set<Throwable> seen = new HashSet<>();
        Throwable current = throwable;
        while (current != null && seen.add(current)) {
            for (StackTraceElement frame : current.getStackTrace()) {
                if (isFrameworkClass(frame.getClassName())) {
                    continue;
                }
                if (isAttribioClass(frame.getClassName())) {
                    return true;
                }
                break;
            }
            current = current.getCause();
        }
        return false;
    }

    /**
     * Removes the host app's data from an event we're about to send: drops their (and other third
     * parties') stack frames, keeping only Attribio SDK and platform frames, flags ownership via
     * in_app, and clears the device/host name. SDK and platform package names are not sensitive; the
     * host's class names are theirs, so we don't ship them.
     *
     * Visible for testing.
     */
    static SentryEvent scrubHostData(SentryEvent event) {
        event.setServerName(null);
        List<SentryException> exceptions = event.getExceptions();
        if (exceptions == null) {
            return event;
        }
        for (SentryException exception : exceptions) {
            SentryStackTrace stacktrace = exception.getStacktrace();
            if (stacktrace == null || stacktrace.getFrames() == null) {
                continue;
            }
            List<SentryStackFrame> keptFrames = new ArrayList<>();
            for (SentryStackFrame frame : stacktrace.getFrames()) {
                String className = frame.getModule() == null ? "" : frame.getModule();
                if (isAttribioClass(className) || isFrameworkClass(className)) {
                    frame.setInApp(isAttribioClass(className));
                    keptFrames.add(frame);
                }
            }
            stacktrace.setFrames(keptFrames);
        }
        return event;
    }

    private static boolean isAttribioClass(String className) {
        return className.startsWith(SDK_PACKAGE_PREFIX);
    }

    private static boolean isFrameworkClass(String className) {
        for (String prefix : FRAMEWORK_PACKAGE_PREFIXES) {
            if (className.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }
}

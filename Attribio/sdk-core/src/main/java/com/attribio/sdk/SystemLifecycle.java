package com.attribio.sdk;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.os.Bundle;
import android.os.SystemClock;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.concurrent.CopyOnWriteArrayList;

public class SystemLifecycle implements Application.ActivityLifecycleCallbacks
{
    public interface SystemLifecycleCallback {
        void onActivityLifecycle(final boolean foregroundOrElseBackground);

        void onActivityPageResumed(@NonNull final String activityClassName);
    }

    public interface TimedSystemLifecycleCallback extends SystemLifecycleCallback {
        void onActivityLifecycleEvent(@NonNull LifecycleEvent event);
    }

    public static final class LifecycleEvent {
        public enum Kind { RESUME, PAGE, PAUSE }

        public final Kind kind;
        public final long sequence;
        public final long wallTimeMillis;
        public final long elapsedRealtimeMillis;
        public final @Nullable String activityClassName;

        // Captures only values so startup never retains an Activity.
        LifecycleEvent(Kind kind, long sequence, long wallTimeMillis,
                       long elapsedRealtimeMillis, @Nullable String activityClassName) {
            this.kind = kind;
            this.sequence = sequence;
            this.wallTimeMillis = wallTimeMillis;
            this.elapsedRealtimeMillis = elapsedRealtimeMillis;
            this.activityClassName = activityClassName;
        }
    }

    public static class SystemLifecycleCache implements SystemLifecycleCallback {
        public volatile @Nullable Boolean foregroundOrElseBackgroundCache = null;

        @Override
        public void onActivityLifecycle(final boolean foregroundOrElseBackground) {
            this.foregroundOrElseBackgroundCache = foregroundOrElseBackground;
        }

        // Retained for compatibility with callers that only inspect the cached state.
        @Override
        public void onActivityPageResumed(@NonNull final String activityClassName) { }
    }

    // region Injected dependencies
    private @Nullable Application application;

    private @NonNull SystemLifecycleCallback callback;
    private static final int STARTUP_EVENT_LIMIT = 128;
    private final ArrayList<LifecycleEvent> startupEvents = new ArrayList<>();
    private long nextSequence;
    private boolean startupOverflow;
    private volatile @Nullable String lastResumedActivityClassName;
    // endregion

    // region Internal variables
    private static volatile SystemLifecycle instance;
    // CopyOnWrite to allow iterating and mutation in different threads
    public @NonNull final CopyOnWriteArrayList<String> logMessageList;
    private final @NonNull SystemLifecycleCache callbackCache;
    // endregion

    // region Instantiation
    public SystemLifecycle() {
        this.application = null;
        this.callbackCache = new SystemLifecycleCache();
        this.callback = callbackCache;
        this.logMessageList = new CopyOnWriteArrayList<>();
    }

    @NonNull
    public static SystemLifecycle getSingletonInstance() {
        @Nullable SystemLifecycle localInstance = instance;
        if (localInstance == null) {
            synchronized (SystemLifecycle.class) {
                localInstance = instance;
                if (localInstance == null) {
                    localInstance = new SystemLifecycle();
                    instance = localInstance;
                }
            }
        }
        return localInstance;
    }
    // endregion

    // region Application.ActivityLifecycleCallbacks
    @Override public synchronized void onActivityResumed(@NonNull final Activity activity) {
        captureResume(activity.getClass().getName(), System.currentTimeMillis(), SystemClock.elapsedRealtime());
    }

    // Captures resume and page together so attachment cannot split their order.
    synchronized void captureResume(String activityClassName, long wallTimeMillis, long elapsedRealtimeMillis) {
        lastResumedActivityClassName = activityClassName;
        captureEvent(new LifecycleEvent(LifecycleEvent.Kind.RESUME, nextSequence++, wallTimeMillis,
                elapsedRealtimeMillis, activityClassName));
        captureEvent(new LifecycleEvent(LifecycleEvent.Kind.PAGE, nextSequence++, wallTimeMillis,
                elapsedRealtimeMillis, activityClassName));
    }

    @Override public synchronized void onActivityPaused(@NonNull final Activity activity) {
        capturePause(System.currentTimeMillis(), SystemClock.elapsedRealtime());
    }

    // Captures a background observation without retaining its Activity.
    synchronized void capturePause(long wallTimeMillis, long elapsedRealtimeMillis) {
        captureEvent(new LifecycleEvent(LifecycleEvent.Kind.PAUSE, nextSequence++, wallTimeMillis,
                elapsedRealtimeMillis, null));
    }

    // Runs under the same monitor as attachment to avoid missing or duplicating callbacks.
    private void captureEvent(LifecycleEvent event) {
        if (callback != callbackCache) {
            deliverEvent(callback, event);
            return;
        }
        if (event.kind != LifecycleEvent.Kind.PAGE) {
            callbackCache.onActivityLifecycle(event.kind == LifecycleEvent.Kind.RESUME);
        }
        if (startupEvents.size() == STARTUP_EVENT_LIMIT) {
            // Keep the first foreground evidence and a bounded tail containing the final state.
            int preservedPrefix = startupEvents.get(0).kind == LifecycleEvent.Kind.RESUME ? 2 : 0;
            startupEvents.remove(preservedPrefix);
            if (!startupOverflow) {
                startupOverflow = true;
                logMessageList.add("Startup lifecycle buffer overflow; intermediate observations discarded");
            }
        }
        startupEvents.add(event);
    }

    // Preserves compatibility with consumers that do not accept timestamped observations.
    private static void deliverEvent(SystemLifecycleCallback callback, LifecycleEvent event) {
        if (callback instanceof TimedSystemLifecycleCallback) {
            ((TimedSystemLifecycleCallback) callback).onActivityLifecycleEvent(event);
        } else if (event.kind == LifecycleEvent.Kind.PAGE) {
            callback.onActivityPageResumed(event.activityClassName);
        } else {
            callback.onActivityLifecycle(event.kind == LifecycleEvent.Kind.RESUME);
        }
    }

    // region Unused
    @Override
    public void onActivityCreated(@NonNull final Activity activity,
                                  @Nullable final Bundle savedInstanceState)
    { }

    @Override public void onActivityStarted(@NonNull final Activity activity) { }

    @Override public void onActivityStopped(@NonNull final Activity activity) { }

    @Override
    public void onActivitySaveInstanceState(@NonNull final Activity activity,
                                            @NonNull final Bundle outState)
    { }

    @Override public void onActivityDestroyed(@NonNull final Activity activity) { }
    // endregion
    // endregion

    // region Public API
    // synchronized to prevent double registering
    public synchronized void registerActivityLifecycleCallbacks(
      @Nullable final Context context)
    {
        if (application != null) {
            logMessageList.add("Cannot register activity lifecycle callbacks more than once");
            return;
        }

        if (context == null) {
            logMessageList.add("Cannot register activity lifecycle callbacks without context");
            return;
        }

        @Nullable final Context applicationContext = context.getApplicationContext();
        if (! (applicationContext instanceof Application)) {
            logMessageList.add(
              "Cannot register activity lifecycle callbacks without application context as Application");
            return;
        }

        logMessageList.add("Registering activity lifecycle callbacks");

        application = (Application) applicationContext;
        application.registerActivityLifecycleCallbacks(this);
    }

    public synchronized void overwriteCallback(
      @NonNull final SystemLifecycleCallback systemLifecycleCallback)
    {
        startupEvents.clear();
        this.callback = systemLifecycleCallback;
    }

    // The consumer must enqueue observations without waiting for another callback thread.
    public synchronized void attachAndReplayCallback(
            @NonNull SystemLifecycleCallback systemLifecycleCallback, boolean replayStartup) {
        if (replayStartup) {
            for (LifecycleEvent event : startupEvents) {
                deliverEvent(systemLifecycleCallback, event);
            }
        }
        startupEvents.clear();
        callback = systemLifecycleCallback;
    }

    @Nullable
    public Boolean foregroundOrElseBackgroundCached() {
        return callbackCache.foregroundOrElseBackgroundCache;
    }

    @Nullable
    public String getLastResumedActivityClassName() {
        return lastResumedActivityClassName;
    }
    // endregion
}

package com.attribio.sdk;

import static com.attribio.sdk.Constants.ACTIVITY_STATE_FILENAME;
import static com.attribio.sdk.Constants.ADID_TIMEOUT_TIMER_NAME;
import static com.attribio.sdk.Constants.ATTRIBUTION_FILENAME;
import static com.attribio.sdk.Constants.ATTRIBUTION_TIMEOUT_TIMER_NAME;
import static com.attribio.sdk.Constants.CONNECTION_TIMEOUT;
import static com.attribio.sdk.Constants.EVENT_METADATA_FILENAME;
import static com.attribio.sdk.Constants.GLOBAL_CALLBACK_PARAMETERS_FILENAME;
import static com.attribio.sdk.Constants.GLOBAL_PARTNER_PARAMETERS_FILENAME;
import static com.attribio.sdk.Constants.TPS_SETTINGS_TIMEOUT_TIMER_NAME;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Handler;
import android.os.SystemClock;

import androidx.annotation.NonNull;

import com.attribio.sdk.SystemLifecycle.LifecycleEvent;
import com.attribio.sdk.SystemLifecycle.TimedSystemLifecycleCallback;
import com.attribio.sdk.network.ActivityPackageSender;
import com.attribio.sdk.network.IActivityPackageSender;
import com.attribio.sdk.scheduler.SingleThreadCachedScheduler;
import com.attribio.sdk.scheduler.ThreadExecutor;
import com.attribio.sdk.scheduler.TimerCycle;
import com.attribio.sdk.scheduler.TimerOnce;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ActivityHandler
  implements IActivityHandler, TimedSystemLifecycleCallback
{
    private static long FOREGROUND_TIMER_INTERVAL;
    private static long FOREGROUND_TIMER_START;
    private static long BACKGROUND_TIMER_INTERVAL;
    private static long SESSION_INTERVAL;
    private static long SUBSESSION_INTERVAL;
    // The install holds its upload until the advertising ID read ends. This cap only guards against a read that
    // hangs, so it sits above the read's own worst case of a 3s bind and an 11s library call.
    private static final long INITIAL_ID_UPLOAD_CAP_MILLIS = 20000;
    private static final String TIME_TRAVEL = "Time travel!";
    private static final String ACTIVITY_STATE_NAME = "Activity state";
    private static final String ATTRIBUTION_NAME = "Attribution";
    private static final String FOREGROUND_TIMER_NAME = "Foreground timer";
    private static final String BACKGROUND_TIMER_NAME = "Background timer";
    private static final String DELAY_START_TIMER_NAME = "Delay Start timer";
    private static final String GLOBAL_CALLBACK_PARAMETERS_NAME = "Global Callback parameters";
    private static final String GLOBAL_PARTNER_PARAMETERS_NAME = "Global Partner parameters";
    private static final String GLOBAL_PARAMETERS_NAME = "Global parameters";

    ThreadExecutor executor;
    private IPackageHandler packageHandler;
    private ActivityState activityState;
    private String sdkInstallUuid;
    private ILogger logger;
    private TimerCycle foregroundTimer;
    private TimerOnce backgroundTimer;
    private InternalState internalState;
    private String basePath;
    private String gdprPath;
    private String subscriptionPath;

    private DeviceInfo deviceInfo;
    private AttribioConfig attribioConfig; // always valid after construction
    private AttribioAttribution attribution;
    private AttribioThirdPartySharingResult thirdPartySharingResult;
    private OnDeeplinkResolvedListener cachedDeeplinkResolutionCallback;
    private final ArrayList<OnAdidReadListener> cachedAdidReadCallbacks = new ArrayList<>();
    private final ArrayList<AttribioTimeoutCallback> cachedAdidReadTimeoutCallbacks = new ArrayList<>();
    private SystemLifecycle systemLifecycle;
    // Scoped to one observation on the event executor, including delayed first-session actions.
    private LifecycleEvent lifecycleEvent;
    private long lastActivityElapsedRealtimeMillis = -1;
    // Accessed only on the activity executor.
    private String lastAutoTrackedPageName;
    // Marks the first page view in a new session while this process is running.
    private boolean nextPageViewFirstInSession;
    private final ArrayList<OnAttributionReadListener> cachedAttributionReadCallbacks = new ArrayList<>();
    private final ArrayList<AttribioTimeoutCallback> cachedAttributionReadTimeoutCallbacks = new ArrayList<>();
    private final ArrayList<AttribioTimeoutCallback> cachedThirdPartySharingTimeoutCallbacks = new ArrayList<>();
    private FirstSessionDelayManager firstSessionDelayManager;

    @Override
    public void teardown() {
        if (backgroundTimer != null) {
            backgroundTimer.teardown();
        }
        if (foregroundTimer != null) {
            foregroundTimer.teardown();
        }
        if (executor != null) {
            executor.teardown();
        }
        if (packageHandler != null) {
            packageHandler.teardown();
        }

        if (deviceInfo != null) {
            deviceInfo.clearPlayIdsReadListener();
        }
        teardownActivityStateS();
        teardownAttributionS();

        packageHandler = null;
        logger = null;
        foregroundTimer = null;
        executor = null;
        backgroundTimer = null;
        internalState = null;
        deviceInfo = null;
        attribioConfig = null;
    }

    static void deleteState(Context context) {
        deleteActivityState(context);
        deleteAttribution(context);
        deleteGlobalCallbackParameters(context);
        deleteGlobalPartnerParameters(context);
        deleteEventMetadata(context);

        SharedPreferencesManager.getDefaultInstance(context).clear();
    }

    public class InternalState {
        boolean enabled;
        boolean offline;
        boolean firstLaunch;
        boolean sessionResponseProcessed;
        Boolean foregroundOrElseBackground;

        public boolean isEnabled() {
            return enabled;
        }

        public boolean isDisabled() {
            return !enabled;
        }

        public boolean isOffline() {
            return offline;
        }

        public boolean isOnline() {
            return !offline;
        }

        public boolean isInBackground() {
            return foregroundOrElseBackground != null
              && ! foregroundOrElseBackground.booleanValue();
        }

        public boolean isInForeground() {
            return foregroundOrElseBackground != null
              && foregroundOrElseBackground.booleanValue();
        }

        public boolean isFirstLaunch() {
            return firstLaunch;
        }

        public boolean hasSessionResponseNotBeenProcessed() {
            return !sessionResponseProcessed;
        }

    }

    // region SystemLifecycleCallback
    @Override public void onActivityLifecycle(final boolean foregroundOrElseBackground) {
        onActivityLifecycleEvent(new LifecycleEvent(
                foregroundOrElseBackground ? LifecycleEvent.Kind.RESUME : LifecycleEvent.Kind.PAUSE,
                -1, System.currentTimeMillis(), SystemClock.elapsedRealtime(), null));
    }

    @Override public void onActivityPageResumed(@NonNull final String activityClassName) {
        onActivityLifecycleEvent(new LifecycleEvent(LifecycleEvent.Kind.PAGE, -1,
                System.currentTimeMillis(), SystemClock.elapsedRealtime(), activityClassName));
    }

    @Override public void onActivityLifecycleEvent(@NonNull final LifecycleEvent event) {
        try {
            executor.submit(() -> firstSessionDelayManager.apiActionI("activity observation", () -> {
                lifecycleEvent = event;
                try {
                    if (event.kind == LifecycleEvent.Kind.PAGE) {
                        autoTrackPageViewI(event.activityClassName);
                        return;
                    }
                    boolean foreground = event.kind == LifecycleEvent.Kind.RESUME;
                    if (internalState.foregroundOrElseBackground != null
                            && internalState.foregroundOrElseBackground == foreground) {
                        return;
                    }
                    internalState.foregroundOrElseBackground = foreground;
                    if (foreground) {
                        onResumeI();
                    } else {
                        onPauseI();
                    }
                } finally {
                    lifecycleEvent = null;
                }
            }));
        } catch (Exception e) {
            if (logger != null) {
                logger.error("Exception while executing lifecycle observation task");
            }
        }
    }

    // Uses capture time while replaying startup observations, including first-session delays.
    private long observedTimeMillisI() {
        return lifecycleEvent == null ? System.currentTimeMillis() : lifecycleEvent.wallTimeMillis;
    }

    // Uses a monotonic clock for durations within this process.
    private long observedElapsedRealtimeMillisI() {
        return lifecycleEvent == null ? SystemClock.elapsedRealtime() : lifecycleEvent.elapsedRealtimeMillis;
    }

    // Persisted state has no monotonic clock, so its first interval still uses wall time.
    private long activityIntervalI(long now) {
        return lastActivityElapsedRealtimeMillis < 0 ? now - activityState.lastActivity
                : observedElapsedRealtimeMillisI() - lastActivityElapsedRealtimeMillis;
    }
    // endregion

    private ActivityHandler(AttribioConfig attribioConfig) {
        init(attribioConfig);

        // init logger to be available everywhere
        logger = AttribioFactory.getLogger();

        logger.lockLogLevel();

        executor = new SingleThreadCachedScheduler("ActivityHandler");
        internalState = new InternalState();

        // enabled by default
        internalState.enabled = attribioConfig.startEnabled != null ? attribioConfig.startEnabled : true;
        // online by default
        internalState.offline = attribioConfig.startOffline;
        // does not have the session response by default
        internalState.sessionResponseProcessed = false;
        // preinstall has not been read by default


        firstSessionDelayManager = new FirstSessionDelayManager(this);

        executor.submit(() -> {
            // has to be read in the background
            readAttributionI(attribioConfig.context);
            readThirdPartySharingResultI(attribioConfig.context);
            readActivityStateI(attribioConfig.context);
            firstSessionDelayManager.activityStateFileReadI();
        });

        //firstSessionDelayManager.delayOrInit(() -> initI());
    }

    @Override
    public AttribioConfig getAttribioConfig() {
        return attribioConfig;
    }

    @Override
    public DeviceInfo getDeviceInfo() {
        return deviceInfo;
    }

    @Override
    public ActivityState getActivityState() {
        return activityState;
    }

    @Override
    public FirstSessionDelayManager getFirstSessionDelayManager() {
        return firstSessionDelayManager;
    }

    @Override
    public void init(AttribioConfig attribioConfig) {
        this.attribioConfig = attribioConfig;
    }

    public static ActivityHandler getInstance(AttribioConfig attribioConfig) {
        if (attribioConfig == null) {
            AttribioFactory.getLogger().error("AttribioConfig missing");
            return null;
        }

        if (!attribioConfig.isValid()) {
            AttribioFactory.getLogger().error("AttribioConfig not initialized correctly");
            return null;
        }

        if (attribioConfig.processName != null) {
            int currentPid = android.os.Process.myPid();
            ActivityManager manager = (ActivityManager) attribioConfig.context.getSystemService(Context.ACTIVITY_SERVICE);

            if (manager == null) {
                return null;
            }

            List<ActivityManager.RunningAppProcessInfo> processInfoList = manager.getRunningAppProcesses();
            if (processInfoList == null) {
                return null;
            }

            for (ActivityManager.RunningAppProcessInfo processInfo : processInfoList) {
                if (processInfo.pid == currentPid) {
                    if (!processInfo.processName.equalsIgnoreCase(attribioConfig.processName)) {
                        AttribioFactory.getLogger().info("Skipping initialization in background process (%s)", processInfo.processName);
                        return null;
                    }
                    break;
                }
            }
        }

        ActivityHandler activityHandler = new ActivityHandler(attribioConfig);
        return activityHandler;
    }

    @Override
    public void onResume() {
        onActivityLifecycle(true);
    }
    public void onResumeI() {
        stopBackgroundTimerI();

        startForegroundTimerI();

        logger.verbose("Subsession start");

        startI();
        if (activityState != null && isEnabledI() && !activityState.isGdprForgotten) {
            packageHandler.releasePreForegroundPackages(activityState.uuid, activityState.sessionCount);
        }
    }

    @Override
    public void onPause() {
        onActivityLifecycle(false);
    }
    public void onPauseI() {
        stopForegroundTimerI();

        startBackgroundTimerI();

        logger.verbose("Subsession end");

        endI();
    }

    /** Saves pre-foreground business calls as packages without creating a session. */
    private void holdPreForegroundPackageI(String pageName, String eventId,
                                           Map<String, String> eventFields, ActivityKind kind,
                                           long capturedAtMillis, long capturedElapsedMillis) {
        if (!isEnabledI() || sdkInstallUuid == null
                || SharedPreferencesManager.getDefaultInstance(getContext()).getGdprForgetMe()) return;
        if (kind == ActivityKind.PAGE_VIEW && (pageName == null || pageName.isEmpty())) return;
        if ((kind == ActivityKind.CUSTOM_EVENT || kind == ActivityKind.ANALYTICS_EVENT)
                && (eventId == null || eventId.isEmpty())) return;
        PackageBuilder builder = new PackageBuilder(attribioConfig, deviceInfo, null, capturedAtMillis);
        ActivityPackage activityPackage;
        if (kind == ActivityKind.PAGE_VIEW) {
            activityPackage = builder.buildPageViewPackage(pageName, false);
        } else if (kind == ActivityKind.ANALYTICS_EVENT) {
            activityPackage = builder.buildAnalyticsEventPackage(eventId, eventFields);
        } else {
            activityPackage = builder.buildCustomEventPackage(eventId);
        }
        activityPackage.getParameters().put("android_uuid", sdkInstallUuid);
        activityPackage.getParameters().put("sdk_install_id", sdkInstallUuid);
        activityPackage.getParameters().put("sdk_created_at_ms", Long.toString(capturedAtMillis));
        activityPackage.getParameters().put("sdk_created_elapsed_ms", Long.toString(capturedElapsedMillis));
        activityPackage.getParameters().put(PackageHandler.WAIT_FOR_FOREGROUND, "1");
        packageHandler.addPackage(activityPackage);
    }

    @Override
    public void trackPageView(final String pageName) {
        final long capturedAtMillis = System.currentTimeMillis();
        final long capturedElapsedMillis = SystemClock.elapsedRealtime();
        executor.submit(() -> firstSessionDelayManager.apiActionI("track page view", () -> {
            if (activityState == null) {
                holdPreForegroundPackageI(pageName, null, null, ActivityKind.PAGE_VIEW, capturedAtMillis, capturedElapsedMillis);
                return;
            }
            trackPageViewI(pageName);
        }));
    }

    @Override
    public void trackCustomEvent(final String eventId) {
        final long capturedAtMillis = System.currentTimeMillis();
        final long capturedElapsedMillis = SystemClock.elapsedRealtime();
        executor.submit(() -> firstSessionDelayManager.apiActionI("track custom event", () -> {
            if (activityState == null) {
                holdPreForegroundPackageI(null, eventId, null, ActivityKind.CUSTOM_EVENT, capturedAtMillis, capturedElapsedMillis);
                return;
            }
            trackCustomEventI(eventId);
        }));
    }

    @Override
    public void trackAnalyticsEvent(final String tagId, final Map<String, String> fields) {
        // Copied now, as the caller may change its map before the executor runs.
        final Map<String, String> fieldsSnapshot =
                fields == null ? new HashMap<String, String>() : new HashMap<String, String>(fields);
        final long capturedAtMillis = System.currentTimeMillis();
        final long capturedElapsedMillis = SystemClock.elapsedRealtime();
        executor.submit(() -> firstSessionDelayManager.apiActionI("track analytics event", () -> {
            if (activityState == null) {
                holdPreForegroundPackageI(null, tagId, fieldsSnapshot, ActivityKind.ANALYTICS_EVENT,
                        capturedAtMillis, capturedElapsedMillis);
                return;
            }
            trackAnalyticsEventI(tagId, fieldsSnapshot);
        }));
    }

    @Override
    public void finishedTrackingActivity(ResponseData responseData) {
        // process remote triggers from any response
        processRemoteTriggers(responseData);

        if (responseData instanceof SessionResponseData) {
            launchSessionResponseTasks((SessionResponseData) responseData);
            return;
        }
    }

    @Override
    public void setEnabled(final boolean enabled) {
        executor.submit(() -> firstSessionDelayManager.apiActionI(
                (enabled ? "enable" : "disable"),
                () -> setEnabledI(enabled)));
    }

    @Override
    public void setOfflineMode(final boolean offline) {
        executor.submit(() -> firstSessionDelayManager.apiActionI(
                (offline ? "put SDK in offline mode" : "put SDK back to online mode"),
                () -> setOfflineModeI(offline)));
    }

    @Override
    public boolean isEnabled() {
        return isEnabledI();
    }

    @Override
    public void isEnabled(final OnIsEnabledListener onIsEnabledListener) {
        executor.submit(() -> firstSessionDelayManager.apiActionI(
                "is SDK enabled",
                () -> new Handler(attribioConfig.context.getMainLooper()).post(
            () -> onIsEnabledListener.onIsEnabledRead(isEnabledI()))));
    }

    private boolean isEnabledI() {
        if (activityState != null) {
            return activityState.enabled;
        } else {
            return internalState.isEnabled();
        }
    }

    @Override
    public void processDeeplink(final AttribioDeeplink deeplink, final long clickTime) {
        executor.submit(() -> firstSessionDelayManager.apiActionI(
                "process deep link",
                () -> processDeeplinkI(deeplink, clickTime)));
    }

    @Override
    public void processAndResolveDeeplink(final AttribioDeeplink deeplink,
                                          final long clickTime,
                                          final OnDeeplinkResolvedListener callback)
    {
        this.cachedDeeplinkResolutionCallback = callback;
        executor.submit(() -> firstSessionDelayManager.apiActionI(
                "process and resolve deep link",
                () -> processDeeplinkI(deeplink, clickTime)));
    }

    private void updateAdidI(final String adid) {
        if (adid == null) {
            return;
        }

        if (!adid.equals(activityState.adid)) {
            activityState.adid = adid;
            writeActivityStateI();
        }

        ArrayList<OnAdidReadListener> cachedAdidReadCallbacksCopy = null;
        synchronized (cachedAdidReadCallbacks) {
            if (!cachedAdidReadCallbacks.isEmpty()) {
                cachedAdidReadCallbacksCopy = new ArrayList<>(cachedAdidReadCallbacks);
                cachedAdidReadCallbacks.clear();
            }
        }

        // process regular adid callbacks
        if (cachedAdidReadCallbacksCopy != null) {
            ArrayList<OnAdidReadListener> finalCachedAdidReadCallbacksCopy = cachedAdidReadCallbacksCopy;
            new Handler(attribioConfig.context.getMainLooper()).post(new Runnable() {
                @Override
                public void run() {
                    for (OnAdidReadListener onAdidReadListener : finalCachedAdidReadCallbacksCopy) {
                        if (onAdidReadListener != null) {
                            onAdidReadListener.onAdidRead(adid);
                        }
                    }
                }
            });
        }

        ArrayList<AttribioTimeoutCallback> cachedAdidReadTimeoutCallbacksCopy = null;
        synchronized (cachedAdidReadTimeoutCallbacks) {
            if (!cachedAdidReadTimeoutCallbacks.isEmpty()) {
                cachedAdidReadTimeoutCallbacksCopy = new ArrayList<>(cachedAdidReadTimeoutCallbacks);
                cachedAdidReadTimeoutCallbacks.clear();
            }
        }

        // process timeout adid callbacks
        if (cachedAdidReadTimeoutCallbacksCopy != null) {
            ArrayList<AttribioTimeoutCallback> finalCachedAdidReadTimeoutCallbacksCopy = cachedAdidReadTimeoutCallbacksCopy;
            new Handler(attribioConfig.context.getMainLooper()).post(new Runnable() {
                @Override
                public void run() {
                    for (AttribioTimeoutCallback attribioTimeoutCallback : finalCachedAdidReadTimeoutCallbacksCopy) {
                        if (attribioTimeoutCallback != null) {
                            // cancel any pending timeout
                            TimerOnce timerOnce = attribioTimeoutCallback.getTimeoutTimer();
                            if (timerOnce != null) {
                                timerOnce.cancel();
                            }

                            OnAdidReadListener onAdidReadListener = attribioTimeoutCallback.getOnAdidReadListener();
                            if (onAdidReadListener != null) {
                                onAdidReadListener.onAdidRead(adid);
                            }

                            // null callback to call it only once
                            attribioTimeoutCallback.setOnAdidReadListener(null);
                        }
                    }
                }
            });
        }
    }

    @Override
    public boolean updateAttributionI(AttribioAttribution attribution) {
        if (attribution == null) {
            return false;
        }

        if (activityState.askingAttribution) {
            return false;
        }

        ArrayList<OnAttributionReadListener> cachedAttributionReadCallbacksCopy = null;
        synchronized (cachedAttributionReadCallbacks) {
            if (! cachedAttributionReadCallbacks.isEmpty()) {
                cachedAttributionReadCallbacksCopy = new ArrayList<>(cachedAttributionReadCallbacks);
                cachedAttributionReadCallbacks.clear();
            }
        }

        // process regular attribution callbacks
        if (cachedAttributionReadCallbacksCopy != null) {
            ArrayList<OnAttributionReadListener> finalCachedAttributionReadCallbacksCopy = cachedAttributionReadCallbacksCopy;
            new Handler(attribioConfig.context.getMainLooper()).post(new Runnable() {
                @Override
                public void run() {
                    for (OnAttributionReadListener onAttributionReadListener : finalCachedAttributionReadCallbacksCopy) {
                        if (onAttributionReadListener != null) {
                            onAttributionReadListener.onAttributionRead(attribution);
                        }
                    }
                }
            });
        }

        ArrayList<AttribioTimeoutCallback> cachedAttributionReadTimeoutCallbacksCopy = null;
        synchronized (cachedAttributionReadTimeoutCallbacks) {
            if (! cachedAttributionReadTimeoutCallbacks.isEmpty()) {
                cachedAttributionReadTimeoutCallbacksCopy = new ArrayList<>(cachedAttributionReadTimeoutCallbacks);
                cachedAttributionReadTimeoutCallbacks.clear();
            }
        }

        // process timeout attribution callbacks
        if (cachedAttributionReadTimeoutCallbacksCopy != null) {
            ArrayList<AttribioTimeoutCallback> finalCachedAttributionReadTimeoutCallbacksCopy = cachedAttributionReadTimeoutCallbacksCopy;
            new Handler(attribioConfig.context.getMainLooper()).post(new Runnable() {
                @Override
                public void run() {
                    for (AttribioTimeoutCallback attribioTimeoutCallback : finalCachedAttributionReadTimeoutCallbacksCopy) {
                        if (attribioTimeoutCallback != null) {
                            // cancel any pending timeout
                            TimerOnce timerOnce = attribioTimeoutCallback.getTimeoutTimer();
                            if (timerOnce != null) {
                                timerOnce.cancel();
                            }
                            OnAttributionReadListener onAttributionReadListener = attribioTimeoutCallback.getOnAttributionReadListener();
                            if (onAttributionReadListener != null) {
                                onAttributionReadListener.onAttributionRead(attribution);
                            }
                            // null callback to call it only once
                            attribioTimeoutCallback.setOnAttributionReadListener(null);
                        }
                    }
                }
            });
        }

        if (attribution.equals(this.attribution)) {
            return false;
        }

        this.attribution = attribution;
        writeAttributionI();

        return true;
    }

    private boolean updateThirdPartySharingSettingsI(final AttribioThirdPartySharingResult thirdPartySharingResult) {
        if (thirdPartySharingResult == null) {
            return false;
        }

        boolean thirdPartySharingSettingsChanged = !thirdPartySharingResult.equals(this.thirdPartySharingResult);
        this.thirdPartySharingResult = thirdPartySharingResult;

        if (thirdPartySharingSettingsChanged) {
            final SharedPreferencesManager sharedPreferencesManager =
                    SharedPreferencesManager.getDefaultInstance(getContext());
            sharedPreferencesManager.saveThirdPartySharingResult(this.thirdPartySharingResult);
        }

        ArrayList<AttribioTimeoutCallback> cachedThirdPartySharingTimeoutCallbacksCopy = null;
        synchronized (cachedThirdPartySharingTimeoutCallbacks) {
            if (!cachedThirdPartySharingTimeoutCallbacks.isEmpty()) {
                cachedThirdPartySharingTimeoutCallbacksCopy = new ArrayList<>(cachedThirdPartySharingTimeoutCallbacks);
                cachedThirdPartySharingTimeoutCallbacks.clear();
            }
        }

        // process third party sharing callbacks
        if (cachedThirdPartySharingTimeoutCallbacksCopy != null) {
            final AttribioThirdPartySharingResult thirdPartySharingResultCopy = this.thirdPartySharingResult;
            ArrayList<AttribioTimeoutCallback> finalCachedThirdPartySharingTimeoutCallbacksCopy = cachedThirdPartySharingTimeoutCallbacksCopy;
            new Handler(attribioConfig.context.getMainLooper()).post(new Runnable() {
                @Override
                public void run() {
                    for (AttribioTimeoutCallback attribioTimeoutCallback : finalCachedThirdPartySharingTimeoutCallbacksCopy) {
                        if (attribioTimeoutCallback != null) {
                            // cancel any pending timeout
                            TimerOnce timerOnce = attribioTimeoutCallback.getTimeoutTimer();
                            if (timerOnce != null) {
                                timerOnce.cancel();
                            }

                            OnThirdPartySharingSettingsReadListener listener = attribioTimeoutCallback.getOnThirdPartySharingSettingsReadListener();
                            if (listener != null) {
                                listener.onThirdPartySharingSettingsRead(thirdPartySharingResultCopy);
                            }

                            // null callback to call it only once
                            attribioTimeoutCallback.setOnThirdPartySharingSettingsReadListener(null);
                        }
                    }
                }
            });
        }

        return thirdPartySharingSettingsChanged;
    }

    @Override
    public void launchSessionResponseTasks(final SessionResponseData sessionResponseData) {
        executor.submit(new Runnable() {
            @Override
            public void run() {
                launchSessionResponseTasksI(sessionResponseData);
            }
        });
    }

    private void launchThirdPartySharingResponseTasks(final ThirdPartySharingResponseData thirdPartySharingResponseData) {
        executor.submit(new Runnable() {
            @Override
            public void run() {
                launchThirdPartySharingResponseTasksI(thirdPartySharingResponseData);
            }
        });
    }

    @Override
    public void processRemoteTriggers(ResponseData responseData) {
        executor.submit(new Runnable() {
            @Override
            public void run() {
                processRemoteTriggersI(responseData);
            }
        });
    }

    @Override
    public void gdprForgetMe() {
        executor.submit(() -> firstSessionDelayManager.apiActionI(
                "GDPR forget device",
                () -> gdprForgetMeI()));
    }

    @Override
    public void gotOptOutResponse() {
        executor.submit(new Runnable() {
            @Override
            public void run() {
                gotOptOutResponseI();
            }
        });
    }

    @Override
    public Context getContext() {
        return attribioConfig.context;
    }

    public void foregroundTimerFired() {
        executor.submit(new Runnable() {
            @Override
            public void run() {
                foregroundTimerFiredI();
            }
        });
    }

    public void backgroundTimerFired() {
        executor.submit(new Runnable() {
            @Override
            public void run() {
                backgroundTimerFiredI();
            }
        });
    }

    @Override
    public void getAdid(OnAdidReadListener callback) {
        if (activityState != null && activityState.adid != null) {
            new Handler(attribioConfig.context.getMainLooper()).post(new Runnable() {
                @Override
                public void run() {
                    callback.onAdidRead(activityState.adid);
                }
            });
        } else {
            if (activityState == null) {
                logger.warn("SDK needs to be initialized before getting adid");
            }
            synchronized (cachedAdidReadCallbacks) {
                cachedAdidReadCallbacks.add(callback);
            }
        }
    }

    @Override
    public void getAdidWithTimeout(long timeoutInMilliSec, OnAdidReadListener callback) {
        if (activityState != null && activityState.adid != null) {
            new Handler(attribioConfig.context.getMainLooper()).post(new Runnable() {
                @Override
                public void run() {
                    callback.onAdidRead(activityState.adid);
                }
            });
        } else {
            if (activityState == null) {
                logger.warn("SDK needs to be initialized before getting adid");
            }

            // adid not found in activity state
            // queue timeout callback for later processing
            queueGetAdidWithTimeout(timeoutInMilliSec, callback, cachedAdidReadTimeoutCallbacks, getContext());
        }
    }

    @Override
    public void getAttribution(OnAttributionReadListener onAttributionReadListener) {
        if (attribution != null) {
            new Handler(attribioConfig.context.getMainLooper()).post(new Runnable() {
                @Override
                public void run() {
                    onAttributionReadListener.onAttributionRead(attribution);
                }
            });
        }else {
            synchronized (cachedAttributionReadCallbacks) {
                cachedAttributionReadCallbacks.add(onAttributionReadListener);
            }
        }
    }

    @Override
    public void getAttributionWithTimeout(long timeoutInMilliSec, OnAttributionReadListener onAttributionReadListener) {
        if (attribution != null) {
            new Handler(attribioConfig.context.getMainLooper()).post(new Runnable() {
                @Override
                public void run() {
                    onAttributionReadListener.onAttributionRead(attribution);
                }
            });
        } else {
            // attribution not found
            // queue timeout callback for later processing
            queueGetAttributionWithTimeout(timeoutInMilliSec, onAttributionReadListener, cachedAttributionReadTimeoutCallbacks, getContext());
        }
    }

    @Override
    public void getThirdPartySharingSettingsWithTimeout(long timeoutInMilliSec, OnThirdPartySharingSettingsReadListener listener) {
        if (thirdPartySharingResult != null) {
            new Handler(attribioConfig.context.getMainLooper()).post(new Runnable() {
                @Override
                public void run() {
                    listener.onThirdPartySharingSettingsRead(thirdPartySharingResult);
                }
            });
        } else {
            // third party sharing settings not found
            // queue timeout callback for later processing
            queueGetThirdPartySharingSettingsWithTimeout(timeoutInMilliSec, listener, cachedThirdPartySharingTimeoutCallbacks, getContext());
        }
    }

    @Override
    public void endFirstSessionDelay() {
        executor.submit(() -> firstSessionDelayManager.endFirstSessionDelayI());
    }

    @Override
    public void setCoppaComplianceInDelay(final boolean isCoppaComplianceEnabled) {
        executor.submit(() -> firstSessionDelayManager.setCoppaComplianceInDelayI(isCoppaComplianceEnabled));;
    }

    @Override
    public void setPlayStoreKidsComplianceInDelay(final boolean isPlayStoreKidsComplianceEnabled) {
        executor.submit(() -> firstSessionDelayManager.setPlayStoreKidsComplianceInDelayI(isPlayStoreKidsComplianceEnabled));;
    }

    @Override
    public void setExternalDeviceIdInDelay(final String externalDeviceId) {
        executor.submit(() -> firstSessionDelayManager.setExternalDeviceIdInDelayI(externalDeviceId));
    }

    @Override
    public InternalState getInternalState() {
        return internalState;
    }

    public static void queueGetAdidWithTimeout(final long timeoutInMilliSec,
                                               final OnAdidReadListener onAdidReadListener,
                                               final ArrayList<AttribioTimeoutCallback> cachedAdidReadTimeoutCallbacks,
                                               final Context context) {
        AttribioTimeoutCallback timeoutCallback = new AttribioTimeoutCallback(onAdidReadListener);

        // cache the callback before starting the timer
        synchronized (cachedAdidReadTimeoutCallbacks) {
            cachedAdidReadTimeoutCallbacks.add(timeoutCallback);
        }

        // set up timeout timer immediately
        TimerOnce timerOnce = new TimerOnce(new Runnable() {
            @Override
            public void run() {
                if (timeoutCallback.getOnAdidReadListener() != null) {
                    // remove callback from array and call callback with null
                    synchronized (cachedAdidReadTimeoutCallbacks) {
                        cachedAdidReadTimeoutCallbacks.remove(timeoutCallback);
                    }
                    new Handler(context.getMainLooper()).post(new Runnable() {
                        @Override
                        public void run() {
                            // if timer elapses, return null (only if callback still exists)
                            OnAdidReadListener onAdidReadListener = timeoutCallback.getOnAdidReadListener();
                            if (onAdidReadListener != null) {
                                onAdidReadListener.onAdidRead(null);
                            }

                            // null callback to call it only once
                            timeoutCallback.setOnAdidReadListener(null);
                        }
                    });
                }
            }
        }, ADID_TIMEOUT_TIMER_NAME);

        timeoutCallback.setTimer(timerOnce);
        timerOnce.startIn(timeoutInMilliSec);
    }

    public static void queueGetAttributionWithTimeout(final long timeoutInMilliSec,
                                                      final OnAttributionReadListener attributionReadListener,
                                                      final ArrayList<AttribioTimeoutCallback> cachedAttributionReadTimeoutCallbacks,
                                                      final Context context) {
        AttribioTimeoutCallback timeoutCallback = new AttribioTimeoutCallback(attributionReadListener);

        // cache the callback before starting the timer
        synchronized (cachedAttributionReadTimeoutCallbacks) {
            cachedAttributionReadTimeoutCallbacks.add(timeoutCallback);
        }

        // set up timeout timer immediately
        TimerOnce timerOnce = new TimerOnce(new Runnable() {
            @Override
            public void run() {
                if (timeoutCallback.getOnAttributionReadListener() != null) {
                    // remove callback from array and call callback with null
                    synchronized (cachedAttributionReadTimeoutCallbacks) {
                        cachedAttributionReadTimeoutCallbacks.remove(timeoutCallback);
                    }
                    new Handler(context.getMainLooper()).post(new Runnable() {
                        @Override
                        public void run() {
                            // if timer elapses, return null (only if callback still exists)
                            OnAttributionReadListener onAttributionReadListener = timeoutCallback.getOnAttributionReadListener();
                            if (onAttributionReadListener != null) {
                                onAttributionReadListener.onAttributionRead(null);
                            }

                            // null callback to call it only once
                            timeoutCallback.setOnAttributionReadListener(null);
                        }
                    });
                }
            }
        }, ATTRIBUTION_TIMEOUT_TIMER_NAME);

        timeoutCallback.setTimer(timerOnce);
        timerOnce.startIn(timeoutInMilliSec);
    }

    public static void queueGetThirdPartySharingSettingsWithTimeout(final long timeoutInMilliSec,
                                                                    final OnThirdPartySharingSettingsReadListener listener,
                                                                    final ArrayList<AttribioTimeoutCallback> cachedThirdPartySharingSettingsReadTimeoutCallbacks,
                                                                    final Context context) {
        AttribioTimeoutCallback timeoutCallback = new AttribioTimeoutCallback(listener);

        // cache the callback before starting the timer
        synchronized (cachedThirdPartySharingSettingsReadTimeoutCallbacks) {
            cachedThirdPartySharingSettingsReadTimeoutCallbacks.add(timeoutCallback);
        }

        // set up timeout timer immediately
        TimerOnce timerOnce = new TimerOnce(new Runnable() {
            @Override
            public void run() {
                if (timeoutCallback.getOnThirdPartySharingSettingsReadListener() != null) {
                    // remove callback from array and call callback with null
                    synchronized (cachedThirdPartySharingSettingsReadTimeoutCallbacks) {
                        cachedThirdPartySharingSettingsReadTimeoutCallbacks.remove(timeoutCallback);
                    }
                    new Handler(context.getMainLooper()).post(new Runnable() {
                        @Override
                        public void run() {
                            // if timer elapses, return null (only if callback still exists)
                            OnThirdPartySharingSettingsReadListener readListener =
                                    timeoutCallback.getOnThirdPartySharingSettingsReadListener();
                            if (readListener != null) {
                                readListener.onThirdPartySharingSettingsRead(null);
                            }

                            // null callback to call it only once
                            timeoutCallback.setOnThirdPartySharingSettingsReadListener(null);
                        }
                    });
                }
            }
        }, TPS_SETTINGS_TIMEOUT_TIMER_NAME);

        timeoutCallback.setTimer(timerOnce);
        timerOnce.startIn(timeoutInMilliSec);
    }

    void initI() {
        SESSION_INTERVAL = AttribioFactory.getSessionInterval();
        SUBSESSION_INTERVAL = AttribioFactory.getSubsessionInterval();
        // get timer values
        FOREGROUND_TIMER_INTERVAL = AttribioFactory.getTimerInterval();
        FOREGROUND_TIMER_START = AttribioFactory.getTimerStart();
        BACKGROUND_TIMER_INTERVAL = AttribioFactory.getTimerInterval();


        if (activityState != null) {
            activityState.setEventDeduplicationIdsMaxSize(attribioConfig.getEventDeduplicationIdsMaxSize());
        }

        if (attribioConfig.startEnabled != null) {
            attribioConfig.preLaunchActions.preLaunchActionsArray.add(new IRunActivityHandler() {
                @Override
                public void run(ActivityHandler activityHandler) {
                    activityHandler.setEnabledI(attribioConfig.startEnabled);
                }
            });
        }

        if (activityState != null) {
            internalState.enabled = activityState.enabled;
            internalState.firstLaunch = false;
        } else {
            internalState.firstLaunch = true; // first launch if activity state is null
        }

        sdkInstallUuid = SdkInstallIdentity.getOrCreate(attribioConfig.context,
                activityState == null ? null : activityState.uuid);
        if (sdkInstallUuid == null) {
            logger.error("Could not persist SDK installation identity");
            internalState.enabled = false;
        }


        deviceInfo = new DeviceInfo(attribioConfig);
        deviceInfo.reloadOtherDeviceInfoParams(attribioConfig, logger);

        // cached deeplink resolution callback
        if (this.cachedDeeplinkResolutionCallback == null) {
            this.cachedDeeplinkResolutionCallback = attribioConfig.cachedDeeplinkResolutionCallback;
        }

        handleAdidCallbackI();
        handleAttributionCallbackI();
        handleThirdPartySharingCallbackI();

        // GDPR
        if (activityState != null) {
            SharedPreferencesManager sharedPreferencesManager = SharedPreferencesManager.getDefaultInstance(getContext());
            if (sharedPreferencesManager.getGdprForgetMe()) {
                gdprForgetMe();
            }
        }

        foregroundTimer = new TimerCycle(
                new Runnable() {
                    @Override
                    public void run() {
                        foregroundTimerFired();
                    }
                }, FOREGROUND_TIMER_START, FOREGROUND_TIMER_INTERVAL, FOREGROUND_TIMER_NAME);

        // create background timer
        if (attribioConfig.isSendingInBackgroundEnabled) {
            logger.info("Send in background configured");

            backgroundTimer = new TimerOnce(new Runnable() {
                @Override
                public void run() {
                    backgroundTimerFired();
                }
            }, BACKGROUND_TIMER_NAME);
        }

        IActivityPackageSender packageHandlerActivitySender =
                new ActivityPackageSender(
                        deviceInfo.clientSdk,
                        CONNECTION_TIMEOUT);
        packageHandler = AttribioFactory.getPackageHandler(
                this,
                attribioConfig.context,
                toSendI(),
                packageHandlerActivitySender);
        deviceInfo.setPlayIdsReadListener(new Runnable() {
            @Override
            public void run() {
                ThreadExecutor currentExecutor = executor;
                if (currentExecutor == null) {
                    return;
                }
                currentExecutor.submit(new Runnable() {
                    @Override
                    public void run() {
                        if (deviceInfo == null || packageHandler == null) {
                            return;
                        }
                        if (activityState != null && !activityState.isGdprForgotten
                                && Util.canReadPlayIds(attribioConfig)) {
                            packageHandler.fillMissingGpsAdId(deviceInfo.playAdId, activityState.uuid,
                                    deviceInfo.playAdIdSource, deviceInfo.playAdIdAttempt,
                                    deviceInfo.isTrackingEnabled);
                        }
                        packageHandler.setIdentifierLookupPending(false,
                                activityState == null ? null : activityState.uuid);
                        packageHandler.sendFirstPackage();
                    }
                });
            }
        });
        if (activityState != null && activityState.isGdprForgotten) {
            deviceInfo.restrictPlayIds();
        }
        // Start the read now so it often ends before the first session is built and the install never waits.
        deviceInfo.reloadPlayIds(attribioConfig);

        preLaunchActionsI(attribioConfig.preLaunchActions.preLaunchActionsArray);

        if (isEnabledI() && !SharedPreferencesManager.getDefaultInstance(getContext()).getGdprForgetMe()
                && (activityState == null || !activityState.isGdprForgotten)) {
            SdkInitializationEvidence.record(attribioConfig, deviceInfo, sdkInstallUuid,
                    activityState != null
                            || SharedPreferencesManager.getDefaultInstance(getContext()).getInstallTracked(),
                    System.currentTimeMillis(), android.os.SystemClock.elapsedRealtime(), packageHandler);
        }
        bootstrapLifecycleI();
    }

    private void handleAttributionCallbackI() {
        synchronized (cachedAttributionReadCallbacks) {
            cachedAttributionReadCallbacks.addAll(attribioConfig.cachedAttributionReadCallbacks);
            attribioConfig.cachedAttributionReadCallbacks.clear();
        }

        synchronized (cachedAttributionReadTimeoutCallbacks) {
            cachedAttributionReadTimeoutCallbacks.addAll(attribioConfig.cachedAttributionReadTimeoutCallbacks);
            attribioConfig.cachedAttributionReadTimeoutCallbacks.clear();
        }

        if (attribution == null) {
            return;
        }

        ArrayList<OnAttributionReadListener> cachedAttributionReadCallbacksCopy = null;
        synchronized (cachedAttributionReadCallbacks) {
            if (! cachedAttributionReadCallbacks.isEmpty()) {
                cachedAttributionReadCallbacksCopy = new ArrayList<>(cachedAttributionReadCallbacks);
                cachedAttributionReadCallbacks.clear();
            }
        }

        // process regular attribution callbacks
        if (cachedAttributionReadCallbacksCopy != null) {
            final AttribioAttribution attributionCopy = attribution;
            ArrayList<OnAttributionReadListener> finalCachedAttributionReadCallbacksCopy = cachedAttributionReadCallbacksCopy;
            new Handler(attribioConfig.context.getMainLooper()).post(new Runnable() {
                @Override
                public void run() {
                    for (OnAttributionReadListener onAttributionReadListener : finalCachedAttributionReadCallbacksCopy) {
                        if (onAttributionReadListener != null) {
                            onAttributionReadListener.onAttributionRead(attributionCopy);
                        }
                    }
                }
            });
        }

        ArrayList<AttribioTimeoutCallback> cachedAttributionReadTimeoutCallbacksCopy = null;
        synchronized (cachedAttributionReadTimeoutCallbacks) {
            if (! cachedAttributionReadTimeoutCallbacks.isEmpty()) {
                cachedAttributionReadTimeoutCallbacksCopy = new ArrayList<>(cachedAttributionReadTimeoutCallbacks);
                cachedAttributionReadTimeoutCallbacks.clear();
            }
        }

        // process timeout attribution callbacks
        if (cachedAttributionReadTimeoutCallbacksCopy != null) {
            final AttribioAttribution attributionCopy = attribution;
            ArrayList<AttribioTimeoutCallback> finalCachedAttributionReadTimeoutCallbacksCopy = cachedAttributionReadTimeoutCallbacksCopy;
            new Handler(attribioConfig.context.getMainLooper()).post(new Runnable() {
                @Override
                public void run() {
                    for (AttribioTimeoutCallback attribioTimeoutCallback : finalCachedAttributionReadTimeoutCallbacksCopy) {
                        if (attribioTimeoutCallback != null) {
                            // cancel any pending timeout
                            TimerOnce timerOnce = attribioTimeoutCallback.getTimeoutTimer();
                            if (timerOnce != null) {
                                timerOnce.cancel();
                            }
                            OnAttributionReadListener onAttributionReadListener = attribioTimeoutCallback.getOnAttributionReadListener();
                            if (onAttributionReadListener != null) {
                                onAttributionReadListener.onAttributionRead(attributionCopy);
                            }

                            // null callback to call it only once
                            attribioTimeoutCallback.setOnAttributionReadListener(null);
                        }
                    }
                }
            });
        }
    }

    private void handleAdidCallbackI() {
        synchronized (cachedAdidReadCallbacks) {
            cachedAdidReadCallbacks.addAll(attribioConfig.cachedAdidReadCallbacks);
            attribioConfig.cachedAdidReadCallbacks.clear();
        }

        synchronized (cachedAdidReadTimeoutCallbacks) {
            cachedAdidReadTimeoutCallbacks.addAll(attribioConfig.cachedAdidReadTimeoutCallbacks);
            attribioConfig.cachedAdidReadTimeoutCallbacks.clear();
        }

        if (activityState == null || activityState.adid == null) {
            return;
        }

        ArrayList<OnAdidReadListener> cachedAdidReadCallbacksCopy = null;
        synchronized (cachedAdidReadCallbacks) {
            if (! cachedAdidReadCallbacks.isEmpty()) {
                cachedAdidReadCallbacksCopy = new ArrayList<>(cachedAdidReadCallbacks);
                cachedAdidReadCallbacks.clear();
            }
        }

        // process regular adid callbacks
        if (cachedAdidReadCallbacksCopy != null) {
            final String adidCopy = activityState.adid;
            ArrayList<OnAdidReadListener> finalCachedAdidReadCallbacksCopy = cachedAdidReadCallbacksCopy;
            new Handler(attribioConfig.context.getMainLooper()).post(new Runnable() {
                @Override
                public void run() {
                    for (OnAdidReadListener onAdidReadListener : finalCachedAdidReadCallbacksCopy) {
                        if (onAdidReadListener != null) {
                            onAdidReadListener.onAdidRead(adidCopy);
                        }
                    }
                }
            });
        }


        ArrayList<AttribioTimeoutCallback> cachedAdidReadTimeoutCallbacksCopy = null;
        synchronized (cachedAdidReadTimeoutCallbacks) {
            if (! cachedAdidReadTimeoutCallbacks.isEmpty()) {
                cachedAdidReadTimeoutCallbacksCopy = new ArrayList<>(cachedAdidReadTimeoutCallbacks);
                cachedAdidReadTimeoutCallbacks.clear();
            }
        }

        // process timeout adid callbacks
        if (cachedAdidReadTimeoutCallbacksCopy != null) {
            final String adidCopy = activityState.adid;
            ArrayList<AttribioTimeoutCallback> finalCachedAdidReadTimeoutCallbacksCopy = cachedAdidReadTimeoutCallbacksCopy;
            new Handler(attribioConfig.context.getMainLooper()).post(new Runnable() {
                @Override
                public void run() {
                    for (AttribioTimeoutCallback attribioTimeoutCallback : finalCachedAdidReadTimeoutCallbacksCopy) {
                        if (attribioTimeoutCallback != null) {
                            // cancel any pending timeout
                            TimerOnce timerOnce = attribioTimeoutCallback.getTimeoutTimer();
                            if (timerOnce != null) {
                                timerOnce.cancel();
                            }
                            OnAdidReadListener onAdidReadListener = attribioTimeoutCallback.getOnAdidReadListener();
                            if (onAdidReadListener != null) {
                                onAdidReadListener.onAdidRead(adidCopy);
                            }

                            // null callback to call it only once
                            attribioTimeoutCallback.setOnAdidReadListener(null);
                        }
                    }
                }
            });
        }
    }

    private void handleThirdPartySharingCallbackI() {
        synchronized (cachedThirdPartySharingTimeoutCallbacks) {
            cachedThirdPartySharingTimeoutCallbacks.addAll(attribioConfig.cachedThirdPartySharingTimeoutCallbacks);
            attribioConfig.cachedThirdPartySharingTimeoutCallbacks.clear();
        }

        if (thirdPartySharingResult == null) {
            return;
        }

        ArrayList<AttribioTimeoutCallback> cachedThirdPartySharingTimeoutCallbacksCopy = null;
        synchronized (cachedThirdPartySharingTimeoutCallbacks) {
            if (! cachedThirdPartySharingTimeoutCallbacks.isEmpty()) {
                cachedThirdPartySharingTimeoutCallbacksCopy = new ArrayList<>(cachedThirdPartySharingTimeoutCallbacks);
                cachedThirdPartySharingTimeoutCallbacks.clear();
            }
        }

        // process third party sharing callbacks
        if (cachedThirdPartySharingTimeoutCallbacksCopy != null) {
            final AttribioThirdPartySharingResult thirdPartySharingResultCopy = thirdPartySharingResult;
            ArrayList<AttribioTimeoutCallback> finalCachedThirdPartySharingTimeoutCallbacksCopy = cachedThirdPartySharingTimeoutCallbacksCopy;
            new Handler(attribioConfig.context.getMainLooper()).post(new Runnable() {
                @Override
                public void run() {
                    for (AttribioTimeoutCallback attribioTimeoutCallback : finalCachedThirdPartySharingTimeoutCallbacksCopy) {
                        if (attribioTimeoutCallback != null) {
                            // cancel any pending timeout
                            TimerOnce timerOnce = attribioTimeoutCallback.getTimeoutTimer();
                            if (timerOnce != null) {
                                timerOnce.cancel();
                            }
                            OnThirdPartySharingSettingsReadListener listener = attribioTimeoutCallback.getOnThirdPartySharingSettingsReadListener();
                            if (listener != null) {
                                listener.onThirdPartySharingSettingsRead(thirdPartySharingResultCopy);
                            }

                            // null callback to call it only once
                            attribioTimeoutCallback.setOnThirdPartySharingSettingsReadListener(null);
                        }
                    }
                }
            });
        }
    }

    private void bootstrapLifecycleI() {
        this.systemLifecycle = SystemLifecycle.getSingletonInstance();

        for (@NonNull final String message : systemLifecycle.logMessageList) {
            logger.debug("Lifecycle: %s", message);
        }

        systemLifecycle.attachAndReplayCallback(this, !AttribioFactory.isSystemLifecycleBootstrapIgnored());
    }

    private void preLaunchActionsI(List<IRunActivityHandler> preLaunchActionsArray) {
        if (preLaunchActionsArray == null) {
            return;
        }

        for (IRunActivityHandler preLaunchAction : preLaunchActionsArray) {
            preLaunchAction.run(this);
        }
    }

    private void startI() {
        // check if it's the first sdk start
        if (activityState == null) {
            startFirstSessionI();
            return;
        }

        // it shouldn't start if it was disabled after a first session
        if (!activityState.enabled) {
            return;
        }

        if (!activityState.isGdprForgotten) {
            deviceInfo.retryPlayIdsAtForeground(attribioConfig);
        }

        updateHandlersStatusAndSendI();


        processSessionI();


        processCachedDeeplinkI();
    }

    private void startFirstSessionI() {
        if (sdkInstallUuid == null) return;
        activityState = new ActivityState();
        activityState.uuid = sdkInstallUuid;
        //internalState.firstSdkStart = true;

        activityState.setEventDeduplicationIdsMaxSize(attribioConfig.getEventDeduplicationIdsMaxSize());

        // still update handlers status
        updateHandlersStatusAndSendI();

        long now = observedTimeMillisI();

        SharedPreferencesManager sharedPreferencesManager = SharedPreferencesManager.getDefaultInstance(getContext());
        // activityState.isGdprForgotten = sharedPreferencesManager.getGdprForgetMe();

        // track the first session package only if it's enabled
        if (internalState.isEnabled()) {
            if (sharedPreferencesManager.getGdprForgetMe()) {
                gdprForgetMeI();
            } else {
                activityState.sessionCount = 1; // this is the first session
                transferFirstSessionPackageI(now);
            }
        }

        activityState.resetSessionAttributes(now);
        lastActivityElapsedRealtimeMillis = observedElapsedRealtimeMillisI();
        activityState.enabled = internalState.isEnabled();

        writeActivityStateI();
        sharedPreferencesManager.removePushToken();
        sharedPreferencesManager.removeGdprForgetMe();

        // check for cached deeplinks
        processCachedDeeplinkI();

        // don't check attribution right after first sdk start
    }

    private void processSessionI() {
        if (activityState.isGdprForgotten) {
            return;
        }

        long now = observedTimeMillisI();

        long lastInterval = activityIntervalI(now);

        if (lastInterval < 0) {
            logger.error(TIME_TRAVEL);
            activityState.lastActivity = now;
            lastActivityElapsedRealtimeMillis = observedElapsedRealtimeMillisI();
            writeActivityStateI();
            return;
        }

        // new session
        if (lastInterval > SESSION_INTERVAL) {
            trackNewSessionI(now);
            return;
        }

        // new subsession
        if (lastInterval > SUBSESSION_INTERVAL) {
            activityState.subsessionCount++;
            activityState.sessionLength += lastInterval;
            activityState.lastActivity = now;
            lastActivityElapsedRealtimeMillis = observedElapsedRealtimeMillisI();
            logger.verbose("Started subsession %d of session %d",
                    activityState.subsessionCount,
                    activityState.sessionCount);
            writeActivityStateI();
            return;
        }

        logger.verbose("Time span since last activity too short for a new subsession");
    }

    private void trackNewSessionI(final long now) {
        long lastInterval = activityIntervalI(now);

        activityState.sessionCount++;
        activityState.lastInterval = lastInterval;
        // the first session's first event is the first app open, later sessions only send page views
        nextPageViewFirstInSession = activityState.sessionCount > 1;
        // a new session must send a page view even if the same activity is still open
        lastAutoTrackedPageName = null;

        activityState.resetSessionAttributes(now);
        lastActivityElapsedRealtimeMillis = observedElapsedRealtimeMillisI();
        writeActivityStateI();
    }

    private void processCachedDeeplinkI() {
        if (!checkActivityStateI(activityState)) {
            return;
        }

        SharedPreferencesManager sharedPreferencesManager = SharedPreferencesManager.getDefaultInstance(getContext());
        String cachedDeeplinkUrl = sharedPreferencesManager.getDeeplinkUrl();
        String cachedDeeplinkReferrer = sharedPreferencesManager.getDeeplinkReferrer();
        long cachedDeeplinkClickTime = sharedPreferencesManager.getDeeplinkClickTime();

        if (cachedDeeplinkUrl == null) {
            return;
        }
        if (cachedDeeplinkClickTime == -1) {
            return;
        }

        AttribioDeeplink deeplink = new AttribioDeeplink(Uri.parse(cachedDeeplinkUrl));
        if (cachedDeeplinkReferrer != null) {
            deeplink.setReferrer(Uri.parse(cachedDeeplinkReferrer));
        }
        processDeeplink(deeplink, cachedDeeplinkClickTime);

        sharedPreferencesManager.removeDeeplink();
    }

    private void endI() {
        // pause sending if it's not allowed to send
        if (!toSendI()) {
            pauseSendingI();
        }

        if (updateActivityStateI(observedTimeMillisI())) {
            writeActivityStateI();
        }
    }

    // Returning to the same activity inside a session (e.g. from background) is not a new page, so
    // only a changed activity is sent. Manual trackPageView calls don't update or check this.
    static boolean isNewAutoTrackedPage(final String activityClassName,
                                        final String lastAutoTrackedPageName) {
        return !activityClassName.equals(lastAutoTrackedPageName);
    }

    private void autoTrackPageViewI(final String activityClassName) {
        if (!isNewAutoTrackedPage(activityClassName, lastAutoTrackedPageName)) return;
        lastAutoTrackedPageName = activityClassName;
        trackPageViewI(activityClassName);
    }

    private void trackPageViewI(final String pageName) {
        if (!checkActivityStateI(activityState)) return;
        if (!isEnabledI()) return;
        if (activityState.isGdprForgotten) return;
        if (pageName == null || pageName.isEmpty()) {
            logger.error("Page name missing");
            return;
        }

        PackageBuilder pageViewBuilder = new PackageBuilder(
          attribioConfig, deviceInfo, activityState,
          observedTimeMillisI());
        pageViewBuilder.sdkInstallId = sdkInstallUuid;
        pageViewBuilder.createdElapsedRealtimeMillis = observedElapsedRealtimeMillisI();
        packageHandler.addPackage(
          pageViewBuilder.buildPageViewPackage(pageName, nextPageViewFirstInSession));
        nextPageViewFirstInSession = false;
        packageHandler.sendFirstPackage();
    }

    private void trackCustomEventI(final String eventId) {
        if (!checkActivityStateI(activityState)) return;
        if (!isEnabledI()) return;
        if (activityState.isGdprForgotten) return;
        if (eventId == null || eventId.isEmpty()) {
            logger.error("Custom event id missing");
            return;
        }

        PackageBuilder customEventBuilder = new PackageBuilder(
          attribioConfig, deviceInfo, activityState,
          System.currentTimeMillis());
        customEventBuilder.sdkInstallId = sdkInstallUuid;
        customEventBuilder.createdElapsedRealtimeMillis = observedElapsedRealtimeMillisI();
        packageHandler.addPackage(customEventBuilder.buildCustomEventPackage(eventId));
        packageHandler.sendFirstPackage();
    }

    /** Queues an analytics event package and starts sending it. */
    private void trackAnalyticsEventI(final String tagId, final Map<String, String> fields) {
        if (!checkActivityStateI(activityState)) return;
        if (!isEnabledI()) return;
        if (activityState.isGdprForgotten) return;
        if (tagId == null || tagId.isEmpty()) {
            logger.error("Analytics event tag id missing");
            return;
        }

        PackageBuilder analyticsEventBuilder = new PackageBuilder(
          attribioConfig, deviceInfo, activityState,
          System.currentTimeMillis());
        analyticsEventBuilder.sdkInstallId = sdkInstallUuid;
        analyticsEventBuilder.createdElapsedRealtimeMillis = observedElapsedRealtimeMillisI();
        packageHandler.addPackage(analyticsEventBuilder.buildAnalyticsEventPackage(tagId, fields));
        packageHandler.sendFirstPackage();
    }

    private void launchSessionResponseTasksI(SessionResponseData sessionResponseData) {
        logger.debug("Launching SessionResponse tasks");

        // try to update adid from response
        updateAdidI(sessionResponseData.adid);

        // use the same handler to ensure that all tasks are executed sequentially
        Handler handler = new Handler(attribioConfig.context.getMainLooper());

        // try to update the attribution
        boolean attributionUpdated = updateAttributionI(sessionResponseData.attribution);

        // if attribution changed, launch attribution changed delegate
        if (attributionUpdated) {
            launchAttributionListenerI(handler);
        }

        // mark install as tracked on success
        if (sessionResponseData.success) {
            SharedPreferencesManager.getDefaultInstance(getContext()).setInstallTracked();
        }

        // launch Session tracking listener if available
        launchSessionResponseListenerI(sessionResponseData, handler);

        // if there is any, try to launch the deeplink
        prepareDeeplinkI(sessionResponseData.deeplink, handler);

        // mark session response has proccessed
        internalState.sessionResponseProcessed = true;
    }

    private void launchSessionResponseListenerI(final SessionResponseData sessionResponseData, Handler handler) {
        // success callback
        if (sessionResponseData.success && attribioConfig.onSessionTrackingSucceededListener != null) {
            logger.debug("Launching success session tracking listener");
            // add it to the handler queue
            Runnable runnable = new Runnable() {
                @Override
                public void run() {
                    if (attribioConfig == null) {
                        return;
                    }
                    if (attribioConfig.onSessionTrackingSucceededListener == null) {
                        return;
                    }
                    attribioConfig.onSessionTrackingSucceededListener.onSessionTrackingSucceeded(sessionResponseData.getSuccessResponseData());
                }
            };
            handler.post(runnable);

            return;
        }
        // failure callback
        if (!sessionResponseData.success && attribioConfig.onSessionTrackingFailedListener != null) {
            logger.debug("Launching failed session tracking listener");
            // add it to the handler queue
            Runnable runnable = new Runnable() {
                @Override
                public void run() {
                    if (attribioConfig == null) {
                        return;
                    }
                    if (attribioConfig.onSessionTrackingFailedListener == null) {
                        return;
                    }
                    attribioConfig.onSessionTrackingFailedListener.onSessionTrackingFailed(sessionResponseData.getFailureResponseData());
                }
            };
            handler.post(runnable);

            return;
        }
    }

    private void launchAttributionListenerI(Handler handler) {
        if (attribioConfig.onAttributionChangedListener == null) {
            return;
        }
        // add it to the handler queue
        Runnable runnable = new Runnable() {
            @Override
            public void run() {
                if (attribioConfig == null) {
                    return;
                }
                if (attribioConfig.onAttributionChangedListener == null) {
                    return;
                }
                attribioConfig.onAttributionChangedListener.onAttributionChanged(attribution);
            }
        };
        handler.post(runnable);
    }

    private void launchThirdPartySharingSettingsChangedListenerI(Handler handler) {
        if (attribioConfig.onThirdPartySharingSettingsChangedListener == null) {
            return;
        }
        // add it to the handler queue
        Runnable runnable = new Runnable() {
            @Override
            public void run() {
                if (attribioConfig == null) {
                    return;
                }
                if (attribioConfig.onThirdPartySharingSettingsChangedListener == null) {
                    return;
                }
                attribioConfig.onThirdPartySharingSettingsChangedListener.onThirdPartySharingSettingsChanged(thirdPartySharingResult);
            }
        };
        handler.post(runnable);
    }

    private void processRemoteTriggersI(ResponseData responseData) {
        // process remote triggers independently from other response processing
        if (responseData.jsonResponse == null) {
            return;
        }

        JSONArray remoteTriggers = responseData.jsonResponse.optJSONArray("remote_triggers");

        if (remoteTriggers == null) {
            return;
        }

        if (remoteTriggers.length() == 0) {
            return;
        }

        if (attribioConfig.onRemoteTriggerListener == null) {
            return;
        }

        // process each remote trigger in order
        for (int i = 0; i < remoteTriggers.length(); i++) {
            JSONObject remoteTrigger = remoteTriggers.optJSONObject(i);
            if (remoteTrigger == null) {
                logger.warn("Invalid remote trigger item, skipping");
                continue;
            }

            String label = remoteTrigger.optString("label");
            if (label.isEmpty()) {
                logger.warn("Remote trigger missing or invalid label, skipping");
                continue;
            }

            JSONObject payload = remoteTrigger.optJSONObject("payload");
            if (payload == null) {
                logger.warn("Remote trigger missing or invalid payload, skipping");
                continue;
            }

            final AttribioRemoteTrigger attribioRemoteTrigger = new AttribioRemoteTrigger(label, payload);
            Handler handler = new Handler(attribioConfig.context.getMainLooper());
            Runnable runnable = new Runnable() {
                @Override
                public void run() {
                    if (attribioConfig.onRemoteTriggerListener != null) {
                        attribioConfig.onRemoteTriggerListener.onRemoteTrigger(attribioRemoteTrigger);
                    }
                }
            };
            handler.post(runnable);
        }
    }

    private void launchThirdPartySharingResponseTasksI(final ThirdPartySharingResponseData thirdPartySharingResponseData) {
        if (thirdPartySharingResponseData.jsonResponse == null) {
            return;
        }

        final JSONObject tpsSettingsJson = thirdPartySharingResponseData.jsonResponse.optJSONObject("third_party_sharing");

        if (tpsSettingsJson == null) {
            // nothing to update
            return;
        }

        String tpsSettingsJsonString = tpsSettingsJson.toString();

        boolean thirdPartySharingSettingsChanged =
                updateThirdPartySharingSettingsI(new AttribioThirdPartySharingResult(tpsSettingsJsonString));

        // if third party sharing settings changed, launch third party sharing settings changed delegate
        if (thirdPartySharingSettingsChanged) {
            Handler handler = new Handler(attribioConfig.context.getMainLooper());
            launchThirdPartySharingSettingsChangedListenerI(handler);
        }
    }

    private void prepareDeeplinkI(final Uri deeplink, final Handler handler) {
        if (deeplink == null) {
            return;
        }

        logger.info("Deferred deeplink received (%s)", deeplink);

        final Intent deeplinkIntent = createDeeplinkIntentI(deeplink);

        Runnable runnable = new Runnable() {
            @Override
            public void run() {
                if (attribioConfig == null) {
                    return;
                }
                boolean toLaunchDeeplink = true;
                if (attribioConfig.onDeferredDeeplinkResponseListener != null) {
                    toLaunchDeeplink = attribioConfig.onDeferredDeeplinkResponseListener.launchReceivedDeeplink(deeplink);
                }
                if (toLaunchDeeplink) {
                    launchDeeplinkMain(deeplinkIntent, deeplink);
                }
            }
        };
        handler.post(runnable);
    }

    private Intent createDeeplinkIntentI(Uri deeplink) {
        Intent mapIntent;
        mapIntent = new Intent(Intent.ACTION_VIEW, deeplink);
        mapIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        mapIntent.setPackage(attribioConfig.context.getPackageName());
        return mapIntent;
    }

    private void launchDeeplinkMain(Intent deeplinkIntent, Uri deeplink) {
        // Verify it resolves
        PackageManager packageManager = attribioConfig.context.getPackageManager();
        List<ResolveInfo> activities = packageManager.queryIntentActivities(deeplinkIntent, 0);
        boolean isIntentSafe = activities.size() > 0;

        // Start an activity if it's safe
        if (!isIntentSafe) {
            logger.error("Unable to open deferred deeplink (%s)", deeplink);
            return;
        }

        // add it to the handler queue
        logger.info("Open deferred deeplink (%s)", deeplink);
        attribioConfig.context.startActivity(deeplinkIntent);
    }

    private void setEnabledI(boolean enabled) {
        // compare with the saved or internal state
        if (!hasChangedStateI(this.isEnabledI(), enabled,
                "Attribio already enabled", "Attribio already disabled")) {
            return;
        }

        if (enabled) {
            if (activityState != null && activityState.isGdprForgotten) {
                logger.error("Re-enabling SDK not possible for forgotten user");
                return;
            }
        }

        // save new enabled state in internal state
        internalState.enabled = enabled;

        if (activityState == null) {
            updateStatusI(!enabled,
                    "Handlers will start as paused due to the SDK being disabled",
                    "Handlers will still start as paused",
                    "Handlers will start as active due to the SDK being enabled");
            return;
        }

        activityState.enabled = enabled;
        writeActivityStateI();

        if (enabled) {
            SharedPreferencesManager sharedPreferencesManager = SharedPreferencesManager.getDefaultInstance(getContext());

            if (sharedPreferencesManager.getGdprForgetMe()) {
                gdprForgetMeI();
            }

            // check if install was tracked
            if (!sharedPreferencesManager.getInstallTracked()) {
                logger.debug("Detected that install was not tracked at enable time");
                long now = System.currentTimeMillis();
                trackNewSessionI(now);
            }
        }

        updateStatusI(!enabled,
                "Pausing handlers due to SDK being disabled",
                "Handlers remain paused",
                "Resuming handlers due to SDK being enabled");
    }

    private void setOfflineModeI(boolean offline) {
        // compare with the internal state
        if (!hasChangedStateI(internalState.isOffline(), offline,
                "Attribio already in offline mode",
                "Attribio already in online mode")) {
            return;
        }

        internalState.offline = offline;

        if (activityState == null) {
            updateStatusI(offline,
                    "Handlers will start paused due to SDK being offline",
                    "Handlers will still start as paused",
                    "Handlers will start as active due to SDK being online");
            return;
        }

        updateStatusI(offline,
                "Pausing handlers to put SDK offline mode",
                "Handlers remain paused",
                "Resuming handlers to put SDK in online mode");

    }

    private boolean hasChangedStateI(boolean previousState, boolean newState,
                                     String trueMessage, String falseMessage)
    {
        if (previousState != newState) {
            return true;
        }

        if (previousState) {
            logger.debug(trueMessage);
        } else {
            logger.debug(falseMessage);
        }

        return false;
    }

    private void updateStatusI(boolean pausingState, String pausingMessage,
                               String remainsPausedMessage, String unPausingMessage)
    {
        // it is changing from an active state to a pause state
        if (pausingState) {
            logger.info(pausingMessage);
        }
        // check if it's remaining in a pause state
        else if (pausedI()) {
            logger.info(remainsPausedMessage);
        } else {
            // it is changing from a pause state to an active state
            logger.info(unPausingMessage);
        }

        updateHandlersStatusAndSendI();
    }

    private void processDeeplinkI(AttribioDeeplink deeplink, long clickTime) {
        if (!isEnabledI()) {
            return;
        }
        if (deeplink == null) {
            return;
        }

        if (Util.isUrlFilteredOut(deeplink.getUrl())) {
            if (deeplink.getUrl() != null) {
                logger.debug("Deeplink (" + deeplink.getUrl().toString() + ") processing skipped");
            }
            return;
        }

        if (Util.isUrlWithTrackerQueryParam(deeplink.getUrl())) {
            final String resolvedLink = deeplink.getUrl().toString();
            Handler handler = new Handler(attribioConfig.context.getMainLooper());
            OnDeeplinkResolvedListener onDeeplinkResolvedListener = cachedDeeplinkResolutionCallback;
            cachedDeeplinkResolutionCallback = null;
            if (onDeeplinkResolvedListener != null) {
                Runnable runnable = new Runnable() {
                    @Override
                    public void run() {
                        onDeeplinkResolvedListener.onDeeplinkResolved(resolvedLink);
                    }
                };
                handler.post(runnable);
            }
        }
    }

    private void updateHandlersStatusAndSendI() {
        // check if it should stop sending
        if (!toSendI()) {
            pauseSendingI();
            return;
        }

        resumeSendingI();

        // try to send
        packageHandler.sendFirstPackage();
    }

    private void pauseSendingI() {
        packageHandler.pauseSending();
    }

    private void resumeSendingI() {
        packageHandler.resumeSending();
    }

    private boolean updateActivityStateI(long now) {
        if (!checkActivityStateI(activityState)) { return false; }

        long lastInterval = activityIntervalI(now);

        // ignore late updates
        if (lastInterval > SESSION_INTERVAL) {
            return false;
        }
        activityState.lastActivity = now;
        lastActivityElapsedRealtimeMillis = observedElapsedRealtimeMillisI();

        if (lastInterval < 0) {
            logger.error(TIME_TRAVEL);
        } else {
            activityState.sessionLength += lastInterval;
            activityState.timeSpent += lastInterval;
        }
        return true;
    }

    public static boolean deleteActivityState(Context context) {
        return context.deleteFile(ACTIVITY_STATE_FILENAME);
    }

    public static boolean deleteAttribution(Context context) {
        return context.deleteFile(ATTRIBUTION_FILENAME);
    }

    public static boolean deleteEventMetadata(Context context) {
        return context.deleteFile(EVENT_METADATA_FILENAME);
    }

    public static boolean deleteGlobalCallbackParameters(Context context) {
        return context.deleteFile(GLOBAL_CALLBACK_PARAMETERS_FILENAME);
    }

    public static boolean deleteGlobalPartnerParameters(Context context) {
        return context.deleteFile(GLOBAL_PARTNER_PARAMETERS_FILENAME);
    }

    // Persist the first open before lookup, and let the queue own its bounded upload grace.
    private void transferFirstSessionPackageI(long now) {
        PackageBuilder builder = new PackageBuilder(
          attribioConfig, deviceInfo, activityState, now);
        if (lifecycleEvent != null && lifecycleEvent.activityClassName != null) {
            builder.sessionPageName = lifecycleEvent.activityClassName;
        }
        builder.sdkInstallId = sdkInstallUuid;
        builder.createdElapsedRealtimeMillis = observedElapsedRealtimeMillisI();
        builder.skipPlayIdsRead = true;
        ActivityPackage firstSessionPackage = builder.buildSessionPackage();
        boolean waitForInitialId = deviceInfo.shouldWaitForInitialPlayIds(attribioConfig);
        if (waitForInitialId) {
            // The read's listener releases the package as soon as the read ends. Startup replay keeps the event
            // time, so the cap counts from now rather than from the replayed open.
            firstSessionPackage.setIdentifierGraceDeadlineMillis(
                    System.currentTimeMillis() + INITIAL_ID_UPLOAD_CAP_MILLIS);
        }
        packageHandler.setIdentifierLookupPending(waitForInitialId, activityState.uuid);
        packageHandler.addPackage(firstSessionPackage);
        deviceInfo.reloadPlayIds(attribioConfig);
        if (!deviceInfo.isInitialPlayIdsReadPending()) {
            // Events held before this first foreground may predate the read, and its listener skips them while
            // no session exists. Fill them from the finished read before they are released.
            packageHandler.fillMissingGpsAdId(deviceInfo.playAdId, activityState.uuid,
                    deviceInfo.playAdIdSource, deviceInfo.playAdIdAttempt, deviceInfo.isTrackingEnabled);
            packageHandler.setIdentifierLookupPending(false, activityState.uuid);
        }
        packageHandler.sendFirstPackage();
    }

    private void startForegroundTimerI() {
        // don't start the timer if it's disabled
        if (!isEnabledI()) {
            return;
        }

        foregroundTimer.start();
    }

    private void stopForegroundTimerI() {
        foregroundTimer.suspend();
    }

    private void foregroundTimerFiredI() {
        // stop the timer cycle if it's disabled
        if (!isEnabledI()) {
            stopForegroundTimerI();
            return;
        }

        if (toSendI()) {
            packageHandler.sendFirstPackage();
        }

        if (updateActivityStateI(System.currentTimeMillis())) {
            writeActivityStateI();
        }
    }

    private void startBackgroundTimerI() {
        if (backgroundTimer == null) {
            return;
        }

        // check if it can send in the background
        if (!toSendI()) {
            return;
        }

        // background timer already started
        if (backgroundTimer.getFireIn() > 0) {
            return;
        }

        backgroundTimer.startIn(BACKGROUND_TIMER_INTERVAL);
    }

    private void stopBackgroundTimerI() {
        if (backgroundTimer == null) {
            return;
        }

        backgroundTimer.cancel();
    }

    private void backgroundTimerFiredI() {
        if (toSendI()) {
            packageHandler.sendFirstPackage();
        }
    }

    private void gdprForgetMeI() {
        if (!checkActivityStateI(activityState)) { return; }
        if (!isEnabledI()) { return; }
        if (activityState.isGdprForgotten) { return; }

        activityState.isGdprForgotten = true;
        deviceInfo.restrictPlayIds();
        writeActivityStateI();

        // If GDPR choice was cached, remove it.
        SharedPreferencesManager.getDefaultInstance(getContext()).removeGdprForgetMe();
    }

    private void gotOptOutResponseI() {
        activityState.isGdprForgotten = true;
        deviceInfo.restrictPlayIds();
        writeActivityStateI();

        packageHandler.flush();
        setEnabledI(false);
    }

    private void readActivityStateI(Context context) {
        try {
            activityState = Util.readObject(context, ACTIVITY_STATE_FILENAME, ACTIVITY_STATE_NAME, ActivityState.class);
        } catch (Exception e) {
            logger.error("Failed to read %s file (%s)", ACTIVITY_STATE_NAME, e.getMessage());
            activityState = null;
        }
    }

    private void readAttributionI(Context context) {
        try {
            attribution = Util.readObject(context, ATTRIBUTION_FILENAME, ATTRIBUTION_NAME, AttribioAttribution.class);
        } catch (Exception e) {
            logger.error("Failed to read %s file (%s)", ATTRIBUTION_NAME, e.getMessage());
            attribution = null;
        }
    }

    private void readThirdPartySharingResultI(final Context context) {
        thirdPartySharingResult = SharedPreferencesManager.getDefaultInstance(context).getThirdPartySharingResult();
    }

    private void writeActivityStateI() {
        synchronized (ActivityState.class) {
            if (activityState == null) {
                return;
            }
            Util.writeObject(activityState, attribioConfig.context, ACTIVITY_STATE_FILENAME, ACTIVITY_STATE_NAME);
        }
    }

    private void teardownActivityStateS() {
        synchronized (ActivityState.class) {
            if (activityState == null) {
                return;
            }
            activityState = null;
        }
    }

    private void writeAttributionI() {
        synchronized (AttribioAttribution.class) {
            if (attribution == null) {
                return;
            }
            Util.writeObject(attribution, attribioConfig.context, ATTRIBUTION_FILENAME, ATTRIBUTION_NAME);
        }
    }

    private void teardownAttributionS() {
        synchronized (AttribioAttribution.class) {
            if (attribution == null) {
                return;
            }
            attribution = null;
        }
    }

    private boolean checkActivityStateI(ActivityState activityState) {
        if (activityState == null) {
            logger.error("Sdk did not yet start");
            return false;
        }
        return true;
    }

    private boolean pausedI() {
        return internalState.isOffline() || !isEnabledI();
    }

    private boolean toSendI() {
        // don't send when it's paused
        if (pausedI()) {
            return false;
        }

        // has the option to send in the background -> is to send
        if (attribioConfig.isSendingInBackgroundEnabled) {
            return true;
        }

        // doesn't have the option -> depends on being on the background/foreground
        return internalState.isInForeground();
    }

}

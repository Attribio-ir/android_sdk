package com.attribio.sdk;

import android.content.Context;
import android.util.AtomicFile;

import com.attribio.sdk.network.IActivityPackageSender;
import com.attribio.sdk.scheduler.SingleThreadCachedScheduler;
import com.attribio.sdk.scheduler.ThreadScheduler;

import java.io.File;
import java.io.FileOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;


// persistent
public class PackageHandler implements IPackageHandler,
        IActivityPackageSender.ResponseDataCallbackSubscriber
{
    private static final String PACKAGE_QUEUE_FILENAME = "YektanetIoPackageQueue";
    static final String WAIT_FOR_FOREGROUND = "_sdk_wait_for_foreground";

    private ThreadScheduler scheduler;
    private IActivityPackageSender activityPackageSender;
    private WeakReference<IActivityHandler> activityHandlerWeakRef;
    private List<ActivityPackage> packageQueue;
    private ActivityPackage inFlightPackage;
    private volatile boolean paused;
    private Context context;
    // The handler of the running SDK, for PackageQueueWorker; set once the persisted queue is read.
    private static volatile PackageHandler instance;
    enum QueueState { EMPTY, READY, WAITING, PAUSED, DEFERRED }
    private volatile QueueState queueState = QueueState.EMPTY;
    private volatile long nextAttemptAtMillis;
    private long scheduledWakeAtMillis;
    private ILogger logger;
    private BackoffStrategy backoffStrategy;
    private BackoffStrategy backoffStrategyForInstallSession;
    private double totalWaitTimeSeconds;

    @Override
    public void teardown() {
        logger.verbose("PackageHandler teardown");
        if (instance == this) {
            instance = null;
        }
        if (scheduler != null) {
            scheduler.teardown();
        }
        if (activityHandlerWeakRef != null) {
            activityHandlerWeakRef.clear();
        }
        if (packageQueue != null) {
            packageQueue.clear();
        }
        scheduler = null;
        activityHandlerWeakRef = null;
        packageQueue = null;
        inFlightPackage = null;
        context = null;
        logger = null;
        backoffStrategy = null;
    }

    static void deleteState(Context context) {
        deletePackageQueue(context);
    }

    public PackageHandler(IActivityHandler activityHandler,
                          Context context,
                          boolean startsSending,
                          IActivityPackageSender packageHandlerActivityPackageSender)
    {
        this.scheduler = new SingleThreadCachedScheduler("PackageHandler");
        this.logger = AttribioFactory.getLogger();
        this.backoffStrategy = AttribioFactory.getPackageHandlerBackoffStrategy();
        this.backoffStrategyForInstallSession = AttribioFactory.getInstallSessionBackoffStrategy();
        this.totalWaitTimeSeconds = 0.0;

        init(activityHandler, context, startsSending, packageHandlerActivityPackageSender);

        scheduler.submit(new Runnable() {
            @Override
            public void run() {
                initI();
            }
        });
    }

    @Override
    public void init(IActivityHandler activityHandler,
                     Context context,
                     boolean startsSending,
                     IActivityPackageSender packageHandlerActivityPackageSender)
    {
        this.activityHandlerWeakRef = new WeakReference<IActivityHandler>(activityHandler);
        this.context = context;
        this.paused = !startsSending;
        this.activityPackageSender = packageHandlerActivityPackageSender;
    }

    // Add a package without requiring callers to wait on disk IO.
    @Override
    public void addPackage(final ActivityPackage activityPackage) {
        addPackage(activityPackage, null);
    }

    /** Admits a snapshot and acknowledges it only after the queue write succeeds. */
    @Override
    public void addPackage(final ActivityPackage activityPackage, final Runnable onPersisted) {
        scheduler.submit(() -> {
            String eventId = activityPackage.getParameters().get("sdk_event_id");
            if (eventId != null) {
                for (ActivityPackage savedPackage : packageQueue) {
                    if (eventId.equals(savedPackage.getParameters().get("sdk_event_id"))) {
                        if (writePackageQueueI() && onPersisted != null) onPersisted.run();
                        return;
                    }
                }
            }
            if (addI(activityPackage) && onPersisted != null) onPersisted.run();
        });
    }

    /** Releases held snapshots once a real foreground session exists. */
    @Override
    public void releasePreForegroundPackages(final String installUuid, final int sessionCount) {
        scheduler.submit(() -> {
            boolean released = false;
            for (ActivityPackage activityPackage : packageQueue) {
                Map<String, String> parameters = activityPackage.getParameters();
                if ("1".equals(parameters.get(WAIT_FOR_FOREGROUND))
                        && installUuid.equals(parameters.get("android_uuid"))) {
                    parameters.put("session_count", Integer.toString(sessionCount));
                    parameters.remove(WAIT_FOR_FOREGROUND);
                    released = true;
                }
            }
            // This runs on every resume, so skip the synced queue write when nothing was held.
            if (released && writePackageQueueI()) sendFirstI();
        });
    }

    // try to send the oldest package
    @Override
    public void sendFirstPackage() {
        scheduler.submit(new Runnable() {
            @Override
            public void run() {
                sendFirstI();
            }
        });
    }

    @Override
    public void fillMissingGpsAdId(final String gpsAdId) {
        scheduler.submit(new Runnable() {
            @Override
            public void run() {
                fillMissingGpsAdId(packageQueue, gpsAdId);
                writePackageQueueI();
            }
        });
    }

    // Release saved initial grace only after the lookup has a result or cannot run.
    @Override
    public void setIdentifierLookupPending(final boolean pending, final String installationId) {
        scheduler.submit(new Runnable() {
            @Override
            public void run() {
                if (!pending && installationId != null) {
                    for (ActivityPackage activityPackage : packageQueue) {
                        if (!activityPackage.hasBeenAttempted() && activityPackage.getParameters() != null
                                && installationId.equals(activityPackage.getParameters().get("android_uuid"))) {
                            activityPackage.setIdentifierGraceDeadlineMillis(0);
                        }
                    }
                    if (writePackageQueueI()) sendFirstI();
                }
            }
        });
    }

    @Override
    public void fillMissingGpsAdId(final String gpsAdId, final String installationId,
                                  final String source, final int attempt, final Boolean trackingEnabled) {
        scheduler.submit(new Runnable() {
            @Override
            public void run() {
                IActivityHandler activityHandler = activityHandlerWeakRef.get();
                if (gpsAdId == null || gpsAdId.isEmpty() || installationId == null || activityHandler == null) {
                    return;
                }
                ActivityState activityState = activityHandler.getActivityState();
                AttribioConfig config = activityHandler.getAttribioConfig();
                // Permission may change between lookup completion and this queued fill.
                if (activityState == null || activityState.isGdprForgotten || config == null
                        || !installationId.equals(activityState.uuid) || !Util.canReadPlayIds(config)) {
                    return;
                }
                for (ActivityPackage activityPackage : packageQueue) {
                    Map<String, String> parameters = activityPackage.getParameters();
                    if (canFillGpsAdId(activityPackage)
                            && installationId.equals(parameters.get("android_uuid"))) {
                        parameters.put("gps_adid", gpsAdId);
                        PackageBuilder.addString(parameters, "gps_adid_src", source);
                        PackageBuilder.addLong(parameters, "gps_adid_attempt", attempt);
                        PackageBuilder.addBoolean(parameters, "tracking_enabled", trackingEnabled);
                    }
                }
                writePackageQueueI();
            }
        });
    }

    private static boolean canFillGpsAdId(ActivityPackage activityPackage) {
        Map<String, String> parameters = activityPackage.getParameters();
        return !activityPackage.hasBeenAttempted() && parameters != null
                && (parameters.get("gps_adid") == null || parameters.get("gps_adid").isEmpty())
                && (parameters.get("oaid") == null || parameters.get("oaid").isEmpty());
    }

    // Fills the advertising ID into the queued packages that were built before it was read.
    static void fillMissingGpsAdId(final List<ActivityPackage> packages, final String gpsAdId) {
        if (gpsAdId == null || gpsAdId.isEmpty()) {
            return;
        }
        for (ActivityPackage activityPackage : packages) {
            Map<String, String> parameters = activityPackage.getParameters();
            if (canFillGpsAdId(activityPackage)) {
                parameters.put("gps_adid", gpsAdId);
            }
        }
    }

    static PackageHandler getInstance() {
        return instance;
    }

    QueueState getQueueState() {
        return paused ? QueueState.PAUSED : queueState;
    }

    long getNextAttemptAtMillis() {
        return nextAttemptAtMillis;
    }

    @Override
    public void onResponseDataCallback(final ResponseData responseData) {
        scheduler.submit(new Runnable() {
            @Override
            public void run() {
                handleResponseI(responseData);
            }
        });
    }

    // Response callbacks share the queue owner's executor with enqueue, flush and sending.
    private void handleResponseI(ResponseData responseData) {
        if (inFlightPackage != responseData.activityPackage) {
            return;
        }
        inFlightPackage = null;
        if (packageQueue.isEmpty() || packageQueue.get(0) != responseData.activityPackage) {
            sendFirstI();
            return;
        }
        IActivityHandler activityHandler = activityHandlerWeakRef.get();
        if (activityHandler != null && responseData.trackingState == TrackingState.OPTED_OUT) {
            paused = true;
            activityHandler.gotOptOutResponse();
        }
        if (responseData.willRetry) {
            ActivityPackage activityPackage = responseData.activityPackage;
            int retries = activityPackage.increaseRetries();
            SharedPreferencesManager preferences = SharedPreferencesManager.getDefaultInstance(context);
            long waitMillis = Util.getWaitingTime(retries,
                    activityPackage.getActivityKind() == ActivityKind.SESSION && !preferences.getInstallTracked()
                            ? backoffStrategyForInstallSession : backoffStrategy);
            if (responseData.retryIn != null) {
                waitMillis = Math.max(waitMillis, responseData.retryIn);
            }
            long nowMillis = System.currentTimeMillis();
            // Saturation keeps a very large server delay from wrapping into an immediate retry.
            activityPackage.setNextAttemptAtMillis(waitMillis > Long.MAX_VALUE - nowMillis
                    ? Long.MAX_VALUE : nowMillis + waitMillis);
            activityPackage.setWaitBeforeSendTimeSeconds(
                    activityPackage.getWaitBeforeSendTimeSeconds() + waitMillis / 1000.0);
            totalWaitTimeSeconds += waitMillis / 1000.0;
            if (!writePackageQueueI()) return;
            sendFirstI();
            if (!paused) {
                PackageQueueWorker.enqueue(context, logger);
            }
        } else {
            sendNextI(responseData.continueIn);
        }
        if (activityHandler != null) {
            activityHandler.finishedTrackingActivity(responseData);
        }
    }

    // interrupt the sending loop after the current request has finished
    @Override
    public void pauseSending() {
        paused = true;
    }

    // allow sending requests again
    @Override
    public void resumeSending() {
        paused = false;
        scheduler.submit(new Runnable() {
            @Override
            public void run() {
                if (!packageQueue.isEmpty()) {
                    PackageQueueWorker.enqueue(context, logger);
                    sendFirstI();
                }
            }
        });
    }

    @Override
    public void flush() {
        scheduler.submit(new Runnable() {
            @Override
            public void run() {
                flushI();
            }
        });
    }

    // internal methods run in dedicated queue thread
    private void initI() {
        readPackageQueueI();
        publishQueueStateI();
        instance = this;
        if (!packageQueue.isEmpty() && !paused) {
            PackageQueueWorker.enqueue(context, logger);
            sendFirstI();
        }
    }

    private boolean addI(ActivityPackage newPackage) {
        PackageBuilder.addLong(newPackage.getParameters(), "enqueue_size", packageQueue.size());

        int insertionIndex = packageQueue.size();
        if (newPackage.getActivityKind() == ActivityKind.SDK_DIAGNOSTIC
                || (newPackage.getActivityKind() == ActivityKind.SESSION
                && "1".equals(newPackage.getParameters().get("session_count")))) {
            // Diagnostics and the first opening precede held business calls, without overtaking in-flight work.
            int firstPendingIndex = !packageQueue.isEmpty() && packageQueue.get(0) == inFlightPackage ? 1 : 0;
            for (int index = firstPendingIndex; index < packageQueue.size(); index++) {
                if ("1".equals(packageQueue.get(index).getParameters().get(WAIT_FOR_FOREGROUND))) {
                    insertionIndex = index;
                    break;
                }
            }
        }
        packageQueue.add(insertionIndex, newPackage);
        logger.debug("Added package %d (%s)", packageQueue.size(), newPackage);
        if (!writePackageQueueI()) return false;
        if (!paused) {
            PackageQueueWorker.enqueue(context, logger);
        }
        return true;
    }

    // Freeze the identity actually submitted, after any eligible asynchronous identifier fill.
    static void freezeSdkIdentifierEvidence(ActivityPackage activityPackage, String lookupStatus) {
        if (activityPackage.hasBeenAttempted()
                || activityPackage.getActivityKind() == ActivityKind.SDK_DIAGNOSTIC) {
            return;
        }
        Map<String, String> parameters = activityPackage.getParameters();
        String gaid = parameters.get("gps_adid");
        String oaid = parameters.get("oaid");
        parameters.put("sdk_identifier_source", gaid != null && !gaid.isEmpty() ? "gaid"
                : oaid != null && !oaid.isEmpty() ? "oaid" : "none");
        PackageBuilder.addString(parameters, "sdk_gaid_lookup_status", lookupStatus);
    }

    private void sendFirstI() {
        publishQueueStateI();
        if (packageQueue.isEmpty()) {
            return;
        }

        if ("1".equals(packageQueue.get(0).getParameters().get(WAIT_FOR_FOREGROUND))) return;
        if (paused) {
            logger.debug("Package handler is paused");
            return;
        }
        long delayMillis = nextAttemptAtMillis - System.currentTimeMillis();
        if (delayMillis > 0) {
            scheduleWakeI(nextAttemptAtMillis);
            return;
        }
        if (inFlightPackage != null) {
            logger.verbose("Package handler is already sending");
            return;
        }

        Map<String, String> sendingParameters = generateSendingParametersI();

        ActivityPackage firstPackage = packageQueue.get(0);
        IActivityHandler activityHandler = activityHandlerWeakRef.get();
        DeviceInfo deviceInfo = activityHandler == null ? null : activityHandler.getDeviceInfo();
        freezeSdkIdentifierEvidence(firstPackage,
                deviceInfo == null ? "unknown" : deviceInfo.getPlayIdLookupStatus());
        // Admission and identity binding must reach disk before any network submission.
        firstPackage.markAttempted();
        if (!writePackageQueueI()) return;
        inFlightPackage = firstPackage;

        PackageBuilder.addLong(sendingParameters, "retry_count", firstPackage.getRetryCount());
        PackageBuilder.addLong(sendingParameters, "first_error", firstPackage.getFirstErrorCode());
        PackageBuilder.addLong(sendingParameters, "last_error", firstPackage.getLastErrorCode());
        PackageBuilder.addDouble(sendingParameters, "wait_total", totalWaitTimeSeconds);
        PackageBuilder.addDouble(sendingParameters, "wait_time", firstPackage.getWaitBeforeSendTimeSeconds());

        activityPackageSender.sendActivityPackage(firstPackage,
                sendingParameters,
                this);
    }

    private Map<String, String> generateSendingParametersI() {
        HashMap<String, String> sendingParameters = new HashMap<>();

        int queueSize = packageQueue.size() - 1;
        if (queueSize > 0) {
            PackageBuilder.addLong(sendingParameters, "queue_size", queueSize);
        }
        return sendingParameters;
    }

    private void sendNextI(Long previousResponseContinueIn) {
        if (packageQueue.isEmpty()) {
            // at this point, the queue has been emptied
            // reset total_wait in this moment to allow all requests to populate total_wait
            totalWaitTimeSeconds = 0.0;
            return;
        }

        ActivityPackage completedPackage = packageQueue.remove(0);
        if (!writePackageQueueI()) {
            packageQueue.add(0, completedPackage);
            return;
        }

        if (previousResponseContinueIn != null && previousResponseContinueIn > 0 && !packageQueue.isEmpty()) {
            packageQueue.get(0).setNextAttemptAtMillis(System.currentTimeMillis() + previousResponseContinueIn);
            if (!writePackageQueueI()) return;
        }
        sendFirstI();
    }

    // Publish one owner-written observation for workers without exposing the mutable queue.
    private void publishQueueStateI() {
        if (packageQueue.isEmpty()) {
            nextAttemptAtMillis = 0;
            queueState = QueueState.EMPTY;
            return;
        }
        ActivityPackage head = packageQueue.get(0);
        if ("1".equals(head.getParameters().get(WAIT_FOR_FOREGROUND))) {
            nextAttemptAtMillis = 0;
            queueState = QueueState.DEFERRED;
            return;
        }
        nextAttemptAtMillis = Math.max(head.getNextAttemptAtMillis(), head.getIdentifierGraceDeadlineMillis());
        queueState = nextAttemptAtMillis > System.currentTimeMillis() ? QueueState.WAITING : QueueState.READY;
    }

    // Coalesce repeated foreground and worker requests into one local timer.
    private void scheduleWakeI(final long deadlineMillis) {
        if (scheduledWakeAtMillis != 0 && scheduledWakeAtMillis <= deadlineMillis) {
            return;
        }
        scheduledWakeAtMillis = deadlineMillis;
        scheduler.schedule(new Runnable() {
            @Override
            public void run() {
                if (scheduledWakeAtMillis == deadlineMillis) {
                    scheduledWakeAtMillis = 0;
                    sendFirstI();
                }
            }
        }, Math.max(0, deadlineMillis - System.currentTimeMillis()));
    }

    private void flushI() {
        List<ActivityPackage> previousQueue = packageQueue;
        packageQueue = new ArrayList<ActivityPackage>();
        if (!writePackageQueueI()) packageQueue = previousQueue;
    }

    /** Restores the same serialized list format, including an interrupted atomic write. */
    @SuppressWarnings("unchecked")
    private void readPackageQueueI() {
        AtomicFile queueFile = new AtomicFile(new File(context.getFilesDir(), PACKAGE_QUEUE_FILENAME));
        try (ObjectInputStream stream = new ObjectInputFilterStream(queueFile.openRead())) {
            packageQueue = (List<ActivityPackage>) stream.readObject();
        } catch (Exception exception) {
            logger.debug("Package queue unavailable (%s)", exception.getClass().getSimpleName());
        }
        if (packageQueue == null) packageQueue = new ArrayList<ActivityPackage>();
        logger.debug("Package handler read %d packages", packageQueue.size());
    }

    /** Replaces the queue atomically and reports whether admission is durable. */
    private boolean writePackageQueueI() {
        AtomicFile queueFile = new AtomicFile(new File(context.getFilesDir(), PACKAGE_QUEUE_FILENAME));
        FileOutputStream output = null;
        try {
            output = queueFile.startWrite();
            ObjectOutputStream stream = new ObjectOutputStream(output);
            stream.writeObject(packageQueue);
            stream.flush();
            output.getFD().sync();
            queueFile.finishWrite(output);
            publishQueueStateI();
            return true;
        } catch (Exception exception) {
            if (output != null) queueFile.failWrite(output);
            logger.error("Could not persist package queue (%s)", exception.getClass().getSimpleName());
            return false;
        }
    }

    public static Boolean deletePackageQueue(Context context) {
        new AtomicFile(new File(context.getFilesDir(), PACKAGE_QUEUE_FILENAME)).delete();
        return !new File(context.getFilesDir(), PACKAGE_QUEUE_FILENAME).exists();
    }
}

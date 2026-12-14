package com.attribio.sdk;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;

import androidx.annotation.NonNull;
import androidx.work.BackoffPolicy;
import androidx.work.Constraints;
import androidx.work.Data;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.Operation;
import androidx.work.WorkInfo;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.attribio.sdk.scheduler.SingleThreadCachedScheduler;
import com.attribio.sdk.scheduler.ThreadScheduler;

import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;


// Gives the queue owner bounded background delivery opportunities under Android scheduling restrictions.
// The worker never sends itself: the app's Application.onCreate initializes the SDK, whose PackageHandler sends.
public class PackageQueueWorker extends Worker {
    private static final String UNIQUE_WORK_NAME = "yektanet_package_queue";
    private static final long SEND_TIMEOUT_MILLIS = Constants.ONE_MINUTE;
    private static final String PENDING_REQUEST_KEY = "pending_request";
    private static final ThreadScheduler schedulingExecutor = new SingleThreadCachedScheduler("PackageQueueWorker");
    private static boolean reconciliationPending;
    private static long enqueueGeneration;
    private static boolean enqueuePending;
    private static String pendingRequestId;
    private static final long POLL_INTERVAL_MILLIS = Constants.ONE_SECOND;

    public PackageQueueWorker(@NonNull Context context, @NonNull WorkerParameters workerParams) {
        super(context, workerParams);
    }

    // Reserve at most one successor behind the running work, including its completion window.
    static synchronized void enqueue(final Context context, final ILogger logger) {
        enqueueGeneration++;
        if (reconciliationPending) {
            return;
        }
        reconciliationPending = true;
        schedulingExecutor.submit(new Runnable() {
            @Override
            public void run() {
                while (true) {
                    long generation;
                    synchronized (PackageQueueWorker.class) {
                        generation = enqueueGeneration;
                    }
                    enqueueI(context.getApplicationContext(), logger);
                    synchronized (PackageQueueWorker.class) {
                        if (generation == enqueueGeneration) {
                            reconciliationPending = false;
                            return;
                        }
                    }
                }
            }
        });
    }

    // WorkManager database access must not delay persisting events on the queue owner.
    private static void enqueueI(final Context context, final ILogger logger) {
        try {
            final SharedPreferences preferences = context.getSharedPreferences(UNIQUE_WORK_NAME, Context.MODE_PRIVATE);
            final WorkManager manager = WorkManager.getInstance(context);
            synchronized (PackageQueueWorker.class) {
                if (enqueuePending) {
                    return;
                }
            }
            String savedId = preferences.getString(PENDING_REQUEST_KEY, null);
            WorkInfo info = savedId == null ? null
                    : manager.getWorkInfoById(UUID.fromString(savedId)).get(5, TimeUnit.SECONDS);
            final OneTimeWorkRequest request;
            synchronized (PackageQueueWorker.class) {
                // The worker can start while the database lookup is in flight.
                if (info != null && !info.getState().isFinished()
                        && savedId.equals(preferences.getString(PENDING_REQUEST_KEY, null))) {
                    return;
                }
                request = new OneTimeWorkRequest.Builder(PackageQueueWorker.class)
                        .setConstraints(new Constraints.Builder()
                                .setRequiredNetworkType(NetworkType.CONNECTED).build())
                        .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                        .build();
                pendingRequestId = request.getId().toString();
                enqueuePending = true;
                // Save before enqueue so a new process can reconcile an interrupted handoff.
                preferences.edit().putString(PENDING_REQUEST_KEY, pendingRequestId).commit();
            }
            final Operation operation = manager.enqueueUniqueWork(
                    UNIQUE_WORK_NAME, ExistingWorkPolicy.APPEND_OR_REPLACE, request);
            operation.getResult().addListener(new Runnable() {
                @Override
                public void run() {
                    try {
                        operation.getResult().get();
                        synchronized (PackageQueueWorker.class) {
                            if (request.getId().toString().equals(pendingRequestId)) {
                                enqueuePending = false;
                            }
                        }
                    } catch (Exception exception) {
                        clearReservation(context, request.getId().toString());
                        logger.warn("Package queue worker scheduling failed");
                    }
                }
            }, new Executor() {
                @Override
                public void execute(Runnable runnable) {
                    runnable.run();
                }
            });
        } catch (Exception exception) {
            // Retain the queue when the host has no usable WorkManager initializer.
            synchronized (PackageQueueWorker.class) {
                pendingRequestId = null;
                enqueuePending = false;
            }
            logger.warn("Package queue worker scheduling unavailable");
        }
    }

    private static synchronized void clearReservation(Context context, String requestId) {
        SharedPreferences preferences = context.getSharedPreferences(UNIQUE_WORK_NAME, Context.MODE_PRIVATE);
        if (requestId.equals(preferences.getString(PENDING_REQUEST_KEY, null))) {
            preferences.edit().remove(PENDING_REQUEST_KEY).commit();
            pendingRequestId = null;
            enqueuePending = false;
        }
    }

    @NonNull
    @Override
    public Result doWork() {
        clearReservation(getApplicationContext(), getId().toString());
        long deadline = SystemClock.elapsedRealtime() + SEND_TIMEOUT_MILLIS;
        while (SystemClock.elapsedRealtime() < deadline) {
            // null until the SDK initialized in this process has read its persisted queue
            PackageHandler packageHandler = PackageHandler.getInstance();
            if (isStopped()) {
                return Result.retry();
            }
            if (packageHandler != null) {
                PackageHandler.QueueState state = packageHandler.getQueueState();
                if (state == PackageHandler.QueueState.EMPTY) {
                    return Result.success(new Data.Builder().putString("queue_state", "empty").build());
                }
                if (state == PackageHandler.QueueState.DEFERRED) {
                    return Result.success(new Data.Builder().putString("queue_state", "deferred").build());
                }
                if (state == PackageHandler.QueueState.PAUSED) {
                    return Result.success(new Data.Builder().putString("queue_state", "paused").build());
                }
                if (state == PackageHandler.QueueState.WAITING
                        && packageHandler.getNextAttemptAtMillis() - System.currentTimeMillis()
                        > deadline - SystemClock.elapsedRealtime()) {
                    return Result.retry();
                }
                packageHandler.sendFirstPackage();
            }
            SystemClock.sleep(POLL_INTERVAL_MILLIS);
        }
        // SDK readiness is not evidence that a persisted queue has drained.
        return Result.retry();
    }
}

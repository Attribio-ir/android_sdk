package com.attribio.sdk;

// One process-wide budget avoids overlapping reads when an SDK instance is recreated.
final class PlayIdReadState {
    enum Status { NOT_ATTEMPTED, IN_FLIGHT, AVAILABLE, TRANSIENT_FAILURE, UNAVAILABLE, RESTRICTED }

    private static final long RECOVERY_DELAY_MILLIS = 60000;
    Status status = Status.NOT_ATTEMPTED;
    int attempts;
    int generation;
    String advertisingId;
    Boolean trackingEnabled;
    String source;
    private boolean inFlight;
    boolean servicesWereUnavailable;
    private long failedAtElapsedMillis;

    boolean beginAttempt(long nowElapsedMillis, boolean foreground) {
        if (inFlight || attempts >= 2) {
            return false;
        }
        if (status != Status.NOT_ATTEMPTED
                && !(status == Status.TRANSIENT_FAILURE && foreground
                && nowElapsedMillis - failedAtElapsedMillis >= RECOVERY_DELAY_MILLIS)) {
            return false;
        }
        attempts++;
        inFlight = true;
        status = Status.IN_FLIGHT;
        return true;
    }

    boolean beginAvailabilityCheck() {
        if (inFlight || attempts >= 2 || status != Status.UNAVAILABLE || !servicesWereUnavailable) {
            return false;
        }
        inFlight = true;
        return true;
    }

    boolean completeAvailabilityCheck(int readGeneration, boolean available) {
        inFlight = false;
        if (readGeneration != generation || !available) {
            return false;
        }
        // Only a verified installed-and-enabled transition reopens an unavailable result.
        status = Status.NOT_ATTEMPTED;
        servicesWereUnavailable = false;
        return true;
    }

    void restrict() {
        if (status != Status.RESTRICTED) {
            generation++;
        }
        status = Status.RESTRICTED;
        advertisingId = null;
        trackingEnabled = null;
        source = null;
    }

    void complete(int readGeneration, Status result, String id, Boolean tracking,
                  String idSource, long nowElapsedMillis) {
        inFlight = false;
        // A policy change invalidates a late result without starting another underlying call.
        if (readGeneration != generation) {
            return;
        }
        status = result;
        advertisingId = result == Status.AVAILABLE ? id : null;
        trackingEnabled = tracking;
        source = result == Status.AVAILABLE ? idSource : null;
        if (result == Status.TRANSIENT_FAILURE) {
            failedAtElapsedMillis = nowElapsedMillis;
        }
    }
}

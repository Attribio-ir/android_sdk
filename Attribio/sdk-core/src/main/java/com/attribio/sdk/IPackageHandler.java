package com.attribio.sdk;

import android.content.Context;

import com.attribio.sdk.network.IActivityPackageSender;

public interface IPackageHandler {
    void init(IActivityHandler activityHandler,
              Context context,
              boolean startsSending,
              IActivityPackageSender packageHandlerActivityPackageSender);

    void addPackage(ActivityPackage activityPackage);

    /** Calls back on the queue owner only after compatible package data is durable. */
    void addPackage(ActivityPackage activityPackage, Runnable onPersisted);

    /** Binds held packages to the first observed foreground session. */
    void releasePreForegroundPackages(String installUuid, int sessionCount);

    void sendFirstPackage();

    void fillMissingGpsAdId(String gpsAdId);

    void fillMissingGpsAdId(String gpsAdId, String installationId, String source, int attempt, Boolean trackingEnabled);

    void setIdentifierLookupPending(boolean pending, String installationId);

    void pauseSending();

    void resumeSending();

    void flush();

    void teardown();
}

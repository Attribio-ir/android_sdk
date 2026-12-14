package com.attribio.sdk;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.IBinder;
import android.os.IInterface;
import android.os.Looper;
import android.os.Parcel;
import android.os.RemoteException;

import java.io.IOException;
import java.util.concurrent.Executor;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

public class GooglePlayServicesClient {
    static final class ServiceUnavailableException extends Exception {
        ServiceUnavailableException() {
            super("Advertising ID service unavailable");
        }
    }

    public static final class GooglePlayServicesInfo {
        private final String gpsAdid;
        private final Boolean trackingEnabled;

        GooglePlayServicesInfo(String gpdAdid, Boolean trackingEnabled) {
            this.gpsAdid = gpdAdid;
            this.trackingEnabled = trackingEnabled;
        }

        public String getGpsAdid() {
            return this.gpsAdid;
        }

        public Boolean isTrackingEnabled() {
            return this.trackingEnabled;
        }
    }

    public static GooglePlayServicesInfo getGooglePlayServicesInfo(Context context, long timeoutMilliSec) throws Exception {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            throw new IllegalStateException("Google Play Services info can't be accessed from the main thread");
        }

        if (!isServiceAvailable(context)) {
            throw new ServiceUnavailableException();
        }

        // No Play Store check: the advertising ID service belongs to Google Play services, and phones that get
        // their apps from other stores (Bazaar, Myket) often have Play services without the Play Store.
        GooglePlayServicesConnection connection = new GooglePlayServicesConnection(timeoutMilliSec);
        Intent intent = new Intent("com.google.android.gms.ads.identifier.service.START");
        intent.setPackage("com.google.android.gms");
        if (bindService(context, intent, connection)) {
            try {
                GooglePlayServicesInterface gpsInterface = new GooglePlayServicesInterface(connection.getBinder());
                GooglePlayServicesInfo googlePlayServicesInfo = new GooglePlayServicesInfo(gpsInterface.getGpsAdid(), gpsInterface.getTrackingEnabled(true));
                return googlePlayServicesInfo;
            } catch (Exception exception) {
                throw exception;
            } finally {
                context.unbindService(connection);
            }
        }
        throw new IOException("Google Play connection failed");
    }

    // Called only on the lookup executor because package-manager access can use Binder.
    static boolean isServiceAvailable(Context context) {
        try {
            return context.getPackageManager().getApplicationInfo("com.google.android.gms", 0).enabled;
        } catch (PackageManager.NameNotFoundException exception) {
            return false;
        }
    }

    /**
     * Binds the service with its connection callback off the main thread where possible. The default bind answers on
     * the main thread, so a caller that blocks the main thread while it waits, like a TWA building its launch url,
     * would only get the id after the wait timed out.
     */
    private static boolean bindService(Context context, Intent intent, ServiceConnection connection) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Executor callerThreadExecutor = new Executor() {
                @Override
                public void execute(Runnable command) {
                    command.run();
                }
            };
            return context.bindService(intent, Context.BIND_AUTO_CREATE, callerThreadExecutor, connection);
        }
        return context.bindService(intent, connection, Context.BIND_AUTO_CREATE);
    }

    private static final class GooglePlayServicesConnection implements ServiceConnection {
        long timeoutMilliSec;
        boolean retrieved = false;
        private final LinkedBlockingQueue<IBinder> queue = new LinkedBlockingQueue<IBinder>(1);

        public GooglePlayServicesConnection(long timeoutMilliSec) {
            this.timeoutMilliSec = timeoutMilliSec;
        }

        public void onServiceConnected(ComponentName name, IBinder service) {
            this.queue.offer(service);
        }

        public void onServiceDisconnected(ComponentName name) {}

        public IBinder getBinder() throws InterruptedException, IOException {
            if (this.retrieved) {
                throw new IllegalStateException();
            }
            this.retrieved = true;
            IBinder service = this.queue.poll(this.timeoutMilliSec, TimeUnit.MILLISECONDS);
            if (service == null) {
                throw new IOException("Advertising ID service connection timed out");
            }
            return service;
        }
    }

    private static final class GooglePlayServicesInterface implements IInterface {
        private IBinder binder;

        public GooglePlayServicesInterface(IBinder pBinder) {
            binder = pBinder;
        }

        public IBinder asBinder() {
            return binder;
        }

        public String getGpsAdid() throws RemoteException {
            Parcel data = Parcel.obtain();
            Parcel reply = Parcel.obtain();
            String id;
            try {
                data.writeInterfaceToken("com.google.android.gms.ads.identifier.internal.IAdvertisingIdService");
                binder.transact(1, data, reply, 0);
                reply.readException();
                id = reply.readString();
            } finally {
                reply.recycle();
                data.recycle();
            }
            return id;
        }

        public Boolean getTrackingEnabled(boolean paramBoolean) throws RemoteException {
            Parcel data = Parcel.obtain();
            Parcel reply = Parcel.obtain();
            Boolean limitAdTracking;
            try {
                data.writeInterfaceToken("com.google.android.gms.ads.identifier.internal.IAdvertisingIdService");
                data.writeInt(paramBoolean ? 1 : 0);
                binder.transact(2, data, reply, 0);
                reply.readException();
                limitAdTracking = 0 != reply.readInt();
            } finally {
                reply.recycle();
                data.recycle();
            }
            return limitAdTracking != null ? !limitAdTracking : null;
        }
    }
}

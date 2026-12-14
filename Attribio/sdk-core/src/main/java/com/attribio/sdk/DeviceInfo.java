package com.attribio.sdk;

import android.annotation.SuppressLint;
import android.content.ContentResolver;
import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.content.pm.SigningInfo;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.database.Cursor;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Build;
import android.os.SystemClock;
import android.provider.Settings;
import android.telephony.TelephonyManager;
import android.text.TextUtils;
import android.util.DisplayMetrics;

import java.util.Date;
import java.util.Locale;
import java.util.Map;

import com.attribio.sdk.scheduler.SingleThreadCachedScheduler;

import static android.content.res.Configuration.UI_MODE_TYPE_MASK;
import static android.content.res.Configuration.UI_MODE_TYPE_TELEVISION;
import static com.attribio.sdk.Constants.HIGH;
import static com.attribio.sdk.Constants.LARGE;
import static com.attribio.sdk.Constants.LONG;
import static com.attribio.sdk.Constants.LOW;
import static com.attribio.sdk.Constants.MEDIUM;
import static com.attribio.sdk.Constants.NORMAL;
import static com.attribio.sdk.Constants.SMALL;
import static com.attribio.sdk.Constants.XLARGE;

class DeviceInfo {

    private static final String OFFICIAL_FACEBOOK_SIGNATURE =
            "30820268308201d102044a9c4610300d06092a864886f70d0101040500307a310b3009060355040613" +
                    "025553310b3009060355040813024341311230100603550407130950616c6f20416c746f31" +
                    "183016060355040a130f46616365626f6f6b204d6f62696c653111300f060355040b130846" +
                    "616365626f6f6b311d301b0603550403131446616365626f6f6b20436f72706f726174696f" +
                    "6e3020170d3039303833313231353231365a180f32303530303932353231353231365a307a" +
                    "310b3009060355040613025553310b30090603550408130243413112301006035504071309" +
                    "50616c6f20416c746f31183016060355040a130f46616365626f6f6b204d6f62696c653111" +
                    "300f060355040b130846616365626f6f6b311d301b0603550403131446616365626f6f6b20" +
                    "436f72706f726174696f6e30819f300d06092a864886f70d010101050003818d0030818902" +
                    "818100c207d51df8eb8c97d93ba0c8c1002c928fab00dc1b42fca5e66e99cc3023ed2d214d" +
                    "822bc59e8e35ddcf5f44c7ae8ade50d7e0c434f500e6c131f4a2834f987fc46406115de201" +
                    "8ebbb0d5a3c261bd97581ccfef76afc7135a6d59e8855ecd7eacc8f8737e794c60a761c536" +
                    "b72b11fac8e603f5da1a2d54aa103b8a13c0dbc10203010001300d06092a864886f70d0101" +
                    "040500038181005ee9be8bcbb250648d3b741290a82a1c9dc2e76a0af2f2228f1d9f9c4007" +
                    "529c446a70175c5a900d5141812866db46be6559e2141616483998211f4a673149fb2232a1" +
                    "0d247663b26a9031e15f84bc1c74d141ff98a02d76f85b2c8ab2571b6469b232d8e768a7f7" +
                    "ca04f7abe4a775615916c07940656b58717457b42bd928a2";

    private static final PlayIdReadState PLAY_IDS = new PlayIdReadState();
    private static final SingleThreadCachedScheduler PLAY_ID_SCHEDULER =
            new SingleThreadCachedScheduler("AdvertisingId");
    private static final SingleThreadCachedScheduler OPTIONAL_INFO_SCHEDULER =
            new SingleThreadCachedScheduler("OptionalDeviceInfo");
    private static final SingleThreadCachedScheduler CONNECTIVITY_SCHEDULER =
            new SingleThreadCachedScheduler("ConnectivityInfo");
    private static DeviceInfo playIdsObserver;
    private Runnable playIdsReadListener;
    private boolean optionalInfoReadStarted;
    private boolean connectivityRefreshPending;
    private int optionalInfoGeneration;
    private boolean optionalCollectionRestricted;

    volatile String playAdId;
    volatile String playAdIdSource;
    volatile int playAdIdAttempt = -1;
    volatile Boolean isTrackingEnabled;
    volatile String androidId;
    volatile String fbAttributionId;
    String clientSdk;
    String packageName;
    String appVersion;
    String deviceType;
    String deviceName;
    String deviceManufacturer;
    String osName;
    String osVersion;
    String apiLevel;
    String language;
    String country;
    String screenSize;
    String screenFormat;
    String screenDensity;
    String displayWidth;
    String displayHeight;
    String hardwareName;
    String abi;
    String buildName;
    long appInstallTime;
    String appUpdateTime;
    int uiMode;
    volatile String appSetId;
    boolean isGooglePlayGamesForPC;

    volatile Map<String, String> imeiParameters;
    volatile Map<String, String> oaidParameters;
    volatile String fireAdId;
    volatile Boolean fireTrackingEnabled;
    volatile int connectivityType;
    volatile String mcc;
    volatile String mnc;
    AttribioStoreInfo storeInfoFromClient;
    String storeIdFromSystem;
    String initiatingPackageName;
    String originatingPackageName;
    Boolean isSystemApp;
    Boolean isUpdatedSystemApp;

    DeviceInfo(AttribioConfig attribioConfig) {
        Context context = attribioConfig.context;
        Resources resources = context.getResources();
        DisplayMetrics displayMetrics = resources.getDisplayMetrics();
        Configuration configuration = resources.getConfiguration();
        Locale locale = Util.getLocale(configuration);
        PackageInfo packageInfo = getPackageInfo(context);
        int screenLayout = configuration.screenLayout;
        isGooglePlayGamesForPC = Util.isGooglePlayGamesForPC(context);

        packageName = getPackageName(context);
        appVersion = getAppVersion(packageInfo);
        deviceType = getDeviceType(configuration);
        deviceName = getDeviceName();
        deviceManufacturer = getDeviceManufacturer();
        osName = getOsName();
        osVersion = getOsVersion();
        apiLevel = getApiLevel();
        language = getLanguage(locale);
        country = getCountry(locale);
        screenSize = getScreenSize(screenLayout);
        screenFormat = getScreenFormat(screenLayout);
        screenDensity = getScreenDensity(displayMetrics);
        displayWidth = getDisplayWidth(displayMetrics);
        displayHeight = getDisplayHeight(displayMetrics);
        clientSdk = getClientSdk(attribioConfig.sdkPrefix);
        hardwareName = getHardwareName();
        abi = getABI();
        buildName = getBuildName();
        appInstallTime = getAppInstallTime(packageInfo);
        appUpdateTime = getAppUpdateTime(packageInfo);
        uiMode = getDeviceUiMode(configuration);
        storeInfoFromClient = StoreInfoUtil.getStoreInfoFromClient(attribioConfig, context);
        storeIdFromSystem = StoreInfoUtil.getStoreIdFromSystem(context);
        initiatingPackageName = StoreInfoUtil.getInitiatingPackageName(context);
        originatingPackageName = StoreInfoUtil.getOriginatingPackageName(context);
        isSystemApp = StoreInfoUtil.getIsSystemApp(context);
        isUpdatedSystemApp = StoreInfoUtil.getIsUpdatedSystemApp(context);
        synchronized (PLAY_IDS) {
            if (!Util.canReadPlayIds(attribioConfig)) {
                PLAY_IDS.restrict();
            }
            copyPlayIds();
        }
    }

    /** Returns the sanitized outcome of the shared advertising ID lookup. */
    String getPlayIdLookupStatus() {
        synchronized (PLAY_IDS) {
            return PLAY_IDS.status.name().toLowerCase(Locale.US);
        }
    }

    // SDK init starts the initial attempt; later calls, such as package building, read the cached snapshot.
    void reloadPlayIds(final AttribioConfig attribioConfig) {
        readPlayIds(attribioConfig, false);
    }

    // Recovery is considered only when the app returns to the foreground.
    void retryPlayIdsAtForeground(final AttribioConfig attribioConfig) {
        synchronized (PLAY_IDS) {
            if (PLAY_IDS.status == PlayIdReadState.Status.NOT_ATTEMPTED) {
                return;
            }
        }
        readPlayIds(attribioConfig, true);
    }

    void setPlayIdsReadListener(Runnable listener) {
        synchronized (PLAY_IDS) {
            playIdsReadListener = listener;
            playIdsObserver = this;
            copyPlayIds();
        }
    }

    void restrictPlayIds() {
        synchronized (PLAY_IDS) {
            PLAY_IDS.restrict();
            copyPlayIds();
        }
        synchronized (this) {
            optionalCollectionRestricted = true;
            optionalInfoGeneration++;
            androidId = null;
            imeiParameters = null;
            oaidParameters = null;
            fireAdId = null;
            fireTrackingEnabled = null;
            fbAttributionId = null;
            appSetId = null;
        }
    }

    void clearPlayIdsReadListener() {
        synchronized (PLAY_IDS) {
            playIdsReadListener = null;
            if (playIdsObserver == this) {
                playIdsObserver = null;
            }
        }
    }

    boolean isInitialPlayIdsReadPending() {
        synchronized (PLAY_IDS) {
            return PLAY_IDS.status == PlayIdReadState.Status.IN_FLIGHT && PLAY_IDS.attempts == 1;
        }
    }

    boolean shouldWaitForInitialPlayIds(final AttribioConfig config) {
        synchronized (PLAY_IDS) {
            return Util.canReadPlayIds(config) && (PLAY_IDS.status == PlayIdReadState.Status.NOT_ATTEMPTED
                    || isInitialPlayIdsReadPending());
        }
    }

    private void copyPlayIds() {
        playAdId = PLAY_IDS.advertisingId;
        isTrackingEnabled = PLAY_IDS.trackingEnabled;
        playAdIdSource = PLAY_IDS.source;
        playAdIdAttempt = PLAY_IDS.attempts;
    }

    private void readPlayIds(final AttribioConfig config, boolean foreground) {
        final int generation;
        final boolean checkAvailability;
        synchronized (PLAY_IDS) {
            if (!Util.canReadPlayIds(config)) {
                PLAY_IDS.restrict();
                copyPlayIds();
                return;
            }
            copyPlayIds();
            checkAvailability = foreground && PLAY_IDS.beginAvailabilityCheck();
            if (!checkAvailability && !PLAY_IDS.beginAttempt(SystemClock.elapsedRealtime(), foreground)) {
                return;
            }
            generation = PLAY_IDS.generation;
        }
        PLAY_ID_SCHEDULER.submit(new Runnable() {
            @Override
            public void run() {
                if (checkAvailability) {
                    boolean available = false;
                    try {
                        available = GooglePlayServicesClient.isServiceAvailable(config.context);
                    } catch (Exception exception) {
                        // An unverified environment change cannot reopen the read budget.
                    }
                    synchronized (PLAY_IDS) {
                        if (!Util.canReadPlayIds(config)) {
                            PLAY_IDS.restrict();
                        }
                        if (!PLAY_IDS.completeAvailabilityCheck(generation, available)
                                || !PLAY_IDS.beginAttempt(SystemClock.elapsedRealtime(), true)) {
                            return;
                        }
                    }
                }
                String advertisingId = null;
                Boolean trackingEnabled = null;
                String source = null;
                boolean servicesUnavailable = false;
                PlayIdReadState.Status status = PlayIdReadState.Status.TRANSIENT_FAILURE;
                try {
                    if (Reflection.isAppRunningInSamsungCloudEnvironment(config.context, config.logger)) {
                        advertisingId = Reflection.getSamsungCloudDevGoogleAdId(config.context, config.logger);
                        source = "samsung_cloud_sdk";
                    } else {
                        try {
                            // This bounds the connection wait, not synchronous Binder IPC.
                            GooglePlayServicesClient.GooglePlayServicesInfo info =
                                    GooglePlayServicesClient.getGooglePlayServicesInfo(config.context, 3000);
                            advertisingId = info.getGpsAdid();
                            trackingEnabled = info.isTrackingEnabled();
                            source = "service";
                        } catch (GooglePlayServicesClient.ServiceUnavailableException
                                | SecurityException exception) {
                            // The library talks to the same missing or forbidden service, so it cannot help.
                            throw exception;
                        } catch (Exception exception) {
                            // Some devices answer only through the Play services library, so try it once
                            // before counting the read as failed. The library waits up to 10s inside.
                            Object advertisingInfo = Util.getAdvertisingInfoObject(config.context, 11000);
                            if (advertisingInfo == null) {
                                throw exception;
                            }
                            advertisingId = Util.getPlayAdId(config.context, advertisingInfo, 1000);
                            trackingEnabled = Util.isPlayTrackingEnabled(config.context, advertisingInfo, 1000);
                            source = "library";
                        }
                    }
                    if (Boolean.FALSE.equals(trackingEnabled)
                            || "00000000-0000-0000-0000-000000000000".equals(advertisingId)) {
                        status = PlayIdReadState.Status.RESTRICTED;
                        advertisingId = null;
                    } else if (!TextUtils.isEmpty(advertisingId)) {
                        status = PlayIdReadState.Status.AVAILABLE;
                    }
                } catch (GooglePlayServicesClient.ServiceUnavailableException exception) {
                    status = PlayIdReadState.Status.UNAVAILABLE;
                    servicesUnavailable = true;
                } catch (SecurityException exception) {
                    status = PlayIdReadState.Status.UNAVAILABLE;
                } catch (Exception exception) {
                    // Transient connection and remote-service failures get one foreground recovery.
                }
                Runnable listener = null;
                synchronized (PLAY_IDS) {
                    if (!Util.canReadPlayIds(config)) {
                        PLAY_IDS.restrict();
                    }
                    PLAY_IDS.complete(generation, status, advertisingId, trackingEnabled, source,
                            SystemClock.elapsedRealtime());
                    if (generation == PLAY_IDS.generation) {
                        PLAY_IDS.servicesWereUnavailable = servicesUnavailable;
                    }
                    if (playIdsObserver != null) {
                        playIdsObserver.copyPlayIds();
                        listener = playIdsObserver.playIdsReadListener;
                    }
                }
                if (listener != null) {
                    listener.run();
                }
            }
        });
    }

    // Optional providers can block independently of lifecycle capture and package persistence.
    synchronized void reloadOtherDeviceInfoParams(final AttribioConfig config, final ILogger logger) {
        if ((!optionalInfoReadStarted || !config.isDeviceIdsReadingOnceEnabled) && !connectivityRefreshPending) {
            connectivityRefreshPending = true;
            CONNECTIVITY_SCHEDULER.submit(new Runnable() {
                @Override
                public void run() {
                    try {
                        refreshConnectivity(config, logger);
                    } finally {
                        synchronized (DeviceInfo.this) {
                            connectivityRefreshPending = false;
                        }
                    }
                }
            });
        }
        if (optionalInfoReadStarted) {
            return;
        }
        optionalInfoReadStarted = true;
        final int generation = optionalInfoGeneration;
        final boolean readIds = !optionalCollectionRestricted && Util.canReadNonPlayIds(config);
        OPTIONAL_INFO_SCHEDULER.submit(new Runnable() {
            @Override
            public void run() {
                String readAndroidId = readIds ? Util.getAndroidId(config.context) : null;
                Map<String, String> readImei = readIds ? UtilDeviceIds.getImeiParameters(config, logger) : null;
                Map<String, String> readOaid = readIds ? UtilDeviceIds.getOaidParameters(config, logger) : null;
                String readFireId = readIds ? UtilDeviceIds.getFireAdvertisingId(config) : null;
                Boolean readFireTracking = readIds ? UtilDeviceIds.getFireTrackingEnabled(config) : null;
                String readFbId = readIds && Util.canReadFbId(config)
                        ? getFacebookAttributionId(config.context) : null;
                String readAppSetId = readIds && Util.canReadAppSetId(config)
                        ? Reflection.getAppSetId(config.context) : null;
                synchronized (DeviceInfo.this) {
                    // A provider may finish after collection was restricted while it was blocked.
                    if (generation != optionalInfoGeneration || optionalCollectionRestricted
                            || !Util.canReadNonPlayIds(config)) {
                        return;
                    }
                    androidId = readAndroidId;
                    imeiParameters = readImei;
                    oaidParameters = readOaid;
                    fireAdId = readFireId;
                    fireTrackingEnabled = readFireTracking;
                    fbAttributionId = Util.canReadFbId(config) ? readFbId : null;
                    appSetId = Util.canReadAppSetId(config) ? readAppSetId : null;
                }
            }
        });
    }

    private void refreshConnectivity(final AttribioConfig config, final ILogger logger) {
        connectivityType = UtilDeviceIds.getConnectivityType(config.context, logger);
        mcc = UtilDeviceIds.getMcc(config.context, logger);
        mnc = UtilDeviceIds.getMnc(config.context, logger);
    }

    void reloadNonPlayIds(final AttribioConfig config) {
        reloadOtherDeviceInfoParams(config, config.logger);
    }

    public static void getFireAdvertisingIdBypassConditions(ContentResolver contentResolver, OnAmazonAdIdReadListener onAmazonAdIdReadListener) {
        UtilDeviceIds.getFireAdvertisingIdAsync(contentResolver, onAmazonAdIdReadListener);
    }

    private String getPackageName(Context context) {
        return context.getPackageName();
    }

    private PackageInfo getPackageInfo(Context context) {
        try {
            PackageManager packageManager = context.getPackageManager();
            String name = context.getPackageName();
            return packageManager.getPackageInfo(name, PackageManager.GET_PERMISSIONS);
        } catch (Exception e) {
            return null;
        }
    }

    private String getAppVersion(PackageInfo packageInfo) {
        try {
            return packageInfo.versionName;
        } catch (Exception e) {
            return null;
        }
    }

    private String getDeviceType(Configuration configuration) {
        if (isGooglePlayGamesForPC) {
            return "pc";
        }

        int uiMode = configuration.uiMode & UI_MODE_TYPE_MASK;
        if (uiMode == UI_MODE_TYPE_TELEVISION) {
            return "tv";
        }

        int screenSize = configuration.screenLayout & Configuration.SCREENLAYOUT_SIZE_MASK;
        switch (screenSize) {
            case Configuration.SCREENLAYOUT_SIZE_SMALL:
            case Configuration.SCREENLAYOUT_SIZE_NORMAL:
                return "phone";
            case Configuration.SCREENLAYOUT_SIZE_LARGE:
            case 4:
                return "tablet";
            default:
                return null;
        }
    }

    private int getDeviceUiMode(Configuration configuration) {
        return configuration.uiMode & UI_MODE_TYPE_MASK;
    }

    private String getDeviceName() {
        if (isGooglePlayGamesForPC) {
            return null;
        }
        return Build.MODEL;
    }

    private String getDeviceManufacturer() {
        return Build.MANUFACTURER;
    }

    private String getOsName() {
        if (isGooglePlayGamesForPC) {
            return "windows";
        }
        return "android";
    }

    private String getOsVersion() {
        if (isGooglePlayGamesForPC) {
            return null;
        }
        return Build.VERSION.RELEASE;
    }

    private String getApiLevel() {
        return "" + Build.VERSION.SDK_INT;
    }

    private String getLanguage(Locale locale) {
        return locale.getLanguage();
    }

    private String getCountry(Locale locale) {
        return locale.getCountry();
    }

    private String getBuildName() {
        return Build.ID;
    }

    private String getHardwareName() {
        return Build.DISPLAY;
    }

    private String getScreenSize(int screenLayout) {
        int screenSize = screenLayout & Configuration.SCREENLAYOUT_SIZE_MASK;

        switch (screenSize) {
            case Configuration.SCREENLAYOUT_SIZE_SMALL:
                return SMALL;
            case Configuration.SCREENLAYOUT_SIZE_NORMAL:
                return NORMAL;
            case Configuration.SCREENLAYOUT_SIZE_LARGE:
                return LARGE;
            case 4:
                return XLARGE;
            default:
                return null;
        }
    }

    private String getScreenFormat(int screenLayout) {
        int screenFormat = screenLayout & Configuration.SCREENLAYOUT_LONG_MASK;

        switch (screenFormat) {
            case Configuration.SCREENLAYOUT_LONG_YES:
                return LONG;
            case Configuration.SCREENLAYOUT_LONG_NO:
                return NORMAL;
            default:
                return null;
        }
    }

    private String getScreenDensity(DisplayMetrics displayMetrics) {
        int density = displayMetrics.densityDpi;
        int low = (DisplayMetrics.DENSITY_MEDIUM + DisplayMetrics.DENSITY_LOW) / 2;
        int high = (DisplayMetrics.DENSITY_MEDIUM + DisplayMetrics.DENSITY_HIGH) / 2;

        if (density == 0) {
            return null;
        } else if (density < low) {
            return LOW;
        } else if (density > high) {
            return HIGH;
        }
        return MEDIUM;
    }

    private String getDisplayWidth(DisplayMetrics displayMetrics) {
        return String.valueOf(displayMetrics.widthPixels);
    }

    private String getDisplayHeight(DisplayMetrics displayMetrics) {
        return String.valueOf(displayMetrics.heightPixels);
    }

    private String getClientSdk(String sdkPrefix) {
        if (sdkPrefix == null) {
            return Constants.CLIENT_SDK;
        } else {
            return Util.formatString("%s@%s", sdkPrefix, Constants.CLIENT_SDK);
        }
    }

    @SuppressWarnings("deprecation")
    private String getFacebookAttributionId(final Context context) {
        try {
            @SuppressLint("PackageManagerGetSignatures")
            Signature[] signatures = null;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                SigningInfo signingInfo = context.getPackageManager().getPackageInfo(
                        "com.facebook.katana",
                        PackageManager.GET_SIGNING_CERTIFICATES).signingInfo;
                if (signingInfo != null) {
                    signatures = signingInfo.getApkContentsSigners();
                }
            } else {
                signatures = context.getPackageManager().getPackageInfo(
                "com.facebook.katana",
                PackageManager.GET_SIGNATURES).signatures;
            }

            if (signatures == null || signatures.length != 1) {
                // Unable to find the correct signatures for this APK
                return null;
            }
            Signature facebookApkSignature = signatures[0];
            if (!OFFICIAL_FACEBOOK_SIGNATURE.equals(facebookApkSignature.toCharsString())) {
                // not the official Facebook application
                return null;
            }

            final ContentResolver contentResolver = context.getContentResolver();
            final Uri uri = Uri.parse("content://com.facebook.katana.provider.AttributionIdProvider");
            final String columnName = "aid";
            final String[] projection = {columnName};
            final Cursor cursor = contentResolver.query(uri, projection, null, null, null);

            if (cursor == null) {
                return null;
            }
            if (!cursor.moveToFirst()) {
                cursor.close();
                return null;
            }

            final String attributionId = cursor.getString(cursor.getColumnIndex(columnName));
            cursor.close();
            return attributionId;
        } catch (Exception e) {
            return null;
        }
    }

    private String getABI() {
        String[] SupportedABIS = Util.getSupportedAbis();

        // SUPPORTED_ABIS is only supported in API level 21
        // get CPU_ABI instead
        if (SupportedABIS == null || SupportedABIS.length == 0) {
            return Util.getCpuAbi();
        }

        return SupportedABIS[0];
    }

    private long getAppInstallTime(PackageInfo packageInfo) {
        if (packageInfo == null){
            return 0L;
        }
        return packageInfo.firstInstallTime;
    }

    private String getAppUpdateTime(PackageInfo packageInfo) {
        try {
            return Util.dateFormatter.format(new Date(packageInfo.lastUpdateTime));
        } catch (Exception ex) {
            return null;
        }
    }

    private static class UtilDeviceIds {
        private static Map<String, String> getImeiParameters(final AttribioConfig attribioConfig,
                                                             final ILogger logger)
        {
            if (attribioConfig.coppaComplianceEnabled || attribioConfig.playStoreKidsComplianceEnabled) {
                return null;
            }

            return Reflection.getImeiParameters(attribioConfig.context, logger);
        }
        private static Map<String, String> getOaidParameters(final AttribioConfig attribioConfig,
                                                             final ILogger logger)
        {
            if (attribioConfig.coppaComplianceEnabled || attribioConfig.playStoreKidsComplianceEnabled) {
                return null;
            }

            return Reflection.getOaidParameters(attribioConfig.context, logger);
        }
        private static String getFireAdvertisingId(final AttribioConfig attribioConfig)
        {
            if (attribioConfig.coppaComplianceEnabled || attribioConfig.playStoreKidsComplianceEnabled) {
                return null;
            }

            return getFireAdvertisingId(attribioConfig.context.getContentResolver());
        }
        private static String getFireAdvertisingId(final ContentResolver contentResolver) {
            if (contentResolver == null) {
                return null;
            }
            try {
                // get advertising
                return Settings.Secure.getString(contentResolver, "advertising_id");
            } catch (Exception ex) {
                // not supported
            }
            return null;
        }

        private static void getFireAdvertisingIdAsync(final ContentResolver contentResolver,final OnAmazonAdIdReadListener onAmazonAdIdReadListener) {
            if (contentResolver == null) {
                AttribioFactory.getLogger().error("contentResolver could not be retrieved");
                return;
            }
            try {
                // get advertising
                String amazonAdId = Settings.Secure.getString(contentResolver, "advertising_id");
                onAmazonAdIdReadListener.onAmazonAdIdRead(amazonAdId);
            } catch (Exception ex) {
                AttribioFactory.getLogger().error(ex.getMessage());
            }
        }

        private static Boolean getFireTrackingEnabled(final AttribioConfig attribioConfig) {
            if (attribioConfig.coppaComplianceEnabled || attribioConfig.playStoreKidsComplianceEnabled) {
                return null;
            }

            return getFireTrackingEnabled(attribioConfig.context.getContentResolver());
        }

        private static Boolean getFireTrackingEnabled(final ContentResolver contentResolver) {
            try {
                // get user's tracking preference
                return Settings.Secure.getInt(contentResolver, "limit_ad_tracking") == 0;
            } catch (Exception ex) {
                // not supported
            }
            return null;
        }
        @SuppressWarnings("deprecation")
        private static int getConnectivityType(final Context context, final ILogger logger) {
            try {
                ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);

                if (cm == null) {
                    return -1;
                }

                // for api 22 or lower, still need to get raw type
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
                    android.net.NetworkInfo activeNetwork = cm.getActiveNetworkInfo();
                    return activeNetwork.getType();
                }

                // .getActiveNetwork() is only available from api 23
                Network activeNetwork = cm.getActiveNetwork();
                if (activeNetwork == null) {
                    return -1;
                }

                NetworkCapabilities activeNetworkCapabilities = cm.getNetworkCapabilities(activeNetwork);
                if (activeNetworkCapabilities == null) {
                    return -1;
                }

                // check each network capability available from api 23
                if (activeNetworkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                    return NetworkCapabilities.TRANSPORT_WIFI;
                }
                if (activeNetworkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) {
                    return NetworkCapabilities.TRANSPORT_CELLULAR;
                }
                if (activeNetworkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) {
                    return NetworkCapabilities.TRANSPORT_ETHERNET;
                }
                if (activeNetworkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) {
                    return NetworkCapabilities.TRANSPORT_VPN;
                }
                if (activeNetworkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_BLUETOOTH)) {
                    return NetworkCapabilities.TRANSPORT_BLUETOOTH;
                }

                // only after api 26, that more transport capabilities were added
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
                    return -1;
                }

                if (activeNetworkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI_AWARE)) {
                    return NetworkCapabilities.TRANSPORT_WIFI_AWARE;
                }

                // and then after api 27, that more transport capabilities were added
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) {
                    return -1;
                }

                if (activeNetworkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_LOWPAN)) {
                    return NetworkCapabilities.TRANSPORT_LOWPAN;
                }
            } catch (Exception e) {
                logger.warn("Couldn't read connectivity type (%s)", e.getMessage());
            }

            return -1;
        }
        public static String getMcc(final Context context, final ILogger logger) {
            try {
                TelephonyManager tel = (TelephonyManager) context.getSystemService(Context.TELEPHONY_SERVICE);
                String networkOperator = tel.getNetworkOperator();

                if (TextUtils.isEmpty(networkOperator)) {
                    AttribioFactory.getLogger().warn("Couldn't receive networkOperator string to read MCC");
                    return null;
                }
                return networkOperator.substring(0, 3);
            } catch (Exception ex) {
                AttribioFactory.getLogger().warn("Couldn't return mcc");
                return null;
            }
        }

        private static String getMnc(final Context context, final ILogger logger) {
            try {
                TelephonyManager tel = (TelephonyManager) context.getSystemService(Context.TELEPHONY_SERVICE);
                String networkOperator = tel.getNetworkOperator();

                if (TextUtils.isEmpty(networkOperator)) {
                    AttribioFactory.getLogger().warn("Couldn't receive networkOperator string to read MNC");
                    return null;
                }
                return networkOperator.substring(3);
            } catch (Exception ex) {
                logger.warn("Couldn't return mnc");
                return null;
            }
        }
    }
}

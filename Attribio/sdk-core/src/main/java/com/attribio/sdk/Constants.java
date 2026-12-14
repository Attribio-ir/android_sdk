package com.attribio.sdk;

public interface Constants {
    int ONE_SECOND = 1000;
    int ONE_MINUTE = 60 * ONE_SECOND;
    int THIRTY_MINUTES = 30 * ONE_MINUTE;
    int ONE_HOUR = 2 * THIRTY_MINUTES;

    int CONNECTION_TIMEOUT = ONE_MINUTE;
    int CONNECTION_TIMEOUT_VERIFY = 30 * ONE_SECOND;
    int SOCKET_TIMEOUT = Constants.ONE_MINUTE;
    int MAX_WAIT_INTERVAL = Constants.ONE_MINUTE;

    String BASE_URL = "https://event.attribio.ir";
    String GDPR_URL = "https://event.attribio.ir";
    String SUBSCRIPTION_URL = "https://event.attribio.ir";
    String PURCHASE_VERIFICATION_URL = "https://event.attribio.ir";
    String ANALYTICS_EVENT_URL = "https://event.attribio.ir/api/analytics-event/v1/collect";

    String BASE_URL_FORMAT = "https://event.%s";
    String GDPR_URL_FORMAT = "https://event.%s";
    String SUBSCRIPTION_URL_FORMAT = "https://event.%s";
    String PURCHASE_VERIFICATION_URL_FORMAT = "https://event.%s";

    String BASE_URL_NO_SUB_DOMAIN_FORMAT = "https://%s";

    String SCHEME = "https";
    String AUTHORITY = "event.attribio.ir";
    String CLIENT_SDK = "android1.0.0";
    String LOGTAG = "Attribio";
    String REFTAG = "reftag";
    String INSTALL_REFERRER = "install_referrer";
    String LICENSE_VERIFICATION = "google_lvl";
    String REFERRER_API_GOOGLE = "google";
    String REFERRER_API_HUAWEI_ADS = "huawei_ads";
    String REFERRER_API_HUAWEI_APP_GALLERY = "huawei_app_gallery";
    String REFERRER_API_SAMSUNG = "samsung";
    String REFERRER_API_XIAOMI = "xiaomi";
    String REFERRER_API_VIVO = "vivo";
    String REFERRER_API_META = "meta";
    String DEEPLINK = "deeplink";
    String PUSH = "push";
    String THREAD_PREFIX = "Attribio-";

    String ACTIVITY_STATE_FILENAME = "YektanetIoActivityState";
    String ATTRIBUTION_FILENAME = "YektanetAttribution";
    String GLOBAL_CALLBACK_PARAMETERS_FILENAME = "YektanetGlobalCallbackParameters";
    String GLOBAL_PARTNER_PARAMETERS_FILENAME = "YektanetGlobalPartnerParameters";
    String EVENT_METADATA_FILENAME = "YektanetEventMetadata";

    String MALFORMED = "malformed";
    String SMALL = "small";
    String NORMAL = "normal";
    String LONG = "long";
    String LARGE = "large";
    String XLARGE = "xlarge";
    String LOW = "low";
    String MEDIUM = "medium";
    String HIGH = "high";
    String REFERRER = "referrer";

    String ENCODING = "UTF-8";
    int MINIMAL_ERROR_STATUS_CODE = 400;

    String CALLBACK_PARAMETERS = "callback_params";
    String PARTNER_PARAMETERS = "partner_params";

    String FCM_PAYLOAD_KEY = "yektanet_purpose";

    String FCM_PAYLOAD_VALUE = "uninstall detection";

    int MAX_INSTALL_REFERRER_RETRIES = 2;

    String FB_AUTH_REGEX = "^(fb|vk)[0-9]{5,}[^:]*://authorize.*access_token=.*";

    String PREINSTALL = "preinstall";
    String SYSTEM_PROPERTIES = "system_properties";
    String SYSTEM_PROPERTIES_REFLECTION = "system_properties_reflection";
    String SYSTEM_PROPERTIES_PATH = "system_properties_path";
    String SYSTEM_PROPERTIES_PATH_REFLECTION = "system_properties_path_reflection";
    String CONTENT_PROVIDER = "content_provider";
    String CONTENT_PROVIDER_INTENT_ACTION = "content_provider_intent_action";
    String CONTENT_PROVIDER_NO_PERMISSION = "content_provider_no_permission";
    String FILE_SYSTEM = "file_system";
    String SYSTEM_INSTALLER_REFERRER = "system_installer_referrer";

    String ATTRIBIO_PREINSTALL_SYSTEM_PROPERTY_PREFIX = "attribio.preinstall.";
    String ATTRIBIO_PREINSTALL_SYSTEM_PROPERTY_PATH = "attribio.preinstall.path";
    String ATTRIBIO_PREINSTALL_CONTENT_URI_AUTHORITY = "com.attribio.preinstall";
    String ATTRIBIO_PREINSTALL_CONTENT_URI_PATH = "trackers";
    String ATTRIBIO_PREINSTALL_CONTENT_PROVIDER_INTENT_ACTION = "com.attribution.REFERRAL_PROVIDER";
    String ATTRIBIO_PREINSTALL_FILE_SYSTEM_PATH = "/data/local/tmp/attribio.preinstall";
    String EXTRA_SYSTEM_INSTALLER_REFERRER = "com.attribution.EXTRA_SYSTEM_INSTALLER_REFERRER";

    String ADID_TIMEOUT_TIMER_NAME = "Get Adid timeout timer";
    String ATTRIBUTION_TIMEOUT_TIMER_NAME = "Get Attribution timeout timer";
    String TPS_SETTINGS_TIMEOUT_TIMER_NAME = "Get Third party sharing settings timeout timer";

}

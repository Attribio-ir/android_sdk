package com.attribio.sdk;

public enum ActivityKind {
    UNKNOWN,
    SESSION,
    EVENT,
    CLICK,
    ATTRIBUTION,
    REVENUE,
    REATTRIBUTION,
    INFO,
    GDPR,
    AD_REVENUE,
    DISABLE_THIRD_PARTY_SHARING,
    SUBSCRIPTION,
    THIRD_PARTY_SHARING,
    MEASUREMENT_CONSENT,
    PURCHASE_VERIFICATION,
    PAGE_VIEW,
    CUSTOM_EVENT,
    ANALYTICS_EVENT,
    SDK_DIAGNOSTIC;

    public static ActivityKind fromString(String string) {
        if ("session".equals(string)) {
            return SESSION;
        } else if ("event".equals(string)) {
            return EVENT;
        } else if ("click".equals(string)) {
            return CLICK;
        } else if ("attribution".equals(string)) {
            return ATTRIBUTION;
        } else if ("info".equals(string)) {
            return INFO;
        } else if ("gdpr".equals(string)) {
            return GDPR;
        } else if ("ad_revenue".equals(string)) {
            return AD_REVENUE;
        } else if ("subscription".equals(string)) {
            return SUBSCRIPTION;
        } else if ("third_party_sharing".equals(string)) {
            return THIRD_PARTY_SHARING;
        } else if ("measurement_consent".equals(string)) {
            return MEASUREMENT_CONSENT;
        } else if ("purchase_verification".equals(string)) {
            return PURCHASE_VERIFICATION;
        } else if ("page_view".equals(string)) {
            return PAGE_VIEW;
        } else if ("custom_event".equals(string)) {
            return CUSTOM_EVENT;
        } else if ("analytics_event".equals(string)) {
            return ANALYTICS_EVENT;
        } else if ("sdk_diagnostic".equals(string)) {
            return SDK_DIAGNOSTIC;
        } else {
            return UNKNOWN;
        }
    }

    @Override
    public String toString() {
        switch (this) {
            case SESSION:
                return "session";
            case EVENT:
                return "event";
            case CLICK:
                return "click";
            case ATTRIBUTION:
                return "attribution";
            case INFO:
                return "info";
            case GDPR:
                return "gdpr";
            case AD_REVENUE:
                return "ad_revenue";
            case SUBSCRIPTION:
                return "subscription";
            case THIRD_PARTY_SHARING:
                return "third_party_sharing";
            case MEASUREMENT_CONSENT:
                return "measurement_consent";
            case PURCHASE_VERIFICATION:
                return "purchase_verification";
            case PAGE_VIEW:
                return "page_view";
            case CUSTOM_EVENT:
                return "custom_event";
            case ANALYTICS_EVENT:
                return "analytics_event";
            case SDK_DIAGNOSTIC:
                return "sdk_diagnostic";
            default:
                return "unknown";
        }
    }
}

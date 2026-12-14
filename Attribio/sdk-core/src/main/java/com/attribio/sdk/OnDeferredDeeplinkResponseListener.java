package com.attribio.sdk;

import android.net.Uri;

public interface OnDeferredDeeplinkResponseListener {
    boolean launchReceivedDeeplink(Uri deeplink);
}

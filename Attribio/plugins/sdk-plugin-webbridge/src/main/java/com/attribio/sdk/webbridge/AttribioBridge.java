package com.attribio.sdk.webbridge;

import android.webkit.WebView;
import android.app.Application;

public class AttribioBridge {
    private static AttribioBridgeInstance defaultInstance;

    // New builder gets dependencies
    public static synchronized AttribioBridgeInstance registerAndGetInstance(Application application, WebView webView) {
        if (defaultInstance == null) {
            defaultInstance = new AttribioBridgeInstance(application, webView);
        }
        return defaultInstance;
    }

    public static synchronized AttribioBridgeInstance getDefaultInstance() {
        if (defaultInstance == null) {
            defaultInstance = new AttribioBridgeInstance();
        }
        return defaultInstance;
    }

    public static void setWebView(WebView webView) {
        AttribioBridge.getDefaultInstance().setWebView(webView);
    }

    public static void setApplicationContext(Application application) {
        AttribioBridge.getDefaultInstance().setApplicationContext(application);
    }

    public static synchronized void unregister() {
        if (defaultInstance != null) {
            defaultInstance.unregister();
        }
        defaultInstance = null;
    }
}

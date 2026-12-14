package com.example.testappwebbridge;

import android.app.Application;
import android.util.Log;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;

import com.attribio.sdk.Attribio;
import com.attribio.sdk.AttribioFactory;
import com.attribio.sdk.AttribioTestOptions;
import com.attribio.sdk.webbridge.AttribioBridgeUtil;
import com.attribio.test.ICommandRawJsonListener;
import com.attribio.test.TestLibrary;
import com.attribio.test_options.TestConnectionOptions;

import org.json.JSONObject;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;

public class TestLibraryBridge {
    public static WebView webView;
    private static Application application;
    private static TestLibrary testLibrary;
    private static int order;
    private static final String baseIp = "10.0.2.2";
    private static final String baseUrl = "https://" + baseIp + ":8443";
    public static final String controlUrl = "ws://" + baseIp + ":1987";

    public TestLibraryBridge(Application application, final WebView webView) {
        TestLibraryBridge.application = application;
        TestLibraryBridge.webView = webView;
        initTestLibrary();
    }

    @JavascriptInterface
    public static void startTestSession(String clientSdk) {
        order = 0;
        testLibrary.startTestSession(clientSdk);
    }

    private static void initTestLibrary() {
        TestLibraryBridge.testLibrary = new TestLibrary(baseUrl, controlUrl, application, new ICommandRawJsonListener() {
            @Override
            public void executeCommand(String json) {
                Log.d("testappwebbridge", String.format("execRawTestCommandCallback %s, %d", json, order));
                execRawTestCommandCallback(webView, "TestLibrary.attribio_commandRawJsonListenerCallback", order, json);
                order++;
            }
        });
    }

    @JavascriptInterface
    public static void addTestDirectory(String testDir) {
        Log.d("testappwebbridge", String.format("addTestDirectory: %s", testDir));
        testLibrary.addTestDirectory(testDir);
    }

    @JavascriptInterface
    public static void addTest(String testName) {
        Log.d("testappwebbridge", String.format("addTest %s", testName));
        testLibrary.addTest(testName);
    }

    @JavascriptInterface
    public static void addInfoToSend(String key, String value) {
        testLibrary.addInfoToSend(key, value);
    }

    @JavascriptInterface
    public static void sendInfoToServer(String basePath) {
        testLibrary.sendInfoToServer(basePath);
    }

    @JavascriptInterface
    public static void setTestOptions(final String testOptionsString) {
        AttribioFactory.getLogger().verbose("TestLibraryBridge setTestOptions: %s", testOptionsString);

        try {
            AttribioTestOptions attribioTestOptions = new AttribioTestOptions();
            JSONObject jsonAttribioTestOptions = new JSONObject(testOptionsString);

            Object baseUrlField = jsonAttribioTestOptions.get("baseUrl");
            Object gdprUrlField = jsonAttribioTestOptions.get("gdprUrl");
            Object subscriptionUrlField = jsonAttribioTestOptions.get("subscriptionUrl");
            Object basePathField = jsonAttribioTestOptions.get("basePath");
            Object gdprPathField = jsonAttribioTestOptions.get("gdprPath");
            Object subscriptionPathField = jsonAttribioTestOptions.get("subscriptionPath");
            Object useTestConnectionOptionsField = jsonAttribioTestOptions.get("useTestConnectionOptions");
            Object timerIntervalInMillisecondsField = jsonAttribioTestOptions.get("timerIntervalInMilliseconds");
            Object timerStartInMillisecondsField = jsonAttribioTestOptions.get("timerStartInMilliseconds");
            Object sessionIntervalInMillisecondsField = jsonAttribioTestOptions.get("sessionIntervalInMilliseconds");
            Object subsessionIntervalInMillisecondsField = jsonAttribioTestOptions.get("subsessionIntervalInMilliseconds");
            Object teardownField = jsonAttribioTestOptions.get("teardown");
            Object tryInstallReferrerField = jsonAttribioTestOptions.get("tryInstallReferrer");
            Object noBackoffWaitField = jsonAttribioTestOptions.get("noBackoffWait");
            Object hasContextField = jsonAttribioTestOptions.get("hasContext");

            String gdprUrl = AttribioBridgeUtil.fieldToString(gdprUrlField);
            if (gdprUrl != null) {
                attribioTestOptions.gdprUrl = gdprUrl;
            }

            String baseUrl = AttribioBridgeUtil.fieldToString(baseUrlField);
            if (baseUrl != null) {
                attribioTestOptions.baseUrl = baseUrl;
            }

            String subscriptionUrl = AttribioBridgeUtil.fieldToString(subscriptionUrlField);
            if (subscriptionUrl != null) {
                attribioTestOptions.subscriptionUrl = subscriptionUrl;
            }

            String basePath = AttribioBridgeUtil.fieldToString(basePathField);
            if (basePath != null) {
                attribioTestOptions.basePath = basePath;
            }

            String gdprPath = AttribioBridgeUtil.fieldToString(gdprPathField);
            if (gdprPath != null) {
                attribioTestOptions.gdprPath = gdprPath;
            }

            String subscriptionPath = AttribioBridgeUtil.fieldToString(subscriptionPathField);
            if (subscriptionPath != null) {
                attribioTestOptions.subscriptionPath = subscriptionPath;
            }

            Long timerIntervalInMilliseconds = AttribioBridgeUtil.fieldToLong(timerIntervalInMillisecondsField);
            if (timerIntervalInMilliseconds != null) {
                attribioTestOptions.timerIntervalInMilliseconds = timerIntervalInMilliseconds;
            }

            Long timerStartInMilliseconds = AttribioBridgeUtil.fieldToLong(timerStartInMillisecondsField);
            if (timerStartInMilliseconds != null) {
                attribioTestOptions.timerStartInMilliseconds = timerStartInMilliseconds;
            }

            Long sessionIntervalInMilliseconds = AttribioBridgeUtil.fieldToLong(sessionIntervalInMillisecondsField);
            if (sessionIntervalInMilliseconds != null) {
                attribioTestOptions.sessionIntervalInMilliseconds = sessionIntervalInMilliseconds;
            }

            Long subsessionIntervalInMilliseconds = AttribioBridgeUtil.fieldToLong(subsessionIntervalInMillisecondsField);
            if (subsessionIntervalInMilliseconds != null) {
                attribioTestOptions.subsessionIntervalInMilliseconds = subsessionIntervalInMilliseconds;
            }

            Boolean teardown = AttribioBridgeUtil.fieldToBoolean(teardownField);
            if (teardown != null) {
                attribioTestOptions.teardown = teardown;
            }

            Boolean tryInstallReferrer = AttribioBridgeUtil.fieldToBoolean(tryInstallReferrerField);
            if (tryInstallReferrer != null) {
                attribioTestOptions.tryInstallReferrer = tryInstallReferrer;
            }

            Boolean noBackoffWait = AttribioBridgeUtil.fieldToBoolean(noBackoffWaitField);
            if (noBackoffWait != null) {
                attribioTestOptions.noBackoffWait = noBackoffWait;
            }

            Boolean hasContext = AttribioBridgeUtil.fieldToBoolean(hasContextField);
            if (hasContext != null && hasContext.booleanValue()) {
                attribioTestOptions.context = application.getApplicationContext();
            }

            Attribio.setTestOptions(attribioTestOptions);

            Boolean useTestConnectionOptions = AttribioBridgeUtil.fieldToBoolean(useTestConnectionOptionsField);
            if (useTestConnectionOptions != null) {
                TestConnectionOptions.setTestConnectionOptions();
            }
        } catch (Exception e) {
            AttribioFactory.getLogger().error("AttribioBridgeInstance setTestOptions: %s", e.getMessage());
        }
    }

    private static void execRawTestCommandCallback(final WebView webView, final String commandName, final int order, final String json) {
        if (webView == null) {
            return;
        }

        String command = null;
        try {
            // need to URL encode, because webView.loadUrl will Url decode it
            command = "javascript:" + commandName + "(" + order + ", " + URLEncoder.encode(json,"UTF-8") + ");";
        } catch (UnsupportedEncodingException e) {
            Log.d("testappwebbridge", "execRawTestCommandCallback: " + e.getMessage());
            // fallback to no url encode
            command = "javascript:" + commandName + "(" + order + ", " + json + ");";
        }

        final String finalCommand = command;
        webView.post(new Runnable() {
            @Override
            public void run() {
                webView.loadUrl(finalCommand);
            }
        });
    }
}

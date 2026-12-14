package com.attribio.sdk.oaid;

import static com.attribio.sdk.oaid.Util.readCertFromAssetFile;

import android.content.Context;

import com.attribio.sdk.AttribioFactory;
import com.attribio.sdk.ILogger;
import com.attribio.sdk.scheduler.AsyncTaskExecutor;
import com.bun.miitmdid.core.MdidSdkHelper;

import java.util.Map;

public class AttribioOaid {
    static boolean isOaidToBeRead = false;
    static boolean isMsaSdkAvailable = false;

    public static void readOaid() {
        isOaidToBeRead = true;
    }

    public static void readOaid(Context context) {
        ILogger logger = AttribioFactory.getLogger();
        readOaid();

        try {
            System.loadLibrary("msaoaidsec");
            String certificate = readCertFromAssetFile(context, logger);
            isMsaSdkAvailable = MdidSdkHelper.InitCert(context, certificate);
        } catch (Throwable t) {
            isMsaSdkAvailable = false;
            logger.debug("Attribio", "Error during msa sdk initialization " + t.getMessage());
        }
    }

    public static void getOaid(final Context context, final OnOaidReadListener listener) {
        ILogger logger = AttribioFactory.getLogger();
        if (listener == null) {
            logger.error("onOaidReadListener cannot be null");
            return;
        }
        if (context == null) {
            logger.error("context cannot be null");
            return;
        }

        new AsyncTaskExecutor<Context, OaidResult>(){
            @Override
            protected OaidResult doInBackground(Context[] contexts) {
                readOaid(context);
                OaidResult oaidResult = new OaidResult();
                Map<String, String> oaidParameters = Util.getOaidParameters(context, logger);
                if (oaidParameters != null && oaidParameters.get("oaid") != null) {
                    oaidResult.oaid = oaidParameters.get("oaid");
                } else {
                    oaidResult.error = "Failed to read OAID";
                }
                return oaidResult;
            }

            @Override
            protected void onPostExecute(OaidResult oaidResult) {
                if (oaidResult.oaid != null) {
                    listener.onOaidRead(oaidResult.oaid);
                } else {
                    listener.onFail(oaidResult.error);
                }
            }
        }.execute(context);
    }


    public static void doNotReadOaid() {
        isOaidToBeRead = false;
    }
}

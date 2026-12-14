package com.attribio.sdk.samsung;

import android.content.Context;

import com.attribio.sdk.AttribioFactory;
import com.attribio.sdk.ReferrerDetails;
import com.attribio.sdk.scheduler.AsyncTaskExecutor;


public class AttribioSamsungReferrer {

   static boolean shouldReadSamsungReferrer = true;

   /**
    * Called to get Samsung Install Referrer.
    *
    * @param context Application context
    * @param onSamsungInstallReferrerReadListener Callback to obtain install referrer.
    */
   public static void getSamsungInstallReferrer(final Context context, final OnSamsungInstallReferrerReadListener onSamsungInstallReferrerReadListener) {

       if (onSamsungInstallReferrerReadListener == null){
           AttribioFactory.getLogger().error("onSamsungInstallReferrerReadListener can not be null");
           return;
       }

       new AsyncTaskExecutor<Context, SamsungInstallReferrerResult>() {
           @Override
           protected SamsungInstallReferrerResult doInBackground(Context[] contexts) {
               try {
                   return SamsungReferrerClient.getReferrer(context, AttribioFactory.getLogger(),2000);
               } catch (Exception exception) {
                   return new SamsungInstallReferrerResult(exception.getMessage());
               }
           }

           @Override
           protected void onPostExecute(SamsungInstallReferrerResult samsungInstallReferrerResult) {
               if (samsungInstallReferrerResult != null) {
                   if (samsungInstallReferrerResult.samsungInstallReferrerDetails != null) {
                       onSamsungInstallReferrerReadListener.onSamsungInstallReferrerRead(samsungInstallReferrerResult.samsungInstallReferrerDetails);
                   } else if (samsungInstallReferrerResult.error != null) {
                       onSamsungInstallReferrerReadListener.onFail(samsungInstallReferrerResult.error);
                   }else {
                       onSamsungInstallReferrerReadListener.onFail("SamsungReferrer getInstallReferrer: samsungInstallReferrerDetails is null");
                   }
               }else {
                   onSamsungInstallReferrerReadListener.onFail("SamsungReferrer getInstallReferrer: samsungInstallReferrerResult is null");
               }
           }
       }.execute(context);
   }

   public static void readSamsungReferrer(Context context) {
      shouldReadSamsungReferrer = true;
   }

   public static void doNotReadSamsungReferrer() {
      shouldReadSamsungReferrer = false;
   }
}

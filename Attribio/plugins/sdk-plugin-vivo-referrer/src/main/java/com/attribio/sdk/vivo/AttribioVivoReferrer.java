package com.attribio.sdk.vivo;

import android.content.Context;

import com.attribio.sdk.AttribioFactory;
import com.attribio.sdk.ReferrerDetails;
import com.attribio.sdk.scheduler.AsyncTaskExecutor;

public class AttribioVivoReferrer {

   static boolean shouldReadVivoReferrer = true;

   /**
    * Called to get Vivo Install Referrer.
    *
    * @param context Application context
    * @param onVivoInstallReferrerReadListener Callback to obtain install referrer.
    */
   public static void getVivoInstallReferrer(final Context context, final OnVivoInstallReferrerReadListener onVivoInstallReferrerReadListener) {
      if (onVivoInstallReferrerReadListener == null){
         AttribioFactory.getLogger().error("onVivoInstallReferrerReadListener can not be null");
         return;
      }

      new AsyncTaskExecutor<Context, VivoInstallReferrerResult>() {
         @Override
         protected VivoInstallReferrerResult doInBackground(Context[] contexts) {
            try {
               return VivoReferrerClient.getReferrer(context, AttribioFactory.getLogger());
            } catch (Exception exception) {
               return new VivoInstallReferrerResult(exception.getMessage());
            }
         }

         @Override
         protected void onPostExecute(VivoInstallReferrerResult vivoInstallReferrerResult) {
            if (vivoInstallReferrerResult != null) {
               if (vivoInstallReferrerResult.vivoInstallReferrerDetails != null) {
                  onVivoInstallReferrerReadListener.onVivoInstallReferrerRead(vivoInstallReferrerResult.vivoInstallReferrerDetails);
               } else if (vivoInstallReferrerResult.error != null) {
                  onVivoInstallReferrerReadListener.onFail(vivoInstallReferrerResult.error);
               } else {
                  onVivoInstallReferrerReadListener.onFail("VivoReferrer getInstallReferrer: xiaomiInstallReferrerDetails is null");
               }
            } else {
               onVivoInstallReferrerReadListener.onFail("VivoReferrer getInstallReferrer: vivoInstallReferrerResult is null");
            }
         }
      }.execute(context);
   }


   public static void readVivoReferrer(Context context) {
      shouldReadVivoReferrer = true;
   }

   public static void doNotReadVivoReferrer() {
      shouldReadVivoReferrer = false;
   }
}

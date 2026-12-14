package com.attribio.sdk.huawei;

import android.content.Context;

import com.attribio.sdk.AttribioFactory;
import com.attribio.sdk.ReferrerDetails;
import com.attribio.sdk.scheduler.AsyncTaskExecutor;

public class AttribioHuaweiReferrer {

   static boolean shouldReadHuaweiReferrer = true;

   /**
    * Called to get Huawei Install Referrer.
    *
    * @param context Application context
    * @param onHuaweiInstallReferrerReadListener Callback to obtain install referrer.
    */
   public static void getHuaweiAppGalleryInstallReferrer(final Context context, final OnHuaweiInstallReferrerReadListener onHuaweiInstallReferrerReadListener) {
      if (onHuaweiInstallReferrerReadListener == null){
         AttribioFactory.getLogger().error("onHuaweiInstallReferrerReadListener can not be null");
         return;
      }
      new AsyncTaskExecutor<Context, HuaweiInstallReferrerResult>() {
         @Override
         protected HuaweiInstallReferrerResult doInBackground(Context[] contexts) {
            try {
               return HuaweiReferrerClient.getHuaweiAppGalleryInstallReferrer(context, AttribioFactory.getLogger());
            } catch (Exception exception) {
               return new HuaweiInstallReferrerResult(exception.getMessage());
            }
         }

         @Override
         protected void onPostExecute(HuaweiInstallReferrerResult huaweiInstallReferrerResult) {
            if (huaweiInstallReferrerResult != null) {
               if (huaweiInstallReferrerResult.huaweiInstallReferrerDetails != null) {
                  onHuaweiInstallReferrerReadListener.onInstallReferrerDetailsRead(huaweiInstallReferrerResult.huaweiInstallReferrerDetails);
               } else if (huaweiInstallReferrerResult.error != null) {
                  onHuaweiInstallReferrerReadListener.onFail(huaweiInstallReferrerResult.error);
               }else {
                  onHuaweiInstallReferrerReadListener.onFail("HuaweiReferrer getInstallReferrer: huaweiInstallReferrerDetails is null");
               }
            }else {
               onHuaweiInstallReferrerReadListener.onFail("HuaweiReferrer getInstallReferrer: huaweiInstallReferrerResult is null");
            }
         }
      }.execute(context);
   }

   public static void getHuaweiAdsInstallReferrer(final Context context, final OnHuaweiInstallReferrerReadListener onHuaweiInstallReferrerReadListener) {
      if (onHuaweiInstallReferrerReadListener == null){
         AttribioFactory.getLogger().error("onHuaweiInstallReferrerReadListener can not be null");
         return;
      }
      new AsyncTaskExecutor<Context, HuaweiInstallReferrerResult>() {
         @Override
         protected HuaweiInstallReferrerResult doInBackground(Context[] contexts) {
            try {
               return HuaweiReferrerClient.getHuaweiAdsInstallReferrer(context, AttribioFactory.getLogger());
            } catch (Exception exception) {
               return new HuaweiInstallReferrerResult(exception.getMessage());
            }
         }
         @Override
         protected void onPostExecute(HuaweiInstallReferrerResult huaweiInstallReferrerResult) {
            if (huaweiInstallReferrerResult != null) {
               if (huaweiInstallReferrerResult.huaweiInstallReferrerDetails != null) {
                  onHuaweiInstallReferrerReadListener.onInstallReferrerDetailsRead(huaweiInstallReferrerResult.huaweiInstallReferrerDetails);
               } else if (huaweiInstallReferrerResult.error != null) {
                  onHuaweiInstallReferrerReadListener.onFail(huaweiInstallReferrerResult.error);
               }else {
                  onHuaweiInstallReferrerReadListener.onFail("HuaweiReferrer getInstallReferrer: huaweiInstallReferrerDetails is null");
               }
            }else {
               onHuaweiInstallReferrerReadListener.onFail("HuaweiReferrer getInstallReferrer: huaweiInstallReferrerResult is null");
            }
         }
      }.execute(context);

   }

   public static void readHuaweiReferrer(Context context) {
      shouldReadHuaweiReferrer = true;
   }

   public static void doNotReadHuaweiReferrer() {
      shouldReadHuaweiReferrer = false;
   }
}

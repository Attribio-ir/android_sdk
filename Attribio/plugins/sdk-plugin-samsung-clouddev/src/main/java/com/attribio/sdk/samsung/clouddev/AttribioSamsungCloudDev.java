package com.attribio.sdk.samsung.clouddev;

import android.content.Context;

public class AttribioSamsungCloudDev {

   static boolean shouldUseSamsungCloudDevSdk = true;

   public static void useSamsungCloudDevSdk(Context context) {
      shouldUseSamsungCloudDevSdk = true;
   }

   public static void doNotUseSamsungCloudDevSdk() {
      shouldUseSamsungCloudDevSdk = false;
   }
}

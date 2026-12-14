package com.attribio.sdk.meta;

import android.content.Context;

import com.attribio.sdk.ILogger;
import com.attribio.sdk.ReferrerDetails;

public class Util {
   public synchronized static ReferrerDetails getMetaInstallReferrerDetails(Context context, String fbAppId, ILogger logger) {
      if (!AttribioMetaReferrer.shouldReadMetaReferrer) {
         return null;
      }

      logger.info("getMetaInstallReferrerDetails invoked");

      MetaInstallReferrerResult metaInstallReferrerResult = MetaReferrerClient.getMetaInstallReferrer(context, fbAppId, logger, true);
      if (metaInstallReferrerResult == null) {
         return null;
      }
      if (metaInstallReferrerResult.metaInstallReferrerDetails == null) {
         return null;
      }
      MetaInstallReferrerDetails metaInstallReferrerDetails = metaInstallReferrerResult.metaInstallReferrerDetails;
      return new ReferrerDetails(
              metaInstallReferrerDetails.installReferrer,
              metaInstallReferrerDetails.actualTimestampInSec,
              metaInstallReferrerDetails.isClick);
   }
}

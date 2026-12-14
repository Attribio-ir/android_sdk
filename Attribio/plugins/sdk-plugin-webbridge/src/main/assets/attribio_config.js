function AttribioConfig(appToken, environment, legacy) {
  this.allowSuppressLogLevel = null;

  if (arguments.length === 2) {
    // new format does not require bridge as first parameter
    this.appToken = appToken;
    this.environment = environment;
  } else if (arguments.length === 3) {
    // new format with allowSuppressLogLevel
    if (typeof legacy == typeof true) {
      this.appToken = appToken;
      this.environment = environment;
      this.allowSuppressLogLevel = legacy;
    } else {
      // old format with first argument being the bridge instance
      this.bridge = appToken;
      this.appToken = environment;
      this.environment = legacy;
    }
  }

  this.isSendingInBackgroundEnabled = null;
  this.logLevel = null;
  this.sdkPrefix = null;
  this.processName = null;
  this.defaultTracker = null;
  this.externalDeviceId = null;
  this.attributionCallbackName = null;
  this.attributionCallbackFunction = null;
  this.thirdPartySharingSettingsChangedCallbackName = null;
  this.thirdPartySharingSettingsChangedCallbackFunction = null;
  this.isCostDataInAttributionEnabled = null;
  this.eventSuccessCallbackName = null;
  this.eventSuccessCallbackFunction = null;
  this.eventFailureCallbackName = null;
  this.eventFailureCallbackFunction = null;
  this.sessionSuccessCallbackName = null;
  this.sessionSuccessCallbackFunction = null;
  this.sessionFailureCallbackName = null;
  this.sessionFailureCallbackFunction = null;
  this.isOpeningDeferredDeeplinkEnabled = null;
  this.deferredDeeplinkCallbackName = null;
  this.deferredDeeplinkCallbackFunction = null;
  this.remoteTriggerCallbackName = null;
  this.remoteTriggerCallbackFunction = null;
  this.fbPixelDefaultEventToken = null;
  this.fbPixelMapping = [];
  this.urlStrategyDomains = [];
  this.useSubdomains = null;
  this.isDataResidency = null;
  this.isPreinstallTrackingEnabled = null;
  this.preinstallFilePath = null;
  this.coppaComplianceEnabled = null;
  this.playStoreKidsComplianceEnabled = null;
  this.fbAppId = null;
  this.shouldReadDeviceIdsOnce = null;
  this.eventDeduplicationIdsMaxSize = null;
  this.isFirstSessionDelayEnabled = null;
  this.storeInfo = null;
  this.isAppSetIdReadingEnabled = null;
  this.isFbIdReadingEnabled = null;
}

AttribioConfig.EnvironmentSandbox = 'sandbox';
AttribioConfig.EnvironmentProduction = 'production';

((AttribioConfig.LogLevelVerbose = 'VERBOSE'),
  (AttribioConfig.LogLevelDebug = 'DEBUG'),
  (AttribioConfig.LogLevelInfo = 'INFO'),
  (AttribioConfig.LogLevelWarn = 'WARN'),
  (AttribioConfig.LogLevelError = 'ERROR'),
  (AttribioConfig.LogLevelAssert = 'ASSERT'),
  (AttribioConfig.LogLevelSuppress = 'SUPPRESS'),
  (AttribioConfig.prototype.getBridge = function () {
    return this.bridge;
  }));

AttribioConfig.prototype.enableSendingInBackground = function () {
  this.isSendingInBackgroundEnabled = true;
};

AttribioConfig.prototype.setLogLevel = function (logLevel) {
  this.logLevel = logLevel;
};

AttribioConfig.prototype.getSdkPrefix = function () {
  return this.sdkPrefix;
};

AttribioConfig.prototype.setSdkPrefix = function (sdkPrefix) {
  this.sdkPrefix = sdkPrefix;
};

AttribioConfig.prototype.setProcessName = function (processName) {
  this.processName = processName;
};

AttribioConfig.prototype.setDefaultTracker = function (defaultTracker) {
  this.defaultTracker = defaultTracker;
};

AttribioConfig.prototype.setExternalDeviceId = function (externalDeviceId) {
  this.externalDeviceId = externalDeviceId;
};

AttribioConfig.prototype.setAttributionCallback = function (callback) {
  if (typeof callback === 'string' || callback instanceof String) {
    this.attributionCallbackName = callback;
  } else {
    this.attributionCallbackName = 'Attribio.getConfig().attribio_attributionCallback';
    this.attributionCallbackFunction = callback;
  }
};

AttribioConfig.prototype.attribio_attributionCallback = function (attribution) {
  if (this.attributionCallbackFunction) {
    this.attributionCallbackFunction(attribution);
  }
};

AttribioConfig.prototype.setThirdPartySharingSettingsChangedCallback = function (callback) {
  if (typeof callback === 'string' || callback instanceof String) {
    this.thirdPartySharingSettingsChangedCallbackName = callback;
  } else {
    this.thirdPartySharingSettingsChangedCallbackName =
      'Attribio.getConfig().attribio_thirdPartySharingSettingsChangedCallback';
    this.thirdPartySharingSettingsChangedCallbackFunction = callback;
  }
};

AttribioConfig.prototype.attribio_thirdPartySharingSettingsChangedCallback = function (result) {
  if (this.thirdPartySharingSettingsChangedCallbackFunction) {
    this.thirdPartySharingSettingsChangedCallbackFunction(result);
  }
};

AttribioConfig.prototype.enableCostDataInAttribution = function () {
  this.isCostDataInAttributionEnabled = true;
};

AttribioConfig.prototype.setEventSuccessCallback = function (callback) {
  if (typeof callback === 'string' || callback instanceof String) {
    this.eventSuccessCallbackName = callback;
  } else {
    this.eventSuccessCallbackName = 'Attribio.getConfig().attribio_eventSuccessCallback';
    this.eventSuccessCallbackFunction = callback;
  }
};

AttribioConfig.prototype.attribio_eventSuccessCallback = function (eventSuccess) {
  if (this.eventSuccessCallbackFunction) {
    this.eventSuccessCallbackFunction(eventSuccess);
  }
};

AttribioConfig.prototype.setEventFailureCallback = function (callback) {
  if (typeof callback === 'string' || callback instanceof String) {
    this.eventFailureCallbackName = callback;
  } else {
    this.eventFailureCallbackName = 'Attribio.getConfig().attribio_eventFailureCallback';
    this.eventFailureCallbackFunction = callback;
  }
};

AttribioConfig.prototype.attribio_eventFailureCallback = function (eventFailure) {
  if (this.eventFailureCallbackFunction) {
    this.eventFailureCallbackFunction(eventFailure);
  }
};

AttribioConfig.prototype.setSessionSuccessCallback = function (callback) {
  if (typeof callback === 'string' || callback instanceof String) {
    this.sessionSuccessCallbackName = callback;
  } else {
    this.sessionSuccessCallbackName = 'Attribio.getConfig().attribio_sessionSuccessCallback';
    this.sessionSuccessCallbackFunction = callback;
  }
};

AttribioConfig.prototype.attribio_sessionSuccessCallback = function (sessionSuccess) {
  if (this.sessionSuccessCallbackFunction) {
    this.sessionSuccessCallbackFunction(sessionSuccess);
  }
};

AttribioConfig.prototype.setSessionFailureCallback = function (callback) {
  if (typeof callback === 'string' || callback instanceof String) {
    this.sessionFailureCallbackName = callback;
  } else {
    this.sessionFailureCallbackName = 'Attribio.getConfig().attribio_sessionFailureCallback';
    this.sessionFailureCallbackFunction = callback;
  }
};

AttribioConfig.prototype.attribio_sessionFailureCallback = function (sessionFailure) {
  if (this.sessionFailureCallbackFunction) {
    this.sessionFailureCallbackFunction(sessionFailure);
  }
};

AttribioConfig.prototype.disableDeferredDeeplinkOpening = function () {
  this.isOpeningDeferredDeeplinkEnabled = false;
};

AttribioConfig.prototype.setDeferredDeeplinkCallback = function (callback) {
  if (typeof callback === 'string' || callback instanceof String) {
    this.deferredDeeplinkCallbackName = callback;
  } else {
    this.deferredDeeplinkCallbackName = 'Attribio.getConfig().attribio_deferredDeeplinkCallback';
    this.deferredDeeplinkCallbackFunction = callback;
  }
};

AttribioConfig.prototype.attribio_deferredDeeplinkCallback = function (deeplink) {
  if (this.deferredDeeplinkCallbackFunction) {
    this.deferredDeeplinkCallbackFunction(deeplink);
  }
};

AttribioConfig.prototype.setRemoteTriggerCallback = function (callback) {
  if (typeof callback === 'string' || callback instanceof String) {
    this.remoteTriggerCallbackName = callback;
  } else {
    this.remoteTriggerCallbackName = 'Attribio.getConfig().attribio_remoteTriggerCallback';
    this.remoteTriggerCallbackFunction = callback;
  }
};

AttribioConfig.prototype.attribio_remoteTriggerCallback = function (remoteTrigger) {
  if (this.remoteTriggerCallbackFunction) {
    this.remoteTriggerCallbackFunction(remoteTrigger);
  }
};

AttribioConfig.prototype.setReadMobileEquipmentIdentity = function (readMobileEquipmentIdentity) {};

AttribioConfig.prototype.setFbPixelDefaultEventToken = function (fbPixelDefaultEventToken) {
  this.fbPixelDefaultEventToken = fbPixelDefaultEventToken;
};

AttribioConfig.prototype.addFbPixelMapping = function (fbEventNameKey, adjEventTokenValue) {
  this.fbPixelMapping.push(fbEventNameKey);
  this.fbPixelMapping.push(adjEventTokenValue);
};

AttribioConfig.prototype.setUrlStrategy = function (urlStrategyDomains, useSubdomains, isDataResidency) {
  this.urlStrategyDomains = urlStrategyDomains;
  this.useSubdomains = useSubdomains;
  this.isDataResidency = isDataResidency;
};

AttribioConfig.prototype.enablePreinstallTracking = function () {
  this.isPreinstallTrackingEnabled = true;
};

AttribioConfig.prototype.setPreinstallFilePath = function (preinstallFilePath) {
  this.preinstallFilePath = preinstallFilePath;
};

AttribioConfig.prototype.enableCoppaCompliance = function () {
  this.coppaComplianceEnabled = true;
};

AttribioConfig.prototype.enablePlayStoreKidsCompliance = function () {
  this.playStoreKidsComplianceEnabled = true;
};

AttribioConfig.prototype.setFbAppId = function (fbAppId) {
  this.fbAppId = fbAppId;
};

AttribioConfig.prototype.readDeviceIdsOnce = function () {
  this.shouldReadDeviceIdsOnce = true;
};

AttribioConfig.prototype.setEventDeduplicationIdsMaxSize = function (eventDeduplicationIdsMaxSize) {
  this.eventDeduplicationIdsMaxSize = eventDeduplicationIdsMaxSize;
};

AttribioConfig.prototype.enableFirstSessionDelay = function () {
  this.isFirstSessionDelayEnabled = true;
};

AttribioConfig.prototype.setStoreInfo = function (storeInfo) {
  this.storeInfo = JSON.stringify(storeInfo);
};

AttribioConfig.prototype.disableAppSetIdReading = function () {
  this.isAppSetIdReadingEnabled = false;
};

AttribioConfig.prototype.disableFbIdReading = function () {
  this.isFbIdReadingEnabled = false;
};

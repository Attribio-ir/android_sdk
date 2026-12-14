// originally copied from cordova test app

/*
 * A note on scheduling:
 *
 * Callbacks sent from Java -> Javascript through PluginResult are by nature not ordered.
 *  scheduleCommand(command) tries to receive commands and schedule them in an array (this.savedCommand)
 *  that would be executed based on what `this.nextToSendCounter` specifies.
 *
 * Sorting mechanism goes as follows
 * - When receiving a new command...
 *   * if the new command is in order, send it immediately.
 *   * If the new command is not in order
 *     * Store it in a list
 *     * Check the list if it contains the next command to send
 * - After sending a command...
 *     * Check the list if it contains the next command to send
 *
 * So this system is rechecking the list for items to send on two events:
 * - When a new not-in-order object is added.
 * - After a successful send
 */
// TODO use anonymous object instead
function AttribioTestOptions() {
  this.hasContext = false;
  this.baseUrl = null;
  this.gdprUrl = null;
  this.subscriptionUrl = null;
  this.basePath = null;
  this.gdprPath = null;
  this.subscriptionPath = null;
  this.useTestConnectionOptions = null;
  this.timerIntervalInMilliseconds = null;
  this.timerStartInMilliseconds = null;
  this.sessionIntervalInMilliseconds = null;
  this.subsessionIntervalInMilliseconds = null;
  this.teardown = null;
  this.teardown = null;
  this.tryInstallReferrer = null;
  this.noBackoffWait = null;
}

// A wrapper for a command received from test server
function AttribioCommand(functionName, params, order) {
  this.functionName = functionName;
  this.params = params;
  this.order = order;
}

function CommandExecutor(baseUrl, gdprUrl) {
  this.attribioCommandExecutor = new AttribioCommandExecutor(baseUrl, gdprUrl);
}

CommandExecutor.prototype.scheduleCommand = function (className, functionName, params, order) {
  switch (className) {
    case 'Attribio':
      var command = new AttribioCommand(functionName, params, order);
      this.attribioCommandExecutor.scheduleCommand(command);
      break;
  }
};

function AttribioCommandExecutor(baseUrl, gdprUrl) {
  this.baseUrl = baseUrl;
  this.gdprUrl = gdprUrl;
  this.subscriptionUrl = baseUrl; // TODO: for now, consider making it separate
  this.basePath = null;
  this.gdprPath = null;
  this.subscriptionPath = null;
  this.savedConfigs = {};
  this.savedCommands = [];
  this.nextToSendCounter = 0;
}

// First point of entry for scheduling commands. Takes a 'AttribioCommand {command}' parameter
AttribioCommandExecutor.prototype.scheduleCommand = function (command) {
  console.log(
    'AttribioCommandExecutorscheduleCommand: nextToSendCounter: ' +
      this.nextToSendCounter +
      ', command: ' +
      JSON.stringify(command),
  );

  // If the command is in order, send in immediately
  if (command.order === this.nextToSendCounter) {
    this.executeCommand(command, -1);
    return;
  }

  // Not in order, schedule it
  this.savedCommands.push(command);

  // Recheck list
  this.checkList();
};

// Check the list of commands to see which one is in order
AttribioCommandExecutor.prototype.checkList = function () {
  for (var i = 0; i < this.savedCommands.length; i++) {
    var command = this.savedCommands[i];

    if (command.order === this.nextToSendCounter) {
      this.executeCommand(command, i);
      return;
    }
  }
};

// Execute the command. This will always be invoked either from:
//  - checkList() after scheduling a command
//  - scheduleCommand() only if the package was in order
//
// (AttribioCommand {command}) : The command to be executed
// (Number {idx})            : index of the command in the schedule list. -1 if it was sent directly
AttribioCommandExecutor.prototype.executeCommand = function (command, idx) {
  console.log(`[*] executeCommand(): ${JSON.stringify(command)}`);

  switch (command.functionName) {
    case 'testOptions':
      this.testOptions(command.params);
      break;
    case 'config':
      this.config(command.params);
      break;
    case 'start':
      this.start(command.params);
      break;
    case 'resume':
      this.resume(command.params);
      break;
    case 'pause':
      this.pause(command.params);
      break;
    case 'setEnabled':
      this.setEnabled(command.params);
      break;
    case 'setOfflineMode':
      this.setOfflineMode(command.params);
      break;
    case 'openDeeplink':
      this.openDeeplink(command.params);
      break;
    case 'gdprForgetMe':
      this.gdprForgetMe(command.params);
      break;
    case 'attributionGetter':
      this.attributionGetter(command.params);
      break;
    case 'attributionGetterWithTimeout':
      this.attributionGetterWithTimeout(command.params);
      break;
    case 'adidGetter':
      this.adidGetter(command.params);
      break;
    case 'adidGetterWithTimeout':
      this.adidGetterWithTimeout(command.params);
      break;
    case 'endFirstSessionDelay':
      this.endFirstSessionDelay(command.params);
      break;
    case 'coppaComplianceInDelay':
      this.coppaComplianceInDelay(command.params);
      break;
    case 'playStoreKidsComplianceInDelay':
      this.playStoreKidsComplianceInDelay(command.params);
      break;
    case 'externalDeviceIdInDelay':
      this.externalDeviceIdInDelay(command.params);
      break;
    case 'sdkVersionGetter':
      this.sdkVersionGetter(command.params);
      break;
    case 'googleAdIdGetter':
      this.googleAdIdGetter(command.params);
      break;
    case 'amazonAdIdGetter':
      this.amazonAdIdGetter(command.params);
      break;
    case 'tpsSettingsGetter':
      this.tpsSettingsGetter(command.params);
      break;
      break;
  }

  this.nextToSendCounter++;

  // If idx != -1, it means it was not sent directly. Delete its instance from the scheduling array
  if (idx != -1) {
    this.savedCommands.splice(idx, 1);
  }

  // Recheck the list
  this.checkList();
};

AttribioCommandExecutor.prototype.testOptions = function (params) {
  var testOptions = new AttribioTestOptions();
  testOptions.baseUrl = this.baseUrl;
  testOptions.gdprUrl = this.gdprUrl;
  testOptions.subscriptionUrl = this.baseUrl; // TODO: for now, consider making it separate
  if ('basePath' in params) {
    this.basePath = getFirstParameterValue(params, 'basePath');
    this.gdprPath = getFirstParameterValue(params, 'basePath');
    this.subscriptionPath = getFirstParameterValue(params, 'basePath');
  }
  if ('timerInterval' in params) {
    testOptions.timerIntervalInMilliseconds = getFirstParameterValue(params, 'timerInterval').toString();
  }
  if ('timerStart' in params) {
    testOptions.timerStartInMilliseconds = getFirstParameterValue(params, 'timerStart').toString();
  }
  if ('sessionInterval' in params) {
    testOptions.sessionIntervalInMilliseconds = getFirstParameterValue(params, 'sessionInterval').toString();
  }
  if ('subsessionInterval' in params) {
    testOptions.subsessionIntervalInMilliseconds = getFirstParameterValue(params, 'subsessionInterval').toString();
  }
  if ('tryInstallReferrer' in params) {
    testOptions.tryInstallReferrer = getFirstParameterValue(params, 'tryInstallReferrer').toString();
  }
  if ('noBackoffWait' in params) {
    testOptions.noBackoffWait = getFirstParameterValue(params, 'noBackoffWait').toString();
  }
  if ('teardown' in params) {
    var teardownOptions = getValueFromKey(params, 'teardown');
    for (var i = 0; i < teardownOptions.length; i++) {
      var option = teardownOptions[i];

      if ('resetSdk' === option) {
        testOptions.teardown = true;
        testOptions.basePath = this.basePath;
        testOptions.gdprPath = this.gdprPath;
        testOptions.subscriptionPath = this.basePath; // TODO: for now, consider making it separate
        testOptions.useTestConnectionOptions = true;
        Attribio.teardown();
      }

      if ('deleteState' === option) {
        testOptions.hasContext = true;
      }

      if ('resetTest' === option) {
        this.savedConfigs = {};
        testOptions.timerIntervalInMilliseconds = (-1).toString();
        testOptions.timerStartInMilliseconds = (-1).toString();
        testOptions.sessionIntervalInMilliseconds = (-1).toString();
        testOptions.subsessionIntervalInMilliseconds = (-1).toString();
      }
      if ('sdk' === option) {
        testOptions.teardown = true;
        testOptions.basePath = null;
        testOptions.gdprPath = null;
        testOptions.subscriptionPath = null;
        testOptions.useTestConnectionOptions = false;
        Attribio.teardown();
      }
      if ('test' === option) {
        this.savedConfigs = null;
        testOptions.timerIntervalInMilliseconds = (-1).toString();
        testOptions.timerStartInMilliseconds = (-1).toString();
        testOptions.sessionIntervalInMilliseconds = (-1).toString();
        testOptions.subsessionIntervalInMilliseconds = (-1).toString();
      }
    }
  }

  console.log(`AttribioCommandExecutor testOptions: ${JSON.stringify(testOptions)}`);

  TestLibrary.setTestOptions(testOptions);
};

AttribioCommandExecutor.prototype.config = function (params) {
  var configNumber = 0;
  if ('configName' in params) {
    var configName = getFirstParameterValue(params, 'configName');
    configNumber = parseInt(configName.substr(configName.length - 1));
  }

  var attribioConfig;
  if (configNumber in this.savedConfigs) {
    attribioConfig = this.savedConfigs[configNumber];
  } else {
    var environment = getFirstParameterValue(params, 'environment');
    var appToken = getFirstParameterValue(params, 'appToken');

    attribioConfig = new AttribioConfig(appToken, environment);
    attribioConfig.setLogLevel(AttribioConfig.LogLevelVerbose);

    this.savedConfigs[configNumber] = attribioConfig;
  }

  if ('logLevel' in params) {
    var logLevelS = getFirstParameterValue(params, 'logLevel');
    var logLevel = null;
    switch (logLevelS) {
      case 'verbose':
        logLevel = AttribioConfig.LogLevelVerbose;
        break;
      case 'debug':
        logLevel = AttribioConfig.LogLevelDebug;
        break;
      case 'info':
        logLevel = AttribioConfig.LogLevelInfo;
        break;
      case 'warn':
        logLevel = AttribioConfig.LogLevelWarn;
        break;
      case 'error':
        logLevel = AttribioConfig.LogLevelError;
        break;
      case 'assert':
        logLevel = AttribioConfig.LogLevelAssert;
        break;
      case 'suppress':
        logLevel = AttribioConfig.LogLevelSuppress;
        break;
    }

    attribioConfig.setLogLevel(logLevel);
  }

  if ('sdkPrefix' in params) {
    var sdkPrefix = getFirstParameterValue(params, 'sdkPrefix');
    attribioConfig.setSdkPrefix(sdkPrefix);
  }

  if ('defaultTracker' in params) {
    var defaultTracker = getFirstParameterValue(params, 'defaultTracker');
    attribioConfig.setDefaultTracker(defaultTracker);
  }

  if ('externalDeviceId' in params) {
    var externalDeviceId = getFirstParameterValue(params, 'externalDeviceId');
    attribioConfig.setExternalDeviceId(externalDeviceId);
  }

  if ('needsCost' in params) {
    var isCostDataInAttributionEnabledS = getFirstParameterValue(params, 'needsCost');
    var isCostDataInAttributionEnabled = isCostDataInAttributionEnabledS == 'true';
    if (isCostDataInAttributionEnabled == true) {
      attribioConfig.enableCostDataInAttribution();
    }
  }

  if ('sendInBackground' in params) {
    var isSendingInBackgroundEnabledS = getFirstParameterValue(params, 'sendInBackground');
    var isSendingInBackgroundEnabled = isSendingInBackgroundEnabledS == 'true';
    if (isSendingInBackgroundEnabled == true) {
      attribioConfig.enableSendingInBackground();
    }
  }

  if ('eventDeduplicationIdsMaxSize' in params) {
    var eventDeduplicationIdsMaxSizeS = getFirstParameterValue(params, 'eventDeduplicationIdsMaxSize');
    var eventDeduplicationIdsMaxSize = parseInt(eventDeduplicationIdsMaxSizeS);
    attribioConfig.setEventDeduplicationIdsMaxSize(eventDeduplicationIdsMaxSize);
  }

  if ('coppaCompliant' in params) {
    var coppaCompliantS = getFirstParameterValue(params, 'coppaCompliant');
    var coppaCompliant = coppaCompliantS == 'true';
    if (coppaCompliant == true) {
      attribioConfig.enableCoppaCompliance();
    }
  }

  if ('playStoreKids' in params) {
    var playStoreKidsS = getFirstParameterValue(params, 'playStoreKids');
    var playStoreKids = playStoreKidsS == 'true';
    if (playStoreKids == true) {
      attribioConfig.enablePlayStoreKidsCompliance();
    }
  }

  if ('firstSessionDelayEnabled' in params) {
    var firstSessionDelayEnabledS = getFirstParameterValue(params, 'firstSessionDelayEnabled');
    var firstSessionDelayEnabled = firstSessionDelayEnabledS == 'true';
    if (firstSessionDelayEnabled == true) {
      attribioConfig.enableFirstSessionDelay();
    }
  }

  if ('storeName' in params) {
    var storeInfo;
    var storeName = getFirstParameterValue(params, 'storeName');
    storeInfo = new AttribioStoreInfo(storeName);

    if ('storeAppId' in params) {
      var storeAppId = getFirstParameterValue(params, 'storeAppId');
      storeInfo.setStoreAppId(storeAppId);
    }
    attribioConfig.setStoreInfo(storeInfo);
  }

  if ('attributionCallbackSendAll' in params) {
    var basePath = this.basePath;
    attribioConfig.setAttributionCallback(function (attribution) {
      TestLibrary.addInfoToSend('tracker_token', attribution.trackerToken);
      TestLibrary.addInfoToSend('tracker_name', attribution.trackerName);
      TestLibrary.addInfoToSend('network', attribution.network);
      TestLibrary.addInfoToSend('campaign', attribution.campaign);
      TestLibrary.addInfoToSend('adgroup', attribution.adgroup);
      TestLibrary.addInfoToSend('creative', attribution.creative);
      TestLibrary.addInfoToSend('click_label', attribution.clickLabel);
      TestLibrary.addInfoToSend('cost_type', attribution.costType);
      TestLibrary.addInfoToSend('cost_amount', attribution.costAmount);
      TestLibrary.addInfoToSend('cost_currency', attribution.costCurrency);
      TestLibrary.addInfoToSend('fb_install_referrer', attribution.fbInstallReferrer);
      TestLibrary.addInfoToSend('json_response', JSON.stringify(attribution.jsonResponse));

      TestLibrary.sendInfoToServer(basePath);
    });
  }

  if ('thirdPartySharingSettingsChangedCallbackSendAll' in params) {
    var basePath = this.basePath;
    attribioConfig.setThirdPartySharingSettingsChangedCallback(function (result) {
      if (result != null) {
        TestLibrary.addInfoToSend('third_party_sharing_settings', result.thirdPartySharingSettingsJson);
      } else {
        TestLibrary.addInfoToSend('third_party_sharing_settings', null);
      }

      TestLibrary.sendInfoToServer(basePath);
    });
  }

  if ('sessionCallbackSendSuccess' in params) {
    var basePath = this.basePath;
    attribioConfig.setSessionSuccessCallback(function (sessionSuccess) {
      TestLibrary.addInfoToSend('message', sessionSuccess.message);
      TestLibrary.addInfoToSend('timestamp', sessionSuccess.timestamp);
      TestLibrary.addInfoToSend('adid', sessionSuccess.adid);
      TestLibrary.addInfoToSend('jsonResponse', JSON.stringify(sessionSuccess.jsonResponse));

      TestLibrary.sendInfoToServer(basePath);
    });
  }

  if ('sessionCallbackSendFailure' in params) {
    var basePath = this.basePath;
    attribioConfig.setSessionFailureCallback(function (sessionFailed) {
      TestLibrary.addInfoToSend('message', sessionFailed.message);
      TestLibrary.addInfoToSend('timestamp', sessionFailed.timestamp);
      TestLibrary.addInfoToSend('adid', sessionFailed.adid);
      TestLibrary.addInfoToSend('willRetry', sessionFailed.willRetry);
      TestLibrary.addInfoToSend('jsonResponse', JSON.stringify(sessionFailed.jsonResponse));

      TestLibrary.sendInfoToServer(basePath);
    });
  }

  if ('eventCallbackSendSuccess' in params) {
    var basePath = this.basePath;
    attribioConfig.setEventSuccessCallback(function (eventSuccess) {
      TestLibrary.addInfoToSend('message', eventSuccess.message);
      TestLibrary.addInfoToSend('timestamp', eventSuccess.timestamp);
      TestLibrary.addInfoToSend('adid', eventSuccess.adid);
      TestLibrary.addInfoToSend('eventToken', eventSuccess.eventToken);
      TestLibrary.addInfoToSend('callbackId', eventSuccess.callbackId);
      TestLibrary.addInfoToSend('jsonResponse', JSON.stringify(eventSuccess.jsonResponse));

      TestLibrary.sendInfoToServer(basePath);
    });
  }

  if ('eventCallbackSendFailure' in params) {
    var basePath = this.basePath;
    attribioConfig.setEventFailureCallback(function (eventFailed) {
      TestLibrary.addInfoToSend('message', eventFailed.message);
      TestLibrary.addInfoToSend('timestamp', eventFailed.timestamp);
      TestLibrary.addInfoToSend('adid', eventFailed.adid);
      TestLibrary.addInfoToSend('eventToken', eventFailed.eventToken);
      TestLibrary.addInfoToSend('willRetry', eventFailed.willRetry);
      TestLibrary.addInfoToSend('callbackId', eventFailed.callbackId);
      TestLibrary.addInfoToSend('jsonResponse', JSON.stringify(eventFailed.jsonResponse));

      TestLibrary.sendInfoToServer(basePath);
    });
  }

  if ('deferredDeeplinkCallback' in params) {
    var basePath = this.basePath;
    var isOpeningDeferredDeeplinkEnabledS = getFirstParameterValue(params, 'deferredDeeplinkCallback');
    var isOpeningDeferredDeeplinkEnabled = isOpeningDeferredDeeplinkEnabledS == 'true';
    if (isOpeningDeferredDeeplinkEnabled == false) {
      attribioConfig.disableDeferredDeeplinkOpening();
    }

    attribioConfig.setDeferredDeeplinkCallback(function (deeplink) {
      TestLibrary.addInfoToSend('deeplink', deeplink);
      TestLibrary.sendInfoToServer(basePath);
    });
  }

  if ('remoteTriggerCallback' in params) {
    var basePath = this.basePath;
    attribioConfig.setRemoteTriggerCallback(function (remoteTrigger) {
      TestLibrary.addInfoToSend('label', remoteTrigger.label);
      TestLibrary.addInfoToSend('payload', JSON.stringify(remoteTrigger.payload));

      TestLibrary.sendInfoToServer(basePath);
    });
  }
};

AttribioCommandExecutor.prototype.start = function (params) {
  this.config(params);
  var configNumber = 0;
  if ('configName' in params) {
    var configName = getFirstParameterValue(params, 'configName');
    configNumber = parseInt(configName.substr(configName.length - 1));
  }

  var attribioConfig = this.savedConfigs[configNumber];
  Attribio.initSdk(attribioConfig);

  delete this.savedConfigs[0];
};

AttribioCommandExecutor.prototype.pause = function (params) {
  Attribio.onPause();
};

AttribioCommandExecutor.prototype.resume = function (params) {
  Attribio.onResume();
};

AttribioCommandExecutor.prototype.setEnabled = function (params) {
  var enabled = getFirstParameterValue(params, 'enabled') == 'true';
  if (enabled) {
    Attribio.enable();
  } else {
    Attribio.disable();
  }
};

AttribioCommandExecutor.prototype.setOfflineMode = function (params) {
  var enabled = getFirstParameterValue(params, 'enabled') == 'true';
  if (enabled) {
    Attribio.switchToOfflineMode();
  } else {
    Attribio.switchBackToOnlineMode();
  }
};

AttribioCommandExecutor.prototype.gdprForgetMe = function (params) {
  Attribio.gdprForgetMe();
};

AttribioCommandExecutor.prototype.endFirstSessionDelay = function (params) {
  Attribio.endFirstSessionDelay();
};

AttribioCommandExecutor.prototype.coppaComplianceInDelay = function (params) {
  var enabled = getFirstParameterValue(params, 'isEnabled') == 'true';
  if (enabled) {
    Attribio.enableCoppaComplianceInDelay();
  } else {
    Attribio.disableCoppaComplianceInDelay();
  }
};

AttribioCommandExecutor.prototype.playStoreKidsComplianceInDelay = function (params) {
  var enabled = getFirstParameterValue(params, 'isEnabled') == 'true';
  if (enabled) {
    Attribio.enablePlayStoreKidsComplianceInDelay();
  } else {
    Attribio.disablePlayStoreKidsComplianceInDelay();
  }
};

AttribioCommandExecutor.prototype.externalDeviceIdInDelay = function (params) {
  var externalDeviceId = getFirstParameterValue(params, 'externalDeviceId');
  Attribio.setExternalDeviceIdInDelay(externalDeviceId);
};

AttribioCommandExecutor.prototype.attributionGetter = function (params) {
  var testCallbackId = getFirstParameterValue(params, 'testCallbackId');
  var basePath = this.basePath;

  Attribio.getAttribution(function (attribution) {
    TestLibrary.addInfoToSend('tracker_token', attribution.trackerToken);
    TestLibrary.addInfoToSend('tracker_name', attribution.trackerName);
    TestLibrary.addInfoToSend('network', attribution.network);
    TestLibrary.addInfoToSend('campaign', attribution.campaign);
    TestLibrary.addInfoToSend('adgroup', attribution.adgroup);
    TestLibrary.addInfoToSend('creative', attribution.creative);
    TestLibrary.addInfoToSend('click_label', attribution.clickLabel);
    TestLibrary.addInfoToSend('cost_type', attribution.costType);
    TestLibrary.addInfoToSend('cost_amount', attribution.costAmount);
    TestLibrary.addInfoToSend('cost_currency', attribution.costCurrency);
    TestLibrary.addInfoToSend('fb_install_referrer', attribution.fbInstallReferrer);
    TestLibrary.addInfoToSend('json_response', JSON.stringify(attribution.jsonResponse));

    TestLibrary.addInfoToSend('test_callback_id', testCallbackId);
    TestLibrary.sendInfoToServer(basePath);
  });
};

AttribioCommandExecutor.prototype.sdkVersionGetter = function (params) {
  var testCallbackId = getFirstParameterValue(params, 'testCallbackId');
  var basePath = this.basePath;

  Attribio.getSdkVersion(function (sdkVersion) {
    TestLibrary.addInfoToSend('sdk_version', sdkVersion);
    TestLibrary.addInfoToSend('test_callback_id', testCallbackId);
    TestLibrary.sendInfoToServer(basePath);
  });
};

AttribioCommandExecutor.prototype.googleAdIdGetter = function (params) {
  var testCallbackId = getFirstParameterValue(params, 'testCallbackId');
  var basePath = this.basePath;

  Attribio.getGoogleAdId(function (googleAdId) {
    TestLibrary.addInfoToSend('gps_adid', googleAdId);
    TestLibrary.addInfoToSend('test_callback_id', testCallbackId);
    TestLibrary.sendInfoToServer(basePath);
  });
};

AttribioCommandExecutor.prototype.amazonAdIdGetter = function (params) {
  var testCallbackId = getFirstParameterValue(params, 'testCallbackId');
  var basePath = this.basePath;

  Attribio.getAmazonAdId(function (amazonAdId) {
    TestLibrary.addInfoToSend('fire_adid', amazonAdId);
    TestLibrary.addInfoToSend('test_callback_id', testCallbackId);
    TestLibrary.sendInfoToServer(basePath);
  });
};

AttribioCommandExecutor.prototype.attributionGetterWithTimeout = function (params) {
  var timeoutS = getFirstParameterValue(params, 'timeout');
  var timeout = parseInt(timeoutS);
  var testCallbackId = getFirstParameterValue(params, 'testCallbackId');
  var basePath = this.basePath;

  Attribio.getAttributionWithTimeout(timeout, function (attribution) {
    if (attribution != null) {
      TestLibrary.addInfoToSend('tracker_token', attribution.trackerToken);
      TestLibrary.addInfoToSend('tracker_name', attribution.trackerName);
      TestLibrary.addInfoToSend('network', attribution.network);
      TestLibrary.addInfoToSend('campaign', attribution.campaign);
      TestLibrary.addInfoToSend('adgroup', attribution.adgroup);
      TestLibrary.addInfoToSend('creative', attribution.creative);
      TestLibrary.addInfoToSend('click_label', attribution.clickLabel);
      TestLibrary.addInfoToSend('cost_type', attribution.costType);
      TestLibrary.addInfoToSend('cost_amount', attribution.costAmount);
      TestLibrary.addInfoToSend('cost_currency', attribution.costCurrency);
      TestLibrary.addInfoToSend('fb_install_referrer', attribution.fbInstallReferrer);
      TestLibrary.addInfoToSend('json_response', JSON.stringify(attribution.jsonResponse));
    } else {
      TestLibrary.addInfoToSend('attribution', 'null');
    }

    TestLibrary.addInfoToSend('test_callback_id', testCallbackId);
    TestLibrary.sendInfoToServer(basePath);
  });
};

AttribioCommandExecutor.prototype.adidGetter = function (params) {
  var testCallbackId = getFirstParameterValue(params, 'testCallbackId');
  var basePath = this.basePath;

  Attribio.getAdid(function (adid) {
    TestLibrary.addInfoToSend('adid', adid);
    TestLibrary.addInfoToSend('test_callback_id', testCallbackId);
    TestLibrary.sendInfoToServer(basePath);
  });
};

AttribioCommandExecutor.prototype.adidGetterWithTimeout = function (params) {
  var timeoutS = getFirstParameterValue(params, 'timeout');
  var timeout = parseInt(timeoutS);
  var testCallbackId = getFirstParameterValue(params, 'testCallbackId');
  var basePath = this.basePath;

  Attribio.getAdidWithTimeout(timeout, function (adid) {
    if (adid != null) {
      TestLibrary.addInfoToSend('adid', adid);
    } else {
      TestLibrary.addInfoToSend('adid', 'null');
    }

    TestLibrary.addInfoToSend('test_callback_id', testCallbackId);
    TestLibrary.sendInfoToServer(basePath);
  });
};

AttribioCommandExecutor.prototype.tpsSettingsGetter = function (params) {
  var timeoutS = getFirstParameterValue(params, 'timeout');
  var timeout = parseInt(timeoutS);
  var testCallbackId = getFirstParameterValue(params, 'testCallbackId');
  var basePath = this.basePath;

  Attribio.getThirdPartySharingSettingsWithTimeout(timeout, function (attribioThirdPartySharingResult) {
    if (attribioThirdPartySharingResult != null) {
      TestLibrary.addInfoToSend('third_party_sharing', attribioThirdPartySharingResult.thirdPartySharingSettingsJson);
    } else {
      TestLibrary.addInfoToSend('third_party_sharing', null);
    }

    TestLibrary.addInfoToSend('test_callback_id', testCallbackId);
    TestLibrary.sendInfoToServer(basePath);
  });
};

//Util
//======================
function getValueFromKey(params, key) {
  if (key in params) {
    return params[key];
  }

  return null;
}

function getFirstParameterValue(params, key) {
  if (key in params) {
    var param = params[key];

    if (param != null && param.length >= 1) {
      return param[0];
    }
  }

  return null;
}

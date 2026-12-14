// generate random callback ID with prefix (similar to iOS implementation)
window.randomCallbackIdWithPrefix = function (prefix) {
  const randomString = (Math.random() + 1).toString(36).substring(7);
  return prefix + '_' + randomString;
};

var Attribio = {
  // map to store callbacks by their unique callback ID
  _callbackMap: {},
  _namedCallbackMap: {},
  _bridgeToken: null,
  _bridgeTokenRequested: false,
  _pendingBridgeCalls: [],

  _handleGetterCallback: function (callback, callbackId) {
    this._callbackMap[callbackId] = callback;
  },

  _registerNamedCallback: function (callbackName, callback) {
    if (!callbackName || typeof callback !== 'function') {
      return;
    }
    this._namedCallbackMap[callbackName] = callback;
  },

  _registerConfigCallbacks: function (attribioConfig) {
    if (!attribioConfig) {
      return;
    }

    var registerIfPresent = function (callbackName, callbackFn) {
      if (!callbackName) {
        return;
      }
      if (typeof callbackFn === 'function') {
        Attribio._registerNamedCallback(callbackName, callbackFn);
        return;
      }
      var resolved = Attribio._resolveCallbackByPath(callbackName);
      if (typeof resolved === 'function') {
        Attribio._registerNamedCallback(callbackName, resolved);
      }
    };

    registerIfPresent(attribioConfig.attributionCallbackName, attribioConfig.attributionCallbackFunction);
    registerIfPresent(
      attribioConfig.thirdPartySharingSettingsChangedCallbackName,
      attribioConfig.thirdPartySharingSettingsChangedCallbackFunction,
    );
    registerIfPresent(attribioConfig.eventSuccessCallbackName, attribioConfig.eventSuccessCallbackFunction);
    registerIfPresent(attribioConfig.eventFailureCallbackName, attribioConfig.eventFailureCallbackFunction);
    registerIfPresent(attribioConfig.sessionSuccessCallbackName, attribioConfig.sessionSuccessCallbackFunction);
    registerIfPresent(attribioConfig.sessionFailureCallbackName, attribioConfig.sessionFailureCallbackFunction);
    registerIfPresent(attribioConfig.deferredDeeplinkCallbackName, attribioConfig.deferredDeeplinkCallbackFunction);
    registerIfPresent(attribioConfig.remoteTriggerCallbackName, attribioConfig.remoteTriggerCallbackFunction);

    var registerInternal = function (callbackName, callbackFn) {
      if (!callbackName || typeof callbackFn !== 'function') {
        return;
      }
      if (Attribio._namedCallbackMap[callbackName]) {
        return;
      }
      Attribio._registerNamedCallback(callbackName, callbackFn.bind(attribioConfig));
    };

    registerInternal(attribioConfig.attributionCallbackName, attribioConfig.attribio_attributionCallback);
    registerInternal(
      attribioConfig.thirdPartySharingSettingsChangedCallbackName,
      attribioConfig.attribio_thirdPartySharingSettingsChangedCallback,
    );
    registerInternal(attribioConfig.eventSuccessCallbackName, attribioConfig.attribio_eventSuccessCallback);
    registerInternal(attribioConfig.eventFailureCallbackName, attribioConfig.attribio_eventFailureCallback);
    registerInternal(attribioConfig.sessionSuccessCallbackName, attribioConfig.attribio_sessionSuccessCallback);
    registerInternal(attribioConfig.sessionFailureCallbackName, attribioConfig.attribio_sessionFailureCallback);
    registerInternal(attribioConfig.deferredDeeplinkCallbackName, attribioConfig.attribio_deferredDeeplinkCallback);
    registerInternal(attribioConfig.remoteTriggerCallbackName, attribioConfig.attribio_remoteTriggerCallback);
  },

  _resolveCallbackByPath: function (path) {
    if (!path || typeof path !== 'string') {
      return null;
    }
    if (path.indexOf('(') !== -1 || path.indexOf(')') !== -1) {
      return null;
    }
    var parts = path.split('.');
    var context = window;
    for (var i = 0; i < parts.length; i++) {
      if (!context) {
        return null;
      }
      context = context[parts[i]];
    }
    return context;
  },

  _invokeCallback: function (callbackName, callback, value) {
    if (callbackName && callbackName.indexOf('attribio_getAttribution') !== -1) {
      if (typeof value === 'string') {
        callback(JSON.parse(value));
      } else {
        callback(value);
      }
      return;
    }
    callback(value);
  },

  _nativeCallback: function (callbackName, value) {
    if (!callbackName) {
      return;
    }
    var getterCallback = this._callbackMap[callbackName];
    if (getterCallback) {
      this._invokeCallback(callbackName, getterCallback, value);
      delete this._callbackMap[callbackName];
      return;
    }

    var namedCallback = this._namedCallbackMap[callbackName];
    if (namedCallback) {
      this._invokeCallback(callbackName, namedCallback, value);
    }
  },

  _setBridgeToken: function (token) {
    this._bridgeToken = token;
    this._bridgeTokenRequested = false;
    if (!this._pendingBridgeCalls.length) {
      return;
    }
    var pending = this._pendingBridgeCalls;
    this._pendingBridgeCalls = [];
    for (var i = 0; i < pending.length; i++) {
      var entry = pending[i];
      this._callBridge(entry.method, entry.args);
    }
  },

  _callBridge: function (method, args) {
    if (!AttribioBridge) {
      return undefined;
    }
    if (window.top !== window.self) {
      return undefined;
    }
    var callArgs = args ? args.slice() : [];
    if (!this._bridgeToken) {
      if (!this._bridgeTokenRequested && typeof AttribioBridge.requestBridgeToken === 'function') {
        this._bridgeTokenRequested = true;
        AttribioBridge.requestBridgeToken();
      }
      this._pendingBridgeCalls.push({ method: method, args: callArgs });
      return undefined;
    }
    callArgs.push(this._bridgeToken);
    return AttribioBridge[method].apply(AttribioBridge, callArgs);
  },

  initSdk: function (attribioConfig) {
    if (attribioConfig && !attribioConfig.getSdkPrefix()) {
      attribioConfig.setSdkPrefix(this.getSdkPrefix());
    }
    this.attribioConfig = attribioConfig;
    this._registerConfigCallbacks(attribioConfig);
    this._callBridge('initSdk', [JSON.stringify(attribioConfig)]);
  },

  getConfig: function () {
    return this.attribioConfig;
  },

  onResume: function () {
    this._callBridge('onResume');
  },

  onPause: function () {
    this._callBridge('onPause');
  },

  enable: function () {
    this._callBridge('enable');
  },

  disable: function () {
    this._callBridge('disable');
  },

  isEnabled: function (callback) {
    if (!AttribioBridge) {
      return undefined;
    }
    // supports legacy return with callback
    if (arguments.length === 1) {
      // generate unique callback ID
      const callbackId = window.randomCallbackIdWithPrefix('attribio_isEnabled');
      this._handleGetterCallback(callback, callbackId);
      this._callBridge('isEnabled', [callbackId]);
    } else {
      return AttribioBridge.isEnabled();
    }
  },

  switchToOfflineMode: function () {
    this._callBridge('switchToOfflineMode');
  },

  switchBackToOnlineMode: function () {
    this._callBridge('switchBackToOnlineMode');
  },

  gdprForgetMe: function () {
    this._callBridge('gdprForgetMe');
  },

  endFirstSessionDelay: function () {
    this._callBridge('endFirstSessionDelay');
  },

  enableCoppaComplianceInDelay: function () {
    this._callBridge('enableCoppaComplianceInDelay');
  },

  disableCoppaComplianceInDelay: function () {
    this._callBridge('disableCoppaComplianceInDelay');
  },

  enablePlayStoreKidsComplianceInDelay: function () {
    this._callBridge('enablePlayStoreKidsComplianceInDelay');
  },

  disablePlayStoreKidsComplianceInDelay: function () {
    this._callBridge('disablePlayStoreKidsComplianceInDelay');
  },

  setExternalDeviceIdInDelay: function (externalDeviceId) {
    this._callBridge('setExternalDeviceIdInDelay', [externalDeviceId]);
  },

  getGoogleAdId: function (callback) {
    if (AttribioBridge) {
      const callbackId = window.randomCallbackIdWithPrefix('attribio_getGoogleAdId');
      this._handleGetterCallback(callback, callbackId);
      this._callBridge('getGoogleAdId', [callbackId]);
    }
  },

  getOaid: function (callback) {
    if (AttribioBridge) {
      const callbackId = window.randomCallbackIdWithPrefix('attribio_getOaid');
      this._handleGetterCallback(callback, callbackId);
      this._callBridge('getOaid', [callbackId]);
    }
  },

  getAdid: function (callback) {
    if (AttribioBridge) {
      const callbackId = window.randomCallbackIdWithPrefix('attribio_getAdid');
      this._handleGetterCallback(callback, callbackId);
      this._callBridge('getAdid', [callbackId]);
    }
  },

  getAdidWithTimeout: function (timeoutInMilliSec, callback) {
    if (AttribioBridge) {
      const callbackId = window.randomCallbackIdWithPrefix('attribio_getAdidWithTimeout');
      this._handleGetterCallback(callback, callbackId);
      this._callBridge('getAdidWithTimeout', [timeoutInMilliSec, callbackId]);
    }
  },

  getAmazonAdId: function (callbackSuccess, callbackFail) {
    if (AttribioBridge) {
      const callbackId = window.randomCallbackIdWithPrefix('attribio_getAmazonAdId');
      this._handleGetterCallback(callbackSuccess, callbackId);
      // note: Java side only supports success callback, callbackFail is ignored
      this._callBridge('getAmazonAdId', [callbackId]);
    }
  },

  getAttribution: function (callback) {
    if (AttribioBridge) {
      const callbackId = window.randomCallbackIdWithPrefix('attribio_getAttribution');
      this._handleGetterCallback(callback, callbackId);
      this._callBridge('getAttribution', [callbackId]);
    }
  },

  getAttributionWithTimeout: function (timeoutInMilliSec, callback) {
    if (AttribioBridge) {
      const callbackId = window.randomCallbackIdWithPrefix('attribio_getAttributionWithTimeout');
      this._handleGetterCallback(callback, callbackId);
      this._callBridge('getAttributionWithTimeout', [timeoutInMilliSec, callbackId]);
    }
  },

  getThirdPartySharingSettingsWithTimeout: function (timeoutInMilliSec, callback) {
    if (AttribioBridge) {
      const callbackId = window.randomCallbackIdWithPrefix('attribio_getThirdPartySharingSettingsWithTimeout');
      this._handleGetterCallback(callback, callbackId);
      this._callBridge('getThirdPartySharingSettingsWithTimeout', [timeoutInMilliSec, callbackId]);
    }
  },

  getSdkVersion: function (callback) {
    if (AttribioBridge) {
      const callbackId = window.randomCallbackIdWithPrefix('attribio_getSdkVersion');
      // wrap callback to add SDK prefix before passing to _handleGetterCallback
      const wrappedCallback = function (sdkVersion) {
        callback(Attribio.getSdkPrefix() + '@' + sdkVersion);
      };
      this._handleGetterCallback(wrappedCallback, callbackId);
      this._callBridge('getSdkVersion', [callbackId]);
    }
  },

  getSdkPrefix: function () {
    if (this.attribioConfig) {
      return this.attribioConfig.getSdkPrefix();
    } else {
      return 'web-bridge5.7.0';
    }
  },

  teardown: function () {
    if (AttribioBridge) {
      this._callBridge('teardown');
    }
    this.attribioConfig = undefined;
    this._callbackMap = {};
    this._namedCallbackMap = {};
    this._bridgeToken = null;
    this._bridgeTokenRequested = false;
    this._pendingBridgeCalls = [];
  },
};

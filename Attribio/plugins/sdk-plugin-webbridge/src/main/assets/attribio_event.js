function AttribioEvent(eventToken) {
  this.eventToken = eventToken;
  this.revenue = null;
  this.currency = null;
  this.callbackParameters = [];
  this.partnerParameters = [];
  this.deduplicationId = null;
  this.callbackId = null;
}

AttribioEvent.prototype.setRevenue = function (revenue, currency) {
  this.revenue = revenue;
  this.currency = currency;
};

AttribioEvent.prototype.addCallbackParameter = function (key, value) {
  if (typeof key !== 'string' || typeof value !== 'string') {
    console.log('[Attribio]: Passed key or value is not of string type');
    return;
  }
  this.callbackParameters.push(key);
  this.callbackParameters.push(value);
};

AttribioEvent.prototype.addPartnerParameter = function (key, value) {
  if (typeof key !== 'string' || typeof value !== 'string') {
    console.log('[Attribio]: Passed key or value is not of string type');
    return;
  }
  this.partnerParameters.push(key);
  this.partnerParameters.push(value);
};

AttribioEvent.prototype.setDeduplicationId = function (deduplicationId) {
  this.deduplicationId = deduplicationId;
};

AttribioEvent.prototype.setCallbackId = function (callbackId) {
  this.callbackId = callbackId;
};

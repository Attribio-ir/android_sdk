function AttribioStoreInfo(storeName) {
  this.storeName = storeName;
  this.storeAppId = null;
}

AttribioStoreInfo.prototype.setStoreAppId = function (storeAppId) {
  this.storeAppId = storeAppId;
};

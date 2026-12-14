package com.attribio.sdk;

public class AttribioThirdPartySharingResult {
    private final String thirdPartySharingSettingsJson;

    public AttribioThirdPartySharingResult(final String thirdPartySharingSettingsJson) {
        this.thirdPartySharingSettingsJson = thirdPartySharingSettingsJson;
    }

    /**
     * Returns third party sharing settings as a raw JSON string received from the backend.
     */
    public String getThirdPartySharingSettingsJson() {
        return thirdPartySharingSettingsJson;
    }

    @Override
    public boolean equals(Object other) {
        if (other == null) return false;
        if (other == this) return true;
        if (!(other instanceof AttribioThirdPartySharingResult)) return false;

        AttribioThirdPartySharingResult otherResult = (AttribioThirdPartySharingResult) other;
        return Util.equalString(thirdPartySharingSettingsJson, otherResult.thirdPartySharingSettingsJson);
    }

    @Override
    public int hashCode() {
        return thirdPartySharingSettingsJson != null ? thirdPartySharingSettingsJson.hashCode() : 0;
    }

}

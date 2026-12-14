package com.attribio.sdk;

import androidx.annotation.NonNull;

import org.json.JSONObject;

public class AttribioRemoteTrigger {
    private final String label;
    private final JSONObject payload;

    public AttribioRemoteTrigger(String label, JSONObject payload) {
        this.label = label;
        this.payload = payload;
    }

    public String getLabel() {
        return label;
    }

    public JSONObject getPayload() {
        return payload;
    }

    @NonNull
    @Override
    public String toString() {
        return "AttribioRemoteTrigger{" +
                "label='" + label + '\'' +
                ", payload=" + payload +
                '}';
    }
}

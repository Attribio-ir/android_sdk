package com.attribio.sdk;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.util.HashMap;
import java.util.Map;

public class SdkIdentifierEvidenceTest {
    private static ActivityPackage event(ActivityKind kind) {
        ActivityPackage activityPackage = new ActivityPackage(kind);
        Map<String, String> parameters = new HashMap<>();
        parameters.put("sdk_event_id", "event-1");
        parameters.put("sdk_install_id", "install-1");
        parameters.put("sdk_created_at_ms", "12345");
        parameters.put("sdk_created_elapsed_ms", "6789");
        activityPackage.setParameters(parameters);
        return activityPackage;
    }

    @Test
    public void lateIdentifierFillUsesActualFirstSubmissionIdentity() {
        ActivityPackage activityPackage = event(ActivityKind.PAGE_VIEW);
        activityPackage.getParameters().put("sdk_gaid_lookup_status", "not_attempted");
        activityPackage.getParameters().put("gps_adid", "available-id");

        PackageHandler.freezeSdkIdentifierEvidence(activityPackage, "available");

        assertEquals("gaid", activityPackage.getParameters().get("sdk_identifier_source"));
        assertEquals("available", activityPackage.getParameters().get("sdk_gaid_lookup_status"));
    }

    @Test
    public void retryAfterRestartPreservesOriginalEvidence() throws Exception {
        ActivityPackage activityPackage = event(ActivityKind.CUSTOM_EVENT);
        activityPackage.getParameters().put("oaid", "available-oaid");
        PackageHandler.freezeSdkIdentifierEvidence(activityPackage, "unavailable");
        activityPackage.markAttempted();
        ByteArrayOutputStream saved = new ByteArrayOutputStream();
        new ObjectOutputStream(saved).writeObject(activityPackage);
        ActivityPackage restored = (ActivityPackage) new ObjectInputStream(
                new ByteArrayInputStream(saved.toByteArray())).readObject();

        PackageHandler.freezeSdkIdentifierEvidence(restored, "available");

        assertEquals("oaid", restored.getParameters().get("sdk_identifier_source"));
        assertEquals("unavailable", restored.getParameters().get("sdk_gaid_lookup_status"));
        assertEquals("event-1", restored.getParameters().get("sdk_event_id"));
        assertEquals("install-1", restored.getParameters().get("sdk_install_id"));
        assertEquals("12345", restored.getParameters().get("sdk_created_at_ms"));
        assertEquals("6789", restored.getParameters().get("sdk_created_elapsed_ms"));
    }

    @Test
    public void legacyQueuedEventDoesNotAcquireInventedCaptureClocks() {
        ActivityPackage legacy = new ActivityPackage(ActivityKind.PAGE_VIEW);
        legacy.setParameters(new HashMap<>());

        PackageHandler.freezeSdkIdentifierEvidence(legacy, "transient_failure");

        assertEquals("none", legacy.getParameters().get("sdk_identifier_source"));
        assertFalse(legacy.getParameters().containsKey("sdk_created_at_ms"));
        assertFalse(legacy.getParameters().containsKey("sdk_created_elapsed_ms"));
        assertFalse(legacy.getParameters().containsKey("sdk_event_id"));
    }

    @Test
    public void diagnosticKeepsInitializationStatusWithoutAdvertisingIdentity() {
        ActivityPackage diagnostic = event(ActivityKind.SDK_DIAGNOSTIC);
        diagnostic.getParameters().put("sdk_identifier_source", "none");
        diagnostic.getParameters().put("sdk_gaid_lookup_status", "in_flight");

        PackageHandler.freezeSdkIdentifierEvidence(diagnostic, "available");

        assertEquals("none", diagnostic.getParameters().get("sdk_identifier_source"));
        assertEquals("in_flight", diagnostic.getParameters().get("sdk_gaid_lookup_status"));
        assertFalse(diagnostic.getParameters().containsKey("gps_adid"));
    }
}

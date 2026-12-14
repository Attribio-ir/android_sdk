package com.attribio.sdk;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class PackageHandlerTest {

    private static ActivityPackage packageWithGpsAdId(String gpsAdId) {
        ActivityPackage activityPackage = new ActivityPackage(ActivityKind.SESSION);
        Map<String, String> parameters = new HashMap<>();
        if (gpsAdId != null) {
            parameters.put("gps_adid", gpsAdId);
        }
        activityPackage.setParameters(parameters);
        return activityPackage;
    }

    @Test
    public void fillMissingGpsAdId_fillsOnlyPackagesWithoutOne() {
        ActivityPackage missing = packageWithGpsAdId(null);
        ActivityPackage present = packageWithGpsAdId("earlier-id");
        List<ActivityPackage> queue = Arrays.asList(missing, present);

        PackageHandler.fillMissingGpsAdId(queue, "read-id");

        assertEquals("read-id", missing.getParameters().get("gps_adid"));
        assertEquals("earlier-id", present.getParameters().get("gps_adid"));
    }

    @Test
    public void fillMissingGpsAdId_ignoresUnreadId() {
        ActivityPackage missing = packageWithGpsAdId(null);
        List<ActivityPackage> queue = Arrays.asList(missing);

        PackageHandler.fillMissingGpsAdId(queue, null);
        PackageHandler.fillMissingGpsAdId(queue, "");

        assertFalse(missing.getParameters().containsKey("gps_adid"));
    }
    @Test
    public void fillMissingGpsAdId_preservesAttemptedIdentityAndOaid() {
        ActivityPackage attempted = packageWithGpsAdId(null);
        attempted.markAttempted();
        ActivityPackage oaid = packageWithGpsAdId(null);
        oaid.getParameters().put("oaid", "oaid-1");
        PackageHandler.fillMissingGpsAdId(Arrays.asList(attempted, oaid), "later-id");
        assertFalse(attempted.getParameters().containsKey("gps_adid"));
        assertFalse(oaid.getParameters().containsKey("gps_adid"));
    }

    @Test
    public void persistedPackage_retainsRetryDeadlineAttemptAndGrace() throws Exception {
        ActivityPackage original = packageWithGpsAdId(null);
        original.increaseRetries();
        original.setNextAttemptAtMillis(123456789);
        original.setIdentifierGraceDeadlineMillis(123456000);
        original.markAttempted();
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream output = new ObjectOutputStream(bytes)) {
            output.writeObject(original);
        }
        ActivityPackage restored;
        try (ObjectInputStream input = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            restored = (ActivityPackage) input.readObject();
        }
        assertEquals(123456789, restored.getNextAttemptAtMillis());
        assertEquals(123456000, restored.getIdentifierGraceDeadlineMillis());
        assertEquals(true, restored.hasBeenAttempted());
        assertEquals(2, restored.increaseRetries());
    }
}

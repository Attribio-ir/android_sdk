package com.attribio.sdk;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ActivityHandlerTest {

    private static final String MAIN_ACTIVITY = "com.example.MainActivity";

    @Test
    public void sameActivityAfterNewSession_isTracked() {
        // trackNewSessionI clears the last tracked name
        assertTrue(ActivityHandler.isNewAutoTrackedPage(MAIN_ACTIVITY, null));
    }

    @Test
    public void sameActivityInsideSession_isNotTracked() {
        assertFalse(ActivityHandler.isNewAutoTrackedPage(MAIN_ACTIVITY, MAIN_ACTIVITY));
    }

    @Test
    public void changedActivity_isTracked() {
        assertTrue(ActivityHandler.isNewAutoTrackedPage(
                "com.example.SettingsActivity", MAIN_ACTIVITY));
    }
}

package com.attribio.sdk;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class PlayIdReadStateTest {
    @Test
    public void transientFailureRecoversOnlyOnceAtALaterForeground() {
        PlayIdReadState state = new PlayIdReadState();
        assertTrue(state.beginAttempt(1000, false));
        assertFalse(state.beginAttempt(100000, true));
        state.complete(0, PlayIdReadState.Status.TRANSIENT_FAILURE, null, null, null, 2000);

        assertFalse(state.beginAttempt(61999, true));
        assertFalse(state.beginAttempt(62000, false));
        assertTrue(state.beginAttempt(62000, true));
        state.complete(0, PlayIdReadState.Status.TRANSIENT_FAILURE, null, null, null, 63000);

        assertFalse(state.beginAttempt(123000, true));
        assertEquals(2, state.attempts);
    }

    @Test
    public void availableIdIsCachedAcrossForegroundOpportunities() {
        PlayIdReadState state = new PlayIdReadState();
        assertTrue(state.beginAttempt(0, false));
        state.complete(0, PlayIdReadState.Status.AVAILABLE, "cached-id", true, "service", 1000);

        assertFalse(state.beginAttempt(100000, true));
        assertEquals("cached-id", state.advertisingId);
        assertEquals("service", state.source);
    }

    @Test
    public void unavailableAndRestrictedResultsDoNotTriggerRecovery() {
        for (PlayIdReadState.Status result : new PlayIdReadState.Status[] {
                PlayIdReadState.Status.UNAVAILABLE, PlayIdReadState.Status.RESTRICTED }) {
            PlayIdReadState state = new PlayIdReadState();
            assertTrue(state.beginAttempt(0, false));
            state.complete(0, result, null, false, null, 1000);

            assertFalse(state.beginAttempt(100000, true));
            assertNull(state.advertisingId);
        }
    }

    @Test
    public void policyRestrictionDiscardsAnInFlightSuccess() {
        PlayIdReadState state = new PlayIdReadState();
        assertTrue(state.beginAttempt(0, false));
        state.restrict();
        assertFalse(state.beginAttempt(100000, true));
        state.complete(0, PlayIdReadState.Status.AVAILABLE, "late-id", true, "service", 1000);

        assertEquals(PlayIdReadState.Status.RESTRICTED, state.status);
        assertNull(state.advertisingId);
        assertNull(state.source);
        assertFalse(state.beginAttempt(100000, true));
    }
    @Test
    public void unavailableServiceRecoversOnlyAfterVerifiedAvailability() {
        PlayIdReadState state = new PlayIdReadState();
        assertTrue(state.beginAttempt(0, false));
        state.complete(0, PlayIdReadState.Status.UNAVAILABLE, null, null, null, 1000);
        state.servicesWereUnavailable = true;

        assertTrue(state.beginAvailabilityCheck());
        assertFalse(state.beginAvailabilityCheck());
        assertFalse(state.completeAvailabilityCheck(0, false));
        assertEquals(1, state.attempts);
        assertTrue(state.beginAvailabilityCheck());
        assertTrue(state.completeAvailabilityCheck(0, true));
        assertTrue(state.beginAttempt(2000, true));
        state.complete(0, PlayIdReadState.Status.UNAVAILABLE, null, null, null, 3000);
        state.servicesWereUnavailable = true;

        assertFalse(state.beginAvailabilityCheck());
        assertEquals(2, state.attempts);
    }

    @Test
    public void restrictionInvalidatesAnAvailabilityCheck() {
        PlayIdReadState state = new PlayIdReadState();
        assertTrue(state.beginAttempt(0, false));
        state.complete(0, PlayIdReadState.Status.UNAVAILABLE, null, null, null, 1000);
        state.servicesWereUnavailable = true;
        assertTrue(state.beginAvailabilityCheck());
        state.restrict();

        assertFalse(state.completeAvailabilityCheck(0, true));
        assertEquals(PlayIdReadState.Status.RESTRICTED, state.status);
        assertFalse(state.beginAttempt(2000, true));
    }

}

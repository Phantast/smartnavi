package com.ilm.sandwich.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** 3.0.0 location permission: allow / deny / deny forever / approximate only. */
public class LocationGateTest {

    @Test
    public void allowed() {
        assertEquals(LocationGate.State.GRANTED, LocationGate.classify(true, true, false));
        assertEquals(LocationGate.State.GRANTED, LocationGate.classify(true, false, true));
    }

    @Test
    public void deniedOnce_asksAgain() {
        LocationGate.State s = LocationGate.classify(false, false, true);
        assertEquals(LocationGate.State.DENIED_CAN_ASK, s);
        assertFalse(LocationGate.needsSettings(s));
        assertFalse(LocationGate.isApproximate(s));
    }

    @Test
    public void deniedForever_opensSettings() {
        LocationGate.State s = LocationGate.classify(false, false, false);
        assertEquals(LocationGate.State.DENIED_FOREVER, s);
        assertTrue(LocationGate.needsSettings(s));
    }

    @Test
    public void approximateOnly() {
        LocationGate.State ask = LocationGate.classify(false, true, true);
        assertEquals(LocationGate.State.APPROXIMATE_CAN_ASK, ask);
        assertTrue(LocationGate.isApproximate(ask));
        assertFalse(LocationGate.needsSettings(ask));
        LocationGate.State forever = LocationGate.classify(false, true, false);
        assertEquals(LocationGate.State.APPROXIMATE_FOREVER, forever);
        assertTrue(LocationGate.needsSettings(forever));
    }
}

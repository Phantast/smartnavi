package com.ilm.sandwich.fragments;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.ilm.sandwich.tools.StepLengthCalculator;

import org.junit.Test;

import java.util.Locale;

/** 3.0.0 first use: one height slider, stored in the old format so Settings + Core keep working. */
public class FirstUseHeightTest {

    @Test
    public void usGetsFeetInch_othersCm() {
        assertTrue(TutorialFragment.useImperial(Locale.US));
        assertFalse(TutorialFragment.useImperial(Locale.UK));
        assertFalse(TutorialFragment.useImperial(Locale.GERMANY));
    }

    @Test
    public void labels() {
        assertEquals("5\u2032 10\u2033", TutorialFragment.feetInch(70));
        assertEquals("4\u2032 0\u2033", TutorialFragment.feetInch(TutorialFragment.IN_MIN));
        assertEquals("7\u2032 2\u2033", TutorialFragment.feetInch(TutorialFragment.IN_MAX));
    }

    @Test
    public void storedValuesGiveTheSameStepLength() {
        assertEquals("180", TutorialFragment.storedHeight(false, 180));
        assertEquals(180 / 222f, StepLengthCalculator.calculateStepLength(TutorialFragment.storedHeight(false, 180)), 1e-4);
        assertEquals("5'10", TutorialFragment.storedHeight(true, 70));
        float cm = StepLengthCalculator.calculateStepLength("5'10") * StepLengthCalculator.STEP_LENGTH_DIVISOR;
        assertEquals(70 * 2.54f, cm, 0.6f);
        // whole slider range parses
        for (int i = TutorialFragment.IN_MIN; i <= TutorialFragment.IN_MAX; i++)
            assertTrue(StepLengthCalculator.calculateStepLength(TutorialFragment.storedHeight(true, i)) > 0);
        for (int c = TutorialFragment.CM_MIN; c <= TutorialFragment.CM_MAX; c++)
            assertTrue(StepLengthCalculator.calculateStepLength(TutorialFragment.storedHeight(false, c)) > 0);
    }
}

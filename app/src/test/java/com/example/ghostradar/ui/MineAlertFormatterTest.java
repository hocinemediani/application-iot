package com.example.ghostradar.ui;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

public class MineAlertFormatterTest {

    @Test
    public void formatsRemainingStunWithFrenchDecimalSeparator() {
        assertEquals("9,4 s", MineAlertFormatter.formatRemaining(9.44));
        assertEquals("9,5 s", MineAlertFormatter.formatRemaining(9.46));
        assertEquals("10,0 s", MineAlertFormatter.formatRemaining(10.0));
    }

    @Test
    public void formatsZeroRemaining() {
        assertEquals("0,0 s", MineAlertFormatter.formatRemaining(0.0));
    }

    @Test
    public void rejectsInvalidRemainingValues() {
        assertThrows(IllegalArgumentException.class,
                () -> MineAlertFormatter.formatRemaining(-0.1));
        assertThrows(IllegalArgumentException.class,
                () -> MineAlertFormatter.formatRemaining(Double.NaN));
        assertThrows(IllegalArgumentException.class,
                () -> MineAlertFormatter.formatRemaining(Double.POSITIVE_INFINITY));
    }
}

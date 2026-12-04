package com.example.ghostradar.ui;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class MapOverlayControllerTest {

    @Test
    public void mapIsClosedByDefault() {
        MapOverlayController controller = new MapOverlayController();

        assertFalse(controller.isOpen());
    }

    @Test
    public void toggleOpensAndClosesTheMap() {
        MapOverlayController controller = new MapOverlayController();

        assertTrue(controller.toggle());
        assertTrue(controller.isOpen());

        assertFalse(controller.toggle());
        assertFalse(controller.isOpen());
    }

    @Test
    public void explicitOpenAndCloseAreIdempotent() {
        MapOverlayController controller = new MapOverlayController();

        controller.open();
        controller.open();
        assertTrue(controller.isOpen());

        controller.close();
        controller.close();
        assertFalse(controller.isOpen());
    }
}

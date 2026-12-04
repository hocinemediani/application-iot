package com.example.ghostradar.ui;

/**
 * État d'ouverture de l'overlay carte, sans dépendance Android.
 */
public final class MapOverlayController {

    private boolean open;

    /**
     * Bascule l'overlay.
     *
     * @return nouvel état d'ouverture
     */
    public boolean toggle() {
        open = !open;
        return open;
    }

    public void open() {
        open = true;
    }

    public void close() {
        open = false;
    }

    public boolean isOpen() {
        return open;
    }
}

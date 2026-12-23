package com.mb.emotcraft.gui;

/**
 * Shared view-mode state (Table vs Gallery) across EmoteStage screens.
 * Defaults to TABLE as requested.
 */
public final class EmoteViewMode {

    public enum Mode {
        TABLE,
        GALLERY
    }

    private static Mode currentMode = Mode.TABLE;

    private EmoteViewMode() {}

    public static Mode get() {
        return currentMode;
    }

    public static void set(Mode mode) {
        if (mode != null) {
            currentMode = mode;
        }
    }

    public static Mode toggle() {
        currentMode = (currentMode == Mode.TABLE) ? Mode.GALLERY : Mode.TABLE;
        return currentMode;
    }

    public static boolean isTable() {
        return currentMode == Mode.TABLE;
    }

    public static boolean isGallery() {
        return currentMode == Mode.GALLERY;
    }
}

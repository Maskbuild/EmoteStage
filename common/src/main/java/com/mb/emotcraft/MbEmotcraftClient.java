package com.mb.emotcraft;

public final class MbEmotcraftClient {
    public static final String MOD_ID = "emotestage";

    private static volatile boolean bendyLibLoaded = false;
    private static volatile boolean playerAnimatorLoaded = false;

    private MbEmotcraftClient() {}

    public static void setDependenciesLoaded(boolean bendyLib, boolean playerAnimator) {
        bendyLibLoaded = bendyLib;
        playerAnimatorLoaded = playerAnimator;
    }

    public static boolean isBendyLibLoaded() {
        return bendyLibLoaded;
    }

    public static boolean isPlayerAnimatorLoaded() {
        return playerAnimatorLoaded;
    }
}

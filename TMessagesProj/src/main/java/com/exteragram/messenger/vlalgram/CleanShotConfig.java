package com.exteragram.messenger.vlalgram;

/** Настройки чистых скриншотов и режима презентации. */
public final class CleanShotConfig {
    private CleanShotConfig() {}

    public static final int STYLE_BLUR = 0;
    public static final int STYLE_SOLID = 1;

    public static boolean isAutoClean() {
        return SignatureConfig.prefs().getBoolean("clean_auto", false);
    }
    public static void setAutoClean(boolean value) {
        SignatureConfig.prefs().edit().putBoolean("clean_auto", value).apply();
    }
    public static boolean isMaskHeader() {
        return SignatureConfig.prefs().getBoolean("clean_mask_header", true);
    }
    public static void setMaskHeader(boolean value) {
        SignatureConfig.prefs().edit().putBoolean("clean_mask_header", value).apply();
    }
    public static boolean isMaskInput() {
        return SignatureConfig.prefs().getBoolean("clean_mask_input", true);
    }
    public static void setMaskInput(boolean value) {
        SignatureConfig.prefs().edit().putBoolean("clean_mask_input", value).apply();
    }
    public static boolean isMaskKeyboard() {
        return SignatureConfig.prefs().getBoolean("clean_mask_keyboard", true);
    }
    public static void setMaskKeyboard(boolean value) {
        SignatureConfig.prefs().edit().putBoolean("clean_mask_keyboard", value).apply();
    }
    public static boolean isFrame() {
        return SignatureConfig.prefs().getBoolean("clean_frame", true);
    }
    public static void setFrame(boolean value) {
        SignatureConfig.prefs().edit().putBoolean("clean_frame", value).apply();
    }
    public static int getMaskStyle() {
        return SignatureConfig.prefs().getInt("clean_mask_style", STYLE_BLUR);
    }
    public static void setMaskStyle(int value) {
        SignatureConfig.prefs().edit().putInt("clean_mask_style", value).apply();
    }
}

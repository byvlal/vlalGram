package com.exteragram.messenger.vlalgram;

/** Настройки оверлей-пилюли уведомлений. */
public final class PillConfig {
    private PillConfig() {}

    public static boolean isEnabled() {
        return SignatureConfig.prefs().getBoolean("pill_enabled", false);
    }
    public static void setEnabled(boolean value) {
        SignatureConfig.prefs().edit().putBoolean("pill_enabled", value).apply();
    }
    public static int getDuration() {
        return SignatureConfig.prefs().getInt("pill_duration", 4);
    }
    public static void setDuration(int value) {
        SignatureConfig.prefs().edit().putInt("pill_duration", Math.max(2, Math.min(10, value))).apply();
    }
    public static boolean isShowText() {
        return SignatureConfig.prefs().getBoolean("pill_show_text", true);
    }
    public static void setShowText(boolean value) {
        SignatureConfig.prefs().edit().putBoolean("pill_show_text", value).apply();
    }
    public static boolean isQuickReply() {
        return SignatureConfig.prefs().getBoolean("pill_quick_reply", true);
    }
    public static void setQuickReply(boolean value) {
        SignatureConfig.prefs().edit().putBoolean("pill_quick_reply", value).apply();
    }
}

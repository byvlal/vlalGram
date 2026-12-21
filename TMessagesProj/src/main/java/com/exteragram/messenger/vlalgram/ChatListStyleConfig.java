package com.exteragram.messenger.vlalgram;

/** Настройки конструктора списка чатов. */
public final class ChatListStyleConfig {
    private ChatListStyleConfig() {}

    public static final int MODE_DEFAULT = 0;
    public static final int MODE_COMPACT = 1;
    public static final int MODE_CARDS = 2;
    public static final int MODE_GRID = 3;
    public static final int MODE_AVATARS = 4;

    public static final int BADGE_DEFAULT = 0;
    public static final int BADGE_DOT = 1;
    public static final int BADGE_OUTLINE = 2;

    private static int getInt(String key, int def) {
        return SignatureConfig.prefs().getInt(key, def);
    }
    private static boolean getBool(String key, boolean def) {
        return SignatureConfig.prefs().getBoolean(key, def);
    }
    private static void putInt(String key, int value) {
        SignatureConfig.prefs().edit().putInt(key, value).apply();
    }
    private static void putBool(String key, boolean value) {
        SignatureConfig.prefs().edit().putBoolean(key, value).apply();
    }

    public static int getMode() { return getInt("chatlist_mode", MODE_DEFAULT); }
    public static void setMode(int value) { putInt("chatlist_mode", Math.max(0, Math.min(MODE_AVATARS, value))); }
    public static int getBadgeStyle() { return getInt("chatlist_badge", BADGE_DEFAULT); }
    public static void setBadgeStyle(int value) { putInt("chatlist_badge", Math.max(0, Math.min(BADGE_OUTLINE, value))); }
    public static int getAccentIndex() { return getInt("chatlist_accent", 0); }
    public static void setAccentIndex(int value) { putInt("chatlist_accent", Math.max(0, Math.min(7, value))); }
    public static boolean isHideDividers() { return getBool("chatlist_hide_dividers", false); }
    public static void setHideDividers(boolean value) { putBool("chatlist_hide_dividers", value); }
    public static boolean isSectionHeaders() { return getBool("chatlist_sections", false); }
    public static void setSectionHeaders(boolean value) { putBool("chatlist_sections", value); }
    public static boolean isShowPreview() { return getBool("chatlist_preview", true); }
    public static void setShowPreview(boolean value) { putBool("chatlist_preview", value); }

    public static int getAccentColor() {
        return ChatStyleConfig.getAccentColor(getAccentIndex());
    }

    public static boolean isCustom() {
        return getMode() != MODE_DEFAULT || getBadgeStyle() != BADGE_DEFAULT
                || getAccentIndex() != 0 || isHideDividers() || isSectionHeaders() || !isShowPreview();
    }
}

package com.exteragram.messenger.vlalgram;

import android.content.Context;
import android.content.SharedPreferences;

import org.telegram.messenger.ApplicationLoader;

/** Настройки режима призрака (prefs vlalgram_settings). */
public final class GhostConfig {

    private static final String KEY_HIDE_ONLINE = "ghost_hide_online";
    private static final String KEY_HIDE_TYPING = "ghost_hide_typing";
    private static final String KEY_HIDE_STORY = "ghost_hide_story";
    private static final String KEY_HIDE_READ = "ghost_hide_read";
    private static final String KEY_READ_INTERACTION = "ghost_read_interaction";
    private static final String KEY_PRIVACY_APPLIED = "ghost_privacy_applied";
    private static final String KEY_PRIVACY_SNAPSHOT = "ghost_privacy_snapshot";

    private GhostConfig() { }

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences(VlalBotConfig.PREFS_NAME, Context.MODE_PRIVATE);
    }

    public static boolean isHideOnline() { return prefs().getBoolean(KEY_HIDE_ONLINE, false); }
    public static void setHideOnline(boolean v) { prefs().edit().putBoolean(KEY_HIDE_ONLINE, v).apply(); }

    public static boolean isHideTyping() { return prefs().getBoolean(KEY_HIDE_TYPING, false); }
    public static void setHideTyping(boolean v) { prefs().edit().putBoolean(KEY_HIDE_TYPING, v).apply(); }

    public static boolean isHideStory() { return prefs().getBoolean(KEY_HIDE_STORY, false); }
    public static void setHideStory(boolean v) { prefs().edit().putBoolean(KEY_HIDE_STORY, v).apply(); }

    public static boolean isHideRead() { return prefs().getBoolean(KEY_HIDE_READ, false); }

    /** Выключение «не слать прочитано» гасит и «читать при взаимодействии». */
    public static void setHideRead(boolean v) {
        SharedPreferences.Editor e = prefs().edit().putBoolean(KEY_HIDE_READ, v);
        if (!v) e.putBoolean(KEY_READ_INTERACTION, false);
        e.apply();
    }

    public static boolean isReadOnInteraction() {
        return prefs().getBoolean(KEY_READ_INTERACTION, false) && isHideRead();
    }

    public static void setReadOnInteraction(boolean v) {
        prefs().edit().putBoolean(KEY_READ_INTERACTION, v && isHideRead()).apply();
    }

    public static boolean isPrivacyApplied() { return prefs().getBoolean(KEY_PRIVACY_APPLIED, false); }
    public static void setPrivacyApplied(boolean v) { prefs().edit().putBoolean(KEY_PRIVACY_APPLIED, v).apply(); }

    public static String getPrivacySnapshot() { return prefs().getString(KEY_PRIVACY_SNAPSHOT, ""); }
    public static void setPrivacySnapshot(String v) { prefs().edit().putString(KEY_PRIVACY_SNAPSHOT, v == null ? "" : v).apply(); }
}

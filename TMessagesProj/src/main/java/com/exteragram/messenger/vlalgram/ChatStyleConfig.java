package com.exteragram.messenger.vlalgram;

import android.graphics.Color;

import org.json.JSONObject;

/** Личный стиль чата: хранится JSON-строкой по dialogId в vlalgram_settings. */
public final class ChatStyleConfig {
    private ChatStyleConfig() {}

    public static final int THEME_SYSTEM = 0;
    public static final int THEME_LIGHT = 1;
    public static final int THEME_DARK = 2;

    public static class Style {
        public int accent = 0;
        public int bubble = 0;
        public int theme = THEME_SYSTEM;
        public boolean maskHeader = false;
        public boolean avatarInBubble = false;
        public String alias = "";
        public String reactions = "";

        public boolean isEmpty() {
            return accent == 0 && bubble == 0 && theme == THEME_SYSTEM
                    && !maskHeader && !avatarInBubble
                    && (alias == null || alias.isEmpty())
                    && (reactions == null || reactions.isEmpty());
        }

        public Style copy() {
            Style s = new Style();
            s.accent = accent;
            s.bubble = bubble;
            s.theme = theme;
            s.maskHeader = maskHeader;
            s.avatarInBubble = avatarInBubble;
            s.alias = alias;
            s.reactions = reactions;
            return s;
        }
    }

    public static int getAccentColor(int index) {
        switch (index) {
            case 1: return 0xFF2196F3;
            case 2: return 0xFF4CAF50;
            case 3: return 0xFF9C27B0;
            case 4: return 0xFFFF9800;
            case 5: return 0xFFF44336;
            case 6: return 0xFFE91E63;
            case 7: return 0xFF009688;
            default: return 0;
        }
    }

    public static int getBubbleColor(int index) {
        // Исходящие пузыри: мягкие оттенки, читаемые в светлой и тёмной теме.
        switch (index) {
            case 1: return 0xFF2B6CB0;
            case 2: return 0xFF2F855A;
            case 3: return 0xFF6B46C1;
            case 4: return 0xFFC05621;
            case 5: return 0xFFC53030;
            case 6: return 0xFFB83280;
            case 7: return 0xFF2C7A7B;
            default: return 0;
        }
    }

    private static String key(long dialogId) {
        return "chat_style_" + dialogId;
    }

    public static Style getStyle(long dialogId) {
        Style s = new Style();
        String raw = SignatureConfig.prefs().getString(key(dialogId), null);
        if (raw == null || raw.isEmpty()) return s;
        try {
            JSONObject o = new JSONObject(raw);
            s.accent = o.optInt("accent", 0);
            s.bubble = o.optInt("bubble", 0);
            s.theme = o.optInt("theme", THEME_SYSTEM);
            s.maskHeader = o.optBoolean("mask_header", false);
            s.avatarInBubble = o.optBoolean("avatar", false);
            s.alias = o.optString("alias", "");
            s.reactions = o.optString("reactions", "");
        } catch (Exception ignore) {
        }
        return s;
    }

    public static void saveStyle(long dialogId, Style style) {
        if (style == null || style.isEmpty()) {
            resetStyle(dialogId);
            return;
        }
        try {
            JSONObject o = new JSONObject();
            o.put("accent", style.accent);
            o.put("bubble", style.bubble);
            o.put("theme", style.theme);
            o.put("mask_header", style.maskHeader);
            o.put("avatar", style.avatarInBubble);
            o.put("alias", style.alias == null ? "" : style.alias);
            o.put("reactions", style.reactions == null ? "" : style.reactions);
            SignatureConfig.prefs().edit().putString(key(dialogId), o.toString()).apply();
        } catch (Exception ignore) {
        }
    }

    public static void resetStyle(long dialogId) {
        SignatureConfig.prefs().edit().remove(key(dialogId)).apply();
    }

    public static void copyStyle(long fromDialogId, long toDialogId) {
        Style s = getStyle(fromDialogId);
        saveStyle(toDialogId, s);
    }

    public static String getAlias(long dialogId) {
        String alias = getStyle(dialogId).alias;
        return alias == null || alias.trim().isEmpty() ? null : alias.trim();
    }

    public static boolean isMaskHeader(long dialogId) {
        return getStyle(dialogId).maskHeader;
    }

    public static boolean isAvatarInBubble(long dialogId) {
        return getStyle(dialogId).avatarInBubble;
    }

    public static int getThemedAccent(long dialogId) {
        int index = getStyle(dialogId).accent;
        int color = getAccentColor(index);
        return color == 0 ? 0 : Color.argb(255, Color.red(color), Color.green(color), Color.blue(color));
    }
}

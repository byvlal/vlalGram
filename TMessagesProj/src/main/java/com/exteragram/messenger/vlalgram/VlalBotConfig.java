package com.exteragram.messenger.vlalgram;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;

import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.LocaleController;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Хранилище настроек прямого подключения к серверу vlalBot и локальных
 * данных панели (избранное, история, очередь, кэш сниппетов/сессий).
 * Секретов в коде нет: адрес вводит пользователь, привязка подтверждается в Telegram.
 */
public final class VlalBotConfig {

    public static final String PREFS_NAME = SignatureConfig.PREFS_NAME;

    private static final String KEY_HOST = "bot_host";
    private static final String KEY_PORT = "bot_port";
    private static final String KEY_TLS = "bot_tls";
    private static final String KEY_TOKEN = "bot_token";
    private static final String KEY_SESSION = "bot_session";
    private static final String KEY_CLIENT_ID = "bot_client_id";
    private static final String KEY_LINKED_USER = "bot_linked_user";
    private static final String KEY_LANG = "bot_lang";
    private static final String KEY_FAVORITES = "bot_favorites";
    private static final String KEY_HISTORY = "bot_history";
    private static final String KEY_QUEUE = "bot_queue";
    private static final String KEY_SNIPPETS = "bot_snippets";
    private static final String KEY_SESSIONS = "bot_sessions_cache";
    private static final String KEY_COMMANDS_CACHE = "bot_commands_cache";

    public static final int DEFAULT_PORT_TLS = 443;
    public static final int DEFAULT_PORT_PLAIN = 80;
    public static final int MAX_HISTORY = 20;
    public static final int MAX_QUEUE = 50;

    private VlalBotConfig() {}

    public static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public static String getHost() {
        return prefs().getString(KEY_HOST, "");
    }

    public static void setHost(String host) {
        prefs().edit().putString(KEY_HOST, host == null ? "" : host.trim()).apply();
    }

    public static int getPort() {
        final int fallback = isTls() ? DEFAULT_PORT_TLS : DEFAULT_PORT_PLAIN;
        final int port = prefs().getInt(KEY_PORT, fallback);
        return port > 0 && port <= 65535 ? port : fallback;
    }

    public static void setPort(int port) {
        prefs().edit().putInt(KEY_PORT, port).apply();
    }

    public static boolean isTls() {
        return prefs().getBoolean(KEY_TLS, true);
    }

    public static void setTls(boolean tls) {
        prefs().edit().putBoolean(KEY_TLS, tls).apply();
    }

    public static String getToken() {
        final String token = prefs().getString(KEY_TOKEN, null);
        return token == null ? "" : token;
    }

    public static void setToken(String token) {
        prefs().edit().putString(KEY_TOKEN, token == null ? "" : token).apply();
    }

    public static String getSessionId() {
        final String session = prefs().getString(KEY_SESSION, null);
        return session == null ? "" : session;
    }

    public static void setSessionId(String session) {
        prefs().edit().putString(KEY_SESSION, session == null ? "" : session).apply();
    }

    /** Стабильный идентификатор этого клиента, создаётся один раз и переживает перезапуски. */
    public static String getClientId() {
        SharedPreferences p = prefs();
        String id = p.getString(KEY_CLIENT_ID, null);
        if (TextUtils.isEmpty(id)) {
            id = UUID.randomUUID().toString();
            p.edit().putString(KEY_CLIENT_ID, id).apply();
        }
        return id;
    }

    public static long getLinkedUserId() {
        return prefs().getLong(KEY_LINKED_USER, 0L);
    }

    public static void setLinkedUserId(long userId) {
        prefs().edit().putLong(KEY_LINKED_USER, userId).apply();
    }

    public static boolean isConfigured() {
        return !TextUtils.isEmpty(getHost());
    }

    public static boolean isLinked() {
        return getLinkedUserId() != 0L;
    }

    public static String getAddress() {
        return getHost() + ":" + getPort();
    }

    // ── язык команд ─────────────────────────────────────────────────

    /** Режим языка: auto / ru / en. */
    public static String getLanguageMode() {
        return prefs().getString(KEY_LANG, "auto");
    }

    public static void setLanguageMode(String mode) {
        prefs().edit().putString(KEY_LANG, mode == null ? "auto" : mode).apply();
    }

    public static String cycleLanguageMode() {
        String cur = getLanguageMode();
        String next = "auto".equals(cur) ? "ru" : "ru".equals(cur) ? "en" : "auto";
        setLanguageMode(next);
        return next;
    }

    public static boolean isRussian() {
        String mode = getLanguageMode();
        if ("ru".equals(mode)) return true;
        if ("en".equals(mode)) return false;
        try {
            String code = LocaleController.getInstance().getCurrentLocale().getLanguage();
            return code != null && code.toLowerCase().startsWith("ru");
        } catch (Throwable ignore) {
            return false;
        }
    }

    // ── избранные команды ───────────────────────────────────────────

    public static List<String> getFavorites() {
        ArrayList<String> out = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(prefs().getString(KEY_FAVORITES, "[]"));
            for (int i = 0; i < arr.length(); i++) {
                String id = arr.optString(i);
                if (!TextUtils.isEmpty(id) && !out.contains(id)) out.add(id);
            }
        } catch (Throwable ignore) {
        }
        return out;
    }

    public static void setFavorites(List<String> ids) {
        JSONArray arr = new JSONArray();
        if (ids != null) {
            for (String id : ids) {
                if (!TextUtils.isEmpty(id)) arr.put(id);
            }
        }
        prefs().edit().putString(KEY_FAVORITES, arr.toString()).apply();
    }

    public static boolean isFavorite(String id) {
        return id != null && getFavorites().contains(id);
    }

    public static void toggleFavorite(String id) {
        if (TextUtils.isEmpty(id)) return;
        List<String> fav = getFavorites();
        if (fav.contains(id)) fav.remove(id); else fav.add(0, id);
        setFavorites(fav);
    }

    // ── история команд ──────────────────────────────────────────────

    public static JSONArray getHistory() {
        try {
            return new JSONArray(prefs().getString(KEY_HISTORY, "[]"));
        } catch (Throwable ignore) {
            return new JSONArray();
        }
    }

    public static void addHistory(String cmd, long chatId) {
        if (TextUtils.isEmpty(cmd)) return;
        try {
            JSONArray old = getHistory();
            JSONArray out = new JSONArray();
            JSONObject item = new JSONObject();
            item.put("cmd", cmd);
            item.put("chat", chatId);
            item.put("ts", System.currentTimeMillis());
            out.put(item);
            for (int i = 0; i < old.length() && out.length() < MAX_HISTORY; i++) {
                JSONObject o = old.optJSONObject(i);
                if (o == null) continue;
                if (cmd.equals(o.optString("cmd")) && o.optLong("chat") == chatId) continue;
                out.put(o);
            }
            prefs().edit().putString(KEY_HISTORY, out.toString()).apply();
        } catch (Throwable ignore) {
        }
    }

    // ── оффлайн-очередь exec ────────────────────────────────────────

    public static JSONArray getQueue() {
        try {
            return new JSONArray(prefs().getString(KEY_QUEUE, "[]"));
        } catch (Throwable ignore) {
            return new JSONArray();
        }
    }

    public static void setQueue(JSONArray queue) {
        prefs().edit().putString(KEY_QUEUE, queue == null ? "[]" : queue.toString()).apply();
    }

    public static int getQueueSize() {
        return getQueue().length();
    }

    // ── кэш ответов сервера ─────────────────────────────────────────

    public static String getSnippetsJson() {
        return prefs().getString(KEY_SNIPPETS, "[]");
    }

    public static void setSnippetsJson(String json) {
        prefs().edit().putString(KEY_SNIPPETS, json == null ? "[]" : json).apply();
    }

    public static String getSessionsCacheJson() {
        return prefs().getString(KEY_SESSIONS, "[]");
    }

    public static void setSessionsCacheJson(String json) {
        prefs().edit().putString(KEY_SESSIONS, json == null ? "[]" : json).apply();
    }

    public static String getCommandsCacheJson() {
        return prefs().getString(KEY_COMMANDS_CACHE, "[]");
    }

    public static void setCommandsCacheJson(String json) {
        prefs().edit().putString(KEY_COMMANDS_CACHE, json == null ? "[]" : json).apply();
    }

    /** Сбрасывает адрес, порт, сессию и привязку. clientId остаётся — он не секрет. */
    public static void reset() {
        SharedPreferences.Editor e = prefs().edit()
                .remove(KEY_HOST)
                .remove(KEY_PORT)
                .remove(KEY_TOKEN)
                .remove(KEY_SESSION)
                .remove(KEY_LINKED_USER);
        e.apply();
    }
}

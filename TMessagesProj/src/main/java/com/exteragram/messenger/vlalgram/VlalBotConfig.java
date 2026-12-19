package com.exteragram.messenger.vlalgram;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;

import org.telegram.messenger.ApplicationLoader;

import java.util.UUID;

/**
 * Хранилище настроек прямого подключения к серверу vlalBot.
 * Секретов в коде нет: адрес вводит пользователь, токен выдаёт сервер после /link.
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

    public static final int DEFAULT_PORT_TLS = 443;
    public static final int DEFAULT_PORT_PLAIN = 80;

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
        return !TextUtils.isEmpty(getToken()) && getLinkedUserId() != 0L;
    }

    public static String getAddress() {
        return getHost() + ":" + getPort();
    }

    /** Сбрасывает адрес, порт, сессию и привязку. clientId остаётся — он не секрет. */
    public static void reset() {
        prefs().edit()
                .remove(KEY_HOST)
                .remove(KEY_PORT)
                .remove(KEY_TOKEN)
                .remove(KEY_SESSION)
                .remove(KEY_LINKED_USER)
                .apply();
    }
}

package com.exteragram.messenger.vlalgram;

import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;

import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.messenger.FileLog;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.WebSocket;
import okhttp3.WebSocketListener;

/**
 * Постоянное WebSocket-соединение с сервером vlalBot (напрямую, без Telegram).
 * Одно на процесс: hello -> linked / link_key -> commands -> exec.
 * Протокол v2: ping/pong (задержка), сессии, сниппеты, share, оффлайн-очередь.
 */
public final class VlalBotClient {

    public interface Listener {
        default void onStateChanged(boolean connected, boolean linked) { }
        default void onLinkKey(String key, String bot, int expiresIn) { }
        default void onCommands(List<VlalBotCommand> items, List<VlalBotSnippet> snippets) { }
        default void onExecResult(String req, boolean ok, String detail, boolean active, int durationMs) { }
        default void onSessions(List<VlalBotSession> items) { }
        default void onShareResult(String req, boolean ok, String detail) { }
        default void onLatency(int latencyMs) { }
        default void onQueueChanged() { }
    }

    public static final class VlalBotCommand {
        public String id, cmd, nameRu, nameEn, descRu, descEn;
        public String name(boolean ru) { return ru ? nameRu : nameEn; }
        public String desc(boolean ru) { return ru ? descRu : descEn; }
    }

    public static final class VlalBotSnippet {
        public String id, nameRu, nameEn, textRu, textEn;
        public String name(boolean ru) { return ru ? nameRu : nameEn; }
        public String text(boolean ru) { return ru ? textRu : textEn; }
    }

    public static final class VlalBotSession {
        public String clientId, device, lang, appVersion;
        public boolean online, current;
        public long lastSeen;
    }

    private static final VlalBotClient INSTANCE = new VlalBotClient();
    public static VlalBotClient getInstance() { return INSTANCE; }

    private final Handler main = new Handler(Looper.getMainLooper());
    private final CopyOnWriteArrayList<Listener> listeners = new CopyOnWriteArrayList<>();
    private OkHttpClient http;
    private WebSocket socket;
    private volatile boolean linked, connected, stopped = true;
    private volatile int attempt;
    private volatile int latencyMs = -1;
    private volatile String serverVersion = "";
    private int reqCounter;
    private boolean pingScheduled;
    private volatile boolean pendingLinkRequest;

    private VlalBotClient() { }

    public void addListener(Listener l) {
        if (l != null && !listeners.contains(l)) listeners.add(l);
    }

    public void removeListener(Listener l) {
        listeners.remove(l);
    }

    public boolean isConnected() { return connected; }
    public boolean isLinked() { return linked; }
    public int getLatencyMs() { return latencyMs; }
    public String getServerVersion() { return serverVersion; }
    public int getPendingCount() { return VlalBotConfig.getQueueSize(); }

    public synchronized void start() {
        if (!VlalBotConfig.isConfigured()) return;
        stopped = false;
        if (socket != null && connected) return;
        connect();
    }

    public synchronized void stop() {
        stopped = true;
        if (socket != null) {
            try { socket.close(1000, "bye"); } catch (Exception ignore) { }
            socket = null;
        }
        connected = false;
        pingScheduled = false;
        linked = false;
        for (Listener l : listeners) main.post(() -> l.onStateChanged(false, false));
    }

    public synchronized void restart() {
        stop();
        start();
    }

    private String url() {
        String scheme = VlalBotConfig.isTls() ? "wss" : "ws";
        return scheme + "://" + VlalBotConfig.getHost() + ":" + VlalBotConfig.getPort() + "/vlalgram/ws";
    }

    private void connect() {
        if (stopped) return;
        if (http == null) {
            http = new OkHttpClient.Builder()
                    .pingInterval(20, TimeUnit.SECONDS)
                    .connectTimeout(10, TimeUnit.SECONDS)
                    .readTimeout(0, TimeUnit.SECONDS)
                    .build();
        }
        try {
            Request req = new Request.Builder().url(url()).build();
            socket = http.newWebSocket(req, new WebSocketListener() {
                @Override public void onOpen(@NonNull WebSocket ws, @NonNull Response response) {
                    attempt = 0;
                    connected = true;
                    try {
                        JSONObject o = new JSONObject();
                        o.put("type", "hello");
                        o.put("client_id", VlalBotConfig.getClientId());
                        o.put("proto", 2);
                        o.put("device", (Build.MANUFACTURER + " " + Build.MODEL).trim());
                        o.put("lang", VlalBotConfig.isRussian() ? "ru" : "en");
                        o.put("app_version", "1.1");
                        ws.send(o.toString());
                    } catch (Exception e) { FileLog.e(e); }
                    schedulePing();
                }

                @Override public void onMessage(@NonNull WebSocket ws, @NonNull String text) {
                    handle(text);
                }

                @Override public void onClosed(@NonNull WebSocket ws, int code, @NonNull String reason) {
                    if (code == 4001) {
                        stopped = true;
                        linked = false;
                        VlalBotConfig.setLinkedUserId(0);
                    }
                    disconnected();
                }

                @Override public void onFailure(@NonNull WebSocket ws, @NonNull Throwable t, Response response) {
                    if (!stopped) FileLog.e(t);
                    disconnected();
                }
            });
        } catch (Exception e) {
            FileLog.e(e);
            disconnected();
        }
    }

    private void schedulePing() {
        if (pingScheduled) return;
        pingScheduled = true;
        main.postDelayed(new Runnable() {
            @Override public void run() {
                if (!connected || stopped) {
                    pingScheduled = false;
                    return;
                }
                try {
                    JSONObject o = new JSONObject();
                    o.put("type", "ping");
                    o.put("t", System.currentTimeMillis());
                    send(o);
                } catch (Exception ignore) { }
                main.postDelayed(this, 15000);
            }
        }, 15000);
    }

    private synchronized void disconnected() {
        connected = false;
        socket = null;
        for (Listener l : listeners) main.post(() -> l.onStateChanged(false, linked));
        if (stopped) return;
        int delay = Math.min(30, 1 << Math.min(attempt++, 5));
        main.postDelayed(this::connect, delay * 1000L);
    }

    private void send(JSONObject o) {
        WebSocket ws = socket;
        if (ws != null && connected) {
            try { ws.send(o.toString()); } catch (Exception e) { FileLog.e(e); }
        }
    }

    public void requestLink() {
        pendingLinkRequest = true;
        sendRequestLink();
    }

    private void sendRequestLink() {
        if (!connected || stopped) return;
        try {
            JSONObject o = new JSONObject();
            o.put("type", "request_link");
            send(o);
            pendingLinkRequest = false;
        } catch (Exception ignore) { }
    }

    public void requestCommands() {
        try { JSONObject o = new JSONObject(); o.put("type", "get_commands"); send(o); } catch (Exception ignore) { }
    }

    public void requestSessions() {
        try { JSONObject o = new JSONObject(); o.put("type", "get_sessions"); send(o); } catch (Exception ignore) { }
    }

    public void revokeSession(String clientId) {
        try {
            JSONObject o = new JSONObject();
            o.put("type", "revoke_session");
            o.put("client_id", clientId);
            send(o);
        } catch (Exception ignore) { }
    }

    public void unlink() {
        try { JSONObject o = new JSONObject(); o.put("type", "unlink"); send(o); } catch (Exception ignore) { }
    }

    /** Отвязывает клиент на сервере и через короткую паузу закрывает соединение. */
    public void unlinkAndStop() {
        if (connected && linked) {
            try {
                JSONObject o = new JSONObject();
                o.put("type", "unlink");
                send(o);
            } catch (Exception ignore) { }
        }
        pendingLinkRequest = false;
        VlalBotConfig.setLinkedUserId(0L);
        linked = false;
        main.postDelayed(this::stop, 300);
    }

    public String nextReqId() {
        return System.currentTimeMillis() + "-" + (++reqCounter);
    }

    /** Отправляет команду или ставит в оффлайн-очередь, если связи нет. */
    public void exec(String reqId, String command, long chatId) {
        if (connected && linked) {
            sendExec(reqId, command, chatId);
            return;
        }
        try {
            JSONArray q = VlalBotConfig.getQueue();
            if (q.length() >= VlalBotConfig.MAX_QUEUE) {
                JSONArray trimmed = new JSONArray();
                for (int i = 1; i < q.length(); i++) trimmed.put(q.opt(i));
                q = trimmed;
            }
            JSONObject item = new JSONObject();
            item.put("req", reqId);
            item.put("cmd", command);
            item.put("chat", chatId);
            item.put("ts", System.currentTimeMillis());
            q.put(item);
            VlalBotConfig.setQueue(q);
            notifyQueue();
        } catch (Exception e) { FileLog.e(e); }
    }

    private void sendExec(String reqId, String command, long chatId) {
        try {
            JSONObject o = new JSONObject();
            o.put("type", "exec");
            o.put("req", reqId);
            o.put("command", command);
            o.put("chat_id", chatId);
            send(o);
        } catch (Exception ignore) { }
    }

    private void flushQueue() {
        try {
            JSONArray q = VlalBotConfig.getQueue();
            if (q.length() == 0) return;
            VlalBotConfig.setQueue(new JSONArray());
            for (int i = 0; i < q.length(); i++) {
                JSONObject it = q.optJSONObject(i);
                if (it == null) continue;
                sendExec(it.optString("req"), it.optString("cmd"), it.optLong("chat"));
            }
            notifyQueue();
        } catch (Exception e) { FileLog.e(e); }
    }

    private void notifyQueue() {
        for (Listener l : listeners) main.post(l::onQueueChanged);
    }

    public boolean share(String reqId, long chatId, String senderName, String kind, String text) {
        if (!connected || !linked) {
            for (Listener l : listeners) main.post(() -> l.onShareResult(reqId, false, "offline"));
            return false;
        }
        try {
            JSONObject o = new JSONObject();
            o.put("type", "share");
            o.put("req", reqId);
            o.put("chat_id", chatId);
            o.put("sender_name", senderName == null ? "" : senderName);
            o.put("kind", kind == null ? "text" : kind);
            o.put("text", text == null ? "" : text);
            send(o);
            return true;
        } catch (Exception e) {
            FileLog.e(e);
            return false;
        }
    }

    private void handle(String text) {
        try {
            JSONObject o = new JSONObject(text);
            String type = o.optString("type");
            if ("hello_ok".equals(type)) {
                serverVersion = o.optString("version", "");
                linked = o.optBoolean("linked", false);
                long user = o.optLong("user", 0L);
                if (linked && user != 0L) {
                    VlalBotConfig.setLinkedUserId(user);
                } else if (!linked) {
                    VlalBotConfig.setLinkedUserId(0L);
                }
                for (Listener l : listeners) main.post(() -> l.onStateChanged(true, linked));
                if (linked) {
                    pendingLinkRequest = false;
                    requestCommands();
                    requestSessions();
                    flushQueue();
                } else if (pendingLinkRequest) {
                    sendRequestLink();
                }
            } else if ("link_key".equals(type)) {
                String key = o.optString("key");
                String bot = o.optString("bot");
                int exp = o.optInt("expires_in", 600);
                for (Listener l : listeners) main.post(() -> l.onLinkKey(key, bot, exp));
            } else if ("linked".equals(type)) {
                linked = true;
                long user = o.optLong("user", 0L);
                if (user != 0L) VlalBotConfig.setLinkedUserId(user);
                for (Listener l : listeners) main.post(() -> l.onStateChanged(true, true));
                requestCommands();
                requestSessions();
                flushQueue();
            } else if ("unlinked".equals(type)) {
                linked = false;
                VlalBotConfig.setLinkedUserId(0L);
                for (Listener l : listeners) main.post(() -> l.onStateChanged(connected, false));
            } else if ("commands".equals(type)) {
                JSONArray arr = o.optJSONArray("items");
                List<VlalBotCommand> out = new ArrayList<>();
                if (arr != null) {
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject it = arr.optJSONObject(i);
                        if (it == null) continue;
                        VlalBotCommand c = new VlalBotCommand();
                        c.id = it.optString("id");
                        c.cmd = it.optString("cmd");
                        JSONObject n = it.optJSONObject("name");
                        JSONObject d = it.optJSONObject("desc");
                        if (n != null) { c.nameRu = n.optString("ru"); c.nameEn = n.optString("en"); }
                        if (d != null) { c.descRu = d.optString("ru"); c.descEn = d.optString("en"); }
                        out.add(c);
                    }
                }
                List<VlalBotSnippet> snips = new ArrayList<>();
                JSONArray sarr = o.optJSONArray("snippets");
                if (sarr != null) {
                    for (int i = 0; i < sarr.length(); i++) {
                        JSONObject it = sarr.optJSONObject(i);
                        if (it == null) continue;
                        VlalBotSnippet s = new VlalBotSnippet();
                        s.id = it.optString("id");
                        JSONObject n = it.optJSONObject("name");
                        JSONObject t = it.optJSONObject("text");
                        if (n != null) { s.nameRu = n.optString("ru"); s.nameEn = n.optString("en"); }
                        if (t != null) { s.textRu = t.optString("ru"); s.textEn = t.optString("en"); }
                        snips.add(s);
                    }
                }
                try {
                    VlalBotConfig.setCommandsCacheJson(o.optJSONArray("items") != null ? o.optJSONArray("items").toString() : "[]");
                    VlalBotConfig.setSnippetsJson(o.optJSONArray("snippets") != null ? o.optJSONArray("snippets").toString() : "[]");
                } catch (Exception ignore) { }
                for (Listener l : listeners) main.post(() -> l.onCommands(out, snips));
            } else if ("sessions".equals(type)) {
                JSONArray arr = o.optJSONArray("items");
                List<VlalBotSession> out = new ArrayList<>();
                if (arr != null) {
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject it = arr.optJSONObject(i);
                        if (it == null) continue;
                        VlalBotSession s = new VlalBotSession();
                        s.clientId = it.optString("client_id");
                        s.device = it.optString("device");
                        s.lang = it.optString("lang");
                        s.appVersion = it.optString("app_version");
                        s.online = it.optBoolean("online");
                        s.current = it.optBoolean("current");
                        s.lastSeen = it.optLong("last_seen");
                        out.add(s);
                    }
                }
                try {
                    if (arr != null) VlalBotConfig.setSessionsCacheJson(arr.toString());
                } catch (Exception ignore) { }
                for (Listener l : listeners) main.post(() -> l.onSessions(out));
            } else if ("session_revoked".equals(type)) {
                requestSessions();
            } else if ("exec_result".equals(type)) {
                String req = o.optString("req");
                boolean ok = o.optBoolean("ok");
                String detail = o.optString("detail", o.optString("error"));
                boolean active = o.optBoolean("active");
                int duration = o.optInt("duration_ms", 0);
                for (Listener l : listeners) main.post(() -> l.onExecResult(req, ok, detail, active, duration));
            } else if ("share_result".equals(type)) {
                String req = o.optString("req");
                boolean ok = o.optBoolean("ok");
                String detail = o.optString("detail");
                for (Listener l : listeners) main.post(() -> l.onShareResult(req, ok, detail));
            } else if ("pong".equals(type)) {
                long t = o.optLong("t", 0L);
                if (t > 0) {
                    int rtt = (int) Math.max(0, System.currentTimeMillis() - t);
                    latencyMs = rtt;
                    for (Listener l : listeners) main.post(() -> l.onLatency(rtt));
                }
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
    }
}

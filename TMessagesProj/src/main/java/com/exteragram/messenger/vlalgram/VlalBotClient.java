package com.exteragram.messenger.vlalgram;

import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;

import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.messenger.FileLog;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.WebSocket;
import okhttp3.WebSocketListener;

/**
 * Постоянное WebSocket-соединение с сервером vlalBot (напрямую, без Telegram).
 * Одно на процесс: hello -> linked / link_key -> commands -> exec.
 */
public final class VlalBotClient {

    public interface Listener {
        void onStateChanged(boolean connected, boolean linked);
        void onLinkKey(String key, String bot, int expiresIn);
        void onCommands(List<VlalBotCommand> items);
        void onExecResult(String req, boolean ok, String detail, boolean active);
    }

    public static final class VlalBotCommand {
        public String id, cmd, nameRu, nameEn, descRu, descEn;
        public String name(boolean ru) { return ru ? nameRu : nameEn; }
        public String desc(boolean ru) { return ru ? descRu : descEn; }
    }

    private static final VlalBotClient INSTANCE = new VlalBotClient();
    public static VlalBotClient getInstance() { return INSTANCE; }

    private final Handler main = new Handler(Looper.getMainLooper());
    private final Listener defaultListener = new Listener() {
        public void onStateChanged(boolean c, boolean l) { }
        public void onLinkKey(String k, String b, int e) { }
        public void onCommands(List<VlalBotCommand> i) { }
        public void onExecResult(String r, boolean ok, String d, boolean a) { }
    };
    private volatile Listener listener = defaultListener;
    private OkHttpClient http;
    private WebSocket socket;
    private boolean linked, connected, stopped = true;
    private int attempt;

    private VlalBotClient() { }

    public void setListener(Listener l) { listener = l == null ? defaultListener : l; }
    public boolean isConnected() { return connected; }
    public boolean isLinked() { return linked; }

    public synchronized void start() {
        if (!VlalBotConfig.isConfigured()) return;
        stopped = false;
        connect();
    }

    public synchronized void stop() {
        stopped = true;
        if (socket != null) {
            try { socket.close(1000, "bye"); } catch (Exception ignore) { }
            socket = null;
        }
        connected = false;
        main.post(() -> listener.onStateChanged(false, linked));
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
                        o.put("proto", 1);
                        ws.send(o.toString());
                    } catch (Exception e) { FileLog.e(e); }
                }

                @Override public void onMessage(@NonNull WebSocket ws, @NonNull String text) {
                    handle(text);
                }

                @Override public void onClosed(@NonNull WebSocket ws, int code, @NonNull String reason) {
                    disconnected();
                }

                @Override public void onFailure(@NonNull WebSocket ws, @NonNull Throwable t, Response response) {
                    FileLog.e(t);
                    disconnected();
                }
            });
        } catch (Exception e) {
            FileLog.e(e);
            disconnected();
        }
    }

    private synchronized void disconnected() {
        connected = false;
        socket = null;
        main.post(() -> listener.onStateChanged(false, linked));
        if (stopped) return;
        int delay = Math.min(30, 1 << Math.min(attempt++, 5));
        main.postDelayed(this::connect, delay * 1000L);
    }

    private void send(JSONObject o) {
        WebSocket ws = socket;
        if (ws != null) {
            try { ws.send(o.toString()); } catch (Exception e) { FileLog.e(e); }
        }
    }

    public void requestLink() {
        try { JSONObject o = new JSONObject(); o.put("type", "request_link"); send(o); } catch (Exception ignore) { }
    }

    public void requestCommands() {
        try { JSONObject o = new JSONObject(); o.put("type", "get_commands"); send(o); } catch (Exception ignore) { }
    }

    public void exec(String reqId, String command, long chatId) {
        try {
            JSONObject o = new JSONObject();
            o.put("type", "exec");
            o.put("req", reqId);
            o.put("command", command);
            o.put("chat_id", chatId);
            send(o);
        } catch (Exception ignore) { }
    }

    private void handle(String text) {
        try {
            JSONObject o = new JSONObject(text);
            String type = o.optString("type");
            if ("hello_ok".equals(type)) {
                linked = o.optBoolean("linked", false);
                main.post(() -> listener.onStateChanged(true, linked));
                if (linked) requestCommands();
            } else if ("link_key".equals(type)) {
                String key = o.optString("key");
                String bot = o.optString("bot");
                int exp = o.optInt("expires_in", 600);
                main.post(() -> listener.onLinkKey(key, bot, exp));
            } else if ("linked".equals(type)) {
                linked = true;
                main.post(() -> listener.onStateChanged(true, true));
                requestCommands();
            } else if ("unlinked".equals(type)) {
                linked = false;
                main.post(() -> listener.onStateChanged(true, false));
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
                main.post(() -> listener.onCommands(out));
            } else if ("exec_result".equals(type)) {
                String req = o.optString("req");
                boolean ok = o.optBoolean("ok");
                String detail = o.optString("detail", o.optString("error"));
                boolean active = o.optBoolean("active");
                main.post(() -> listener.onExecResult(req, ok, detail, active));
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
    }
}

package com.exteragram.messenger.vlalgram;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.RecyclerView;

import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.TextCell;
import org.telegram.ui.ChatActivity;
import org.telegram.ui.Components.BottomSheetWithRecyclerListView;
import org.telegram.ui.Components.RecyclerListView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Панель @vlalikoffcbot в скрепке:
 *  - статус (online/задержка/версия/кол-во команд) и ошибки только в панели;
 *  - избранные команды сверху (перетаскивание долгим тапом), долгий тап по
 *    команде — закрепить/открепить;
 *  - история последних команд + «повторить» в один тап;
 *  - сниппеты сервера подставляются в поле «Своя команда»;
 *  - оффлайн-очередь и локальное уведомление о завершении долгой команды.
 */
public class VlalBotPanel extends BottomSheetWithRecyclerListView {

    private static final int TYPE_HEADER = 0;
    private static final int TYPE_SECTION = 1;
    private static final int TYPE_FAVORITE = 2;
    private static final int TYPE_COMMAND = 3;
    private static final int TYPE_HISTORY = 4;
    private static final int TYPE_SNIPPET = 5;
    private static final int TYPE_ACTION = 6;

    private final ChatActivity chatActivity;
    private final long chatId;
    private final VlalBotClient client = VlalBotClient.getInstance();
    private final List<Row> rows = new ArrayList<>();
    private final List<VlalBotClient.VlalBotCommand> commands = new ArrayList<>();
    private final List<VlalBotClient.VlalBotSnippet> snippets = new ArrayList<>();
    private final Map<String, String> inflight = new HashMap<>();
    private final Set<String> notifiedReqs = new HashSet<>();

    private Adapter adapter;
    private RecyclerListView listView;
    private ItemTouchHelper touchHelper;
    private String lastStatus = "";

    private static final class Row {
        int type;
        String id;
        String cmd;
        String title;
        String subtitle;
    }

    private final VlalBotClient.Listener botListener = new VlalBotClient.Listener() {
        @Override public void onStateChanged(boolean connected, boolean linked) {
            rebuild();
        }
        @Override public void onCommands(List<VlalBotClient.VlalBotCommand> items, List<VlalBotClient.VlalBotSnippet> snips) {
            commands.clear();
            if (items != null) commands.addAll(items);
            snippets.clear();
            if (snips != null) snippets.addAll(snips);
            rebuild();
        }
        @Override public void onExecResult(String req, boolean ok, String detail, boolean active, int durationMs) {
            String cmd = inflight.remove(req);
            if (cmd != null) {
                lastStatus = ok
                        ? "✓ " + cmd + " (" + durationMs + " мс" + (active ? ", активно" : "") + ")"
                        : "Ошибка: " + cmd + " — " + (detail == null ? "?" : detail);
                if (durationMs >= 3000 && !notifiedReqs.contains(req)) {
                    notifiedReqs.add(req);
                    boolean chatClosed = chatActivity == null || chatActivity.isPaused() || chatActivity.getParentActivity() == null;
                    if (chatClosed) notifyFinished(cmd, ok, detail);
                }
            }
            rebuild();
        }
        @Override public void onLatency(int latencyMs) { rebuild(); }
        @Override public void onQueueChanged() { rebuild(); }
    };

    public VlalBotPanel(ChatActivity activity, long dialogId) {
        super(activity, true, false);
        this.chatActivity = activity;
        this.chatId = dialogId;
        loadCachedCommands();
        client.addListener(botListener);
        if (client.isConnected() && client.isLinked()) {
            client.requestCommands();
        }
        setOnDismissListener(dialog -> client.removeListener(botListener));
        rebuild();
    }

    @Override protected CharSequence getTitle() {
        return "@vlalikoffcbot";
    }

    @Override protected RecyclerListView.SelectionAdapter createAdapter(RecyclerListView listView) {
        this.listView = listView;
        adapter = new Adapter();
        listView.setOnItemClickListener((view, position) -> {
            if (position < 0 || position >= rows.size()) return;
            Row row = rows.get(position);
            if (row.type == TYPE_FAVORITE || row.type == TYPE_COMMAND) {
                execute(row.cmd);
            } else if (row.type == TYPE_HISTORY) {
                execute(row.cmd);
            } else if (row.type == TYPE_SNIPPET) {
                showCustomCommandDialog(row.cmd);
            } else if (row.type == TYPE_ACTION) {
                showCustomCommandDialog(null);
            }
        });
        listView.setOnItemLongClickListener((view, position) -> {
            if (position < 0 || position >= rows.size()) return false;
            Row row = rows.get(position);
            if (row.type == TYPE_FAVORITE) {
                RecyclerView.ViewHolder holder = listView.findViewHolderForAdapterPosition(position);
                if (holder != null && touchHelper != null) touchHelper.startDrag(holder);
                return true;
            }
            if (row.type == TYPE_COMMAND) {
                VlalBotConfig.toggleFavorite(row.id);
                lastStatus = VlalBotConfig.isFavorite(row.id) ? "Закреплено: " + row.title : "Откреплено: " + row.title;
                rebuild();
                return true;
            }
            return false;
        });
        ItemTouchHelper.Callback cb = new ItemTouchHelper.Callback() {
            @Override public boolean isLongPressDragEnabled() { return false; }
            @Override public boolean isItemViewSwipeEnabled() { return false; }
            @Override public int getMovementFlags(@NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder vh) {
                int pos = vh.getAdapterPosition();
                if (pos < 0 || pos >= rows.size() || rows.get(pos).type != TYPE_FAVORITE) return 0;
                return makeMovementFlags(ItemTouchHelper.UP | ItemTouchHelper.DOWN, 0);
            }
            @Override public boolean onMove(@NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder src, @NonNull RecyclerView.ViewHolder dst) {
                int from = src.getAdapterPosition();
                int to = dst.getAdapterPosition();
                if (from < 0 || to < 0 || from >= rows.size() || to >= rows.size()) return false;
                if (rows.get(from).type != TYPE_FAVORITE || rows.get(to).type != TYPE_FAVORITE) return false;
                Row moved = rows.remove(from);
                rows.add(to, moved);
                saveFavoritesOrder();
                if (adapter != null) adapter.notifyItemMoved(from, to);
                return true;
            }
            @Override public void onSwiped(@NonNull RecyclerView.ViewHolder vh, int direction) { }
            @Override public void clearView(@NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder vh) {
                super.clearView(rv, vh);
            }
        };
        touchHelper = new ItemTouchHelper(cb);
        touchHelper.attachToRecyclerView(listView);
        return adapter;
    }

    private void loadCachedCommands() {
        commands.clear();
        snippets.clear();
        try {
            JSONArray arr = new JSONArray(VlalBotConfig.getCommandsCacheJson());
            for (int i = 0; i < arr.length(); i++) {
                JSONObject it = arr.optJSONObject(i);
                if (it == null) continue;
                VlalBotClient.VlalBotCommand c = new VlalBotClient.VlalBotCommand();
                c.id = it.optString("id");
                c.cmd = it.optString("cmd");
                JSONObject n = it.optJSONObject("name");
                JSONObject d = it.optJSONObject("desc");
                if (n != null) { c.nameRu = n.optString("ru"); c.nameEn = n.optString("en"); }
                if (d != null) { c.descRu = d.optString("ru"); c.descEn = d.optString("en"); }
                commands.add(c);
            }
            JSONArray sarr = new JSONArray(VlalBotConfig.getSnippetsJson());
            for (int i = 0; i < sarr.length(); i++) {
                JSONObject it = sarr.optJSONObject(i);
                if (it == null) continue;
                VlalBotClient.VlalBotSnippet s = new VlalBotClient.VlalBotSnippet();
                s.id = it.optString("id");
                JSONObject n = it.optJSONObject("name");
                JSONObject t = it.optJSONObject("text");
                if (n != null) { s.nameRu = n.optString("ru"); s.nameEn = n.optString("en"); }
                if (t != null) { s.textRu = t.optString("ru"); s.textEn = t.optString("en"); }
                snippets.add(s);
            }
        } catch (Throwable ignore) { }
    }

    private VlalBotClient.VlalBotCommand findCommand(String id) {
        for (VlalBotClient.VlalBotCommand c : commands) {
            if (id != null && id.equals(c.id)) return c;
        }
        return null;
    }

    private static String prettyCmd(String cmd) {
        return cmd == null ? "" : cmd.replaceFirst("^\\.", "");
    }

    private void rebuild() {
        if (rows == null) return;
        rows.clear();
        boolean ru = VlalBotConfig.isRussian();
        boolean connected = client.isConnected();
        boolean linked = client.isLinked();
        int lat = client.getLatencyMs();
        String ver = client.getServerVersion();
        StringBuilder head = new StringBuilder();
        head.append(connected ? "● бот online" : "○ бот offline");
        if (!connected) head.append(" (переподключение…)");
        if (lat >= 0 && connected) head.append(" · ").append(lat).append(" мс");
        if (!TextUtils.isEmpty(ver)) head.append(" · v").append(ver);
        head.append(" · ").append(commands.size()).append(" ком.");
        if (linked) head.append(" · привязан"); else head.append(" · не привязан");
        int queue = client.getPendingCount();
        if (queue > 0) head.append(" · ждёт сеть: ").append(queue);

        Row h = new Row();
        h.type = TYPE_HEADER;
        h.title = head.toString();
        h.subtitle = TextUtils.isEmpty(lastStatus) ? (linked ? "Выбери команду" : "Привяжи vlalGram в настройках → vlalBot") : lastStatus;
        rows.add(h);

        List<String> favorites = VlalBotConfig.getFavorites();
        if (!favorites.isEmpty()) {
            Row sec = new Row();
            sec.type = TYPE_SECTION;
            sec.title = "ИЗБРАННЫЕ (долгий тап — перетащить)";
            rows.add(sec);
            for (String id : favorites) {
                VlalBotClient.VlalBotCommand c = findCommand(id);
                if (c == null) continue;
                Row r = new Row();
                r.type = TYPE_FAVORITE;
                r.id = c.id;
                r.cmd = c.cmd;
                r.title = c.name(ru);
                r.subtitle = c.desc(ru);
                rows.add(r);
            }
        }

        Row secCmd = new Row();
        secCmd.type = TYPE_SECTION;
        secCmd.title = "КОМАНДЫ @vlalikoffcbot";
        rows.add(secCmd);
        for (VlalBotClient.VlalBotCommand c : commands) {
            Row r = new Row();
            r.type = TYPE_COMMAND;
            r.id = c.id;
            r.cmd = c.cmd;
            r.title = c.name(ru) + (VlalBotConfig.isFavorite(c.id) ? " ★" : "");
            r.subtitle = c.desc(ru) + " · " + c.cmd;
            rows.add(r);
        }

        if (!snippets.isEmpty()) {
            Row sec = new Row();
            sec.type = TYPE_SECTION;
            sec.title = "СНИППЕТЫ";
            rows.add(sec);
            for (VlalBotClient.VlalBotSnippet s : snippets) {
                Row r = new Row();
                r.type = TYPE_SNIPPET;
                r.id = s.id;
                r.cmd = s.text(ru);
                r.title = s.name(ru);
                r.subtitle = s.text(ru);
                rows.add(r);
            }
        }

        Row action = new Row();
        action.type = TYPE_ACTION;
        action.title = "✎ Своя команда…";
        rows.add(action);

        JSONArray hist = VlalBotConfig.getHistory();
        if (hist.length() > 0) {
            Row sec = new Row();
            sec.type = TYPE_SECTION;
            sec.title = "ИСТОРИЯ (тап — повторить)";
            rows.add(sec);
            for (int i = 0; i < hist.length() && i < 8; i++) {
                JSONObject o = hist.optJSONObject(i);
                if (o == null) continue;
                Row r = new Row();
                r.type = TYPE_HISTORY;
                r.cmd = o.optString("cmd");
                r.title = "↻ " + r.cmd;
                r.subtitle = o.optLong("chat") == chatId ? "этот чат" : "чат " + o.optLong("chat");
                rows.add(r);
            }
        }
        if (adapter != null) adapter.notifyDataSetChanged();
        if (listView != null) listView.requestLayout();
    }

    private void saveFavoritesOrder() {
        List<String> ids = new ArrayList<>();
        for (Row r : rows) {
            if (r.type == TYPE_FAVORITE && !TextUtils.isEmpty(r.id)) ids.add(r.id);
        }
        VlalBotConfig.setFavorites(ids);
    }

    private void execute(String cmd) {
        if (TextUtils.isEmpty(cmd)) return;
        VlalBotConfig.addHistory(cmd, chatId);
        String req = client.nextReqId();
        inflight.put(req, cmd);
        client.exec(req, cmd, chatId);
        if (client.isConnected() && client.isLinked()) {
            lastStatus = "Выполняется: " + cmd;
        } else {
            lastStatus = "Ждёт сеть (в очереди): " + cmd;
        }
        rebuild();
    }

    private void showCustomCommandDialog(String prefill) {
        Context ctx = getContext();
        if (ctx == null) return;
        final EditText input = new EditText(ctx);
        input.setSingleLine(true);
        input.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f);
        input.setHint("команда или текст сниппета");
        if (prefill != null) input.setText(prefill);
        input.setSelection(input.getText().length());
        FrameLayout container = new FrameLayout(ctx);
        container.setPadding(AndroidUtilities.dp(24), AndroidUtilities.dp(8), AndroidUtilities.dp(24), AndroidUtilities.dp(8));
        container.addView(input, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        new AlertDialog.Builder(ctx, resourcesProvider)
                .setTitle("Своя команда")
                .setView(container)
                .setPositiveButton("Отправить", (dialog, which) -> {
                    String text = input.getText() == null ? "" : input.getText().toString().trim();
                    if (!TextUtils.isEmpty(text)) execute(text);
                })
                .setNegativeButton(ctx.getString(R.string.Cancel), null)
                .show();
    }

    private void notifyFinished(String cmd, boolean ok, String detail) {
        try {
            Context ctx = org.telegram.messenger.ApplicationLoader.applicationContext;
            NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            String channel = "vlalgram_bot";
            if (android.os.Build.VERSION.SDK_INT >= 26) {
                NotificationChannel ch = new NotificationChannel(channel, "vlalGram Bot", NotificationManager.IMPORTANCE_LOW);
                nm.createNotificationChannel(ch);
            }
            NotificationCompat.Builder b = new NotificationCompat.Builder(ctx, channel)
                    .setSmallIcon(R.drawable.notification)
                    .setContentTitle(ok ? "vlalBot: команда выполнена" : "vlalBot: ошибка команды")
                    .setContentText(cmd + (TextUtils.isEmpty(detail) ? "" : " — " + detail))
                    .setAutoCancel(true);
            nm.notify((int) (System.currentTimeMillis() & 0x7fffffff), b.build());
        } catch (Throwable ignore) { }
    }

    private class Adapter extends RecyclerListView.SelectionAdapter {
        @NonNull @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            TextCell cell = new TextCell(getContext(), resourcesProvider);
            cell.setLayoutParams(new RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            return new RecyclerListView.Holder(cell);
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
            TextCell cell = (TextCell) holder.itemView;
            Row r = rows.get(position);
            boolean divider = position + 1 < rows.size() && rows.get(position + 1).type == r.type;
            if (r.type == TYPE_HEADER) {
                cell.setTextAndValue(r.title, r.subtitle, divider);
            } else if (r.type == TYPE_SECTION) {
                cell.setText(r.title, false);
                cell.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlueText, resourcesProvider));
            } else if (r.type == TYPE_SNIPPET || r.type == TYPE_ACTION) {
                cell.setTextAndValue(r.title, r.subtitle == null ? "" : r.subtitle, divider);
            } else {
                cell.setTextAndValue(r.title, r.subtitle == null ? "" : r.subtitle, divider);
            }
        }

        @Override
        public int getItemCount() { return rows.size(); }

        @Override
        public boolean isEnabled(RecyclerView.ViewHolder holder) { return true; }
    }
}

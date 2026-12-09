package com.lucasli.meqr;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.AssetFileDescriptor;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.text.InputFilter;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

final class SupportTickets {
    static final int PICK_ATTACHMENT = 1008;
    private static final long MAX_ATTACHMENT_BYTES = 50L * 1024L * 1024L;
    private static final long MAX_LOG_BYTES = 256L * 1024L;
    private static final int MAX_EVIDENCE = 5;
    private static final String BLANK_CODE_PATTERN = "[A-HJ-KM-NP-Z2-9]{6}";
    private static final String BASE = "https://report.meqrcode.cn";
    private static final String PREFS = "support";
    private static Context appContext;
    private static final long ALERT_THROTTLE_MS = 60_000L;
    private static volatile String alertText;
    private static volatile long lastAlertCheck;
    private static boolean fetchingBlank;
    private static boolean blankFetchQueued;
    private static long blankEpoch;
    private static Runnable pendingBlankCallback;
    private static java.lang.ref.WeakReference<Activity> pendingBlankHost;
    private static java.util.function.Consumer<Uri> attachmentCallback;

    static final class TooLarge extends Exception { }
    static final class SubmitRateLimited extends Exception { }

    private static final class SelectedAttachment {
        final Uri uri;
        final String name;
        final String mime;
        final long size;

        SelectedAttachment(Uri uri, String name, String mime, long size) {
            this.uri = uri;
            this.name = name;
            this.mime = mime;
            this.size = size;
        }
    }

    static synchronized String deviceId(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String id = prefs.getString("device_id", "");
        if (id.isEmpty()) {
            id = UUID.randomUUID().toString();
            prefs.edit().putString("device_id", id).apply();
        }
        return id;
    }

    static synchronized String cachedBlankCode(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("blank_code", "");
    }

    static void prepareBlankCode(Activity activity, Runnable onReady) {
        fetchBlankCode(activity, false, onReady);
    }

    static void refreshBlankCode(Activity activity, Runnable onReady) {
        fetchBlankCode(activity, true, onReady);
    }

    // The server binds the blank code to the ticket and tells us its replacement
    // (next_support_code). Anonymous submissions never reach this method: only a
    // non-empty consumed code bumps the epoch and triggers a re-fetch.
    static void blankCodeConsumed(Context context, String consumed, String nextCode) {
        if (consumed == null || consumed.isEmpty()) return;
        boolean refetch = false;
        synchronized (SupportTickets.class) {
            blankEpoch++;
            SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            if (consumed.equals(prefs.getString("blank_code", ""))) {
                prefs.edit().remove("blank_code").apply();
            }
            if (nextCode != null && nextCode.matches(BLANK_CODE_PATTERN)) {
                prefs.edit().putString("blank_code", nextCode).apply();
            } else {
                refetch = true;
            }
        }
        if (refetch) fetchBlankCode(context.getApplicationContext(), true, null);
    }

    private static void fetchBlankCode(Context context, boolean force, Runnable onReady) {
        final long startEpoch;
        synchronized (SupportTickets.class) {
            if (onReady != null && context instanceof Activity) {
                pendingBlankCallback = onReady;
                pendingBlankHost = new java.lang.ref.WeakReference<>((Activity) context);
            }
            if (!force && !context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("blank_code", "").isEmpty()) {
                firePendingBlankCallback();
                return;
            }
            if (fetchingBlank) {
                blankFetchQueued = true;
                return;
            }
            fetchingBlank = true;
            startEpoch = blankEpoch;
        }
        final Context app = context.getApplicationContext();
        appContext = app;
        new Thread(() -> {
            String code = null;
            String issuedDeviceId = null;
            try {
                JSONObject response = request(BASE + "/api/support-code",
                        new JSONObject().put("device_id", deviceId(app)), 16384);
                code = response.optString("support_code");
                if (response.optBoolean("device_id_generated")) issuedDeviceId = response.optString("device_id");
            } catch (Exception ignored) {
                // The blank code is a convenience; submission works without it.
            }
            boolean refetch;
            synchronized (SupportTickets.class) {
                fetchingBlank = false;
                // A submission that consumed the old blank code while this request
                // was in flight makes the response stale; discard it and refetch.
                boolean stale = startEpoch != blankEpoch;
                if (!stale) {
                    SharedPreferences.Editor editor = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit();
                    if (code != null && code.matches(BLANK_CODE_PATTERN)) editor.putString("blank_code", code);
                    if (issuedDeviceId != null && issuedDeviceId.matches("[A-Za-z0-9_-]{8,80}")) editor.putString("device_id", issuedDeviceId);
                    editor.apply();
                }
                refetch = stale || blankFetchQueued;
                blankFetchQueued = false;
            }
            if (refetch) fetchBlankCode(app, true, null);
            else firePendingBlankCallback();
        }, "support-code").start();
    }

    private static void firePendingBlankCallback() {
        syncSupportCodeProfileOnceDaily();
        Runnable callback;
        Activity host;
        synchronized (SupportTickets.class) {
            callback = pendingBlankCallback;
            host = pendingBlankHost == null ? null : pendingBlankHost.get();
            pendingBlankCallback = null;
            pendingBlankHost = null;
        }
        if (callback != null && host != null && !host.isFinishing() && !host.isDestroyed()) host.runOnUiThread(callback);
    }

    /** 1.10.0：把主卡的昵称与头像登记到本机支持码（半周年 Q&A 等网页场景直接带出）。
     * 每天最多同步一次；静默失败，不影响支持码与工单流程。 */
    private static void syncSupportCodeProfileOnceDaily() {
        Context app = appContext;
        if (app == null) return;
        SharedPreferences prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        long last = prefs.getLong("sc_profile_synced_at", 0);
        if (System.currentTimeMillis() - last < 24L * 60 * 60 * 1000) return;
        prefs.edit().putLong("sc_profile_synced_at", System.currentTimeMillis()).apply();
        new Thread(() -> {
            try {
                List<MeQrProfile> profiles = new ProfileStore(app).load();
                if (profiles.isEmpty()) return;
                // 全部卡片（顺序即首页顺序，最多 8 张），Q&A 里用户自选身份
                JSONArray cards = new JSONArray();
                int limit = Math.min(profiles.size(), 8);
                for (int i = 0; i < limit; i++) {
                    MeQrProfile card = profiles.get(i);
                    JSONObject entry = new JSONObject();
                    String name = card.name == null ? "" : card.name.trim();
                    if (!name.isEmpty()) entry.put("nickname", name);
                    String avatar = supportProfileAvatarBase64(card.avatarPath);
                    if (avatar != null) entry.put("avatar", avatar);
                    cards.put(entry);
                }
                JSONObject body = new JSONObject()
                        .put("device_id", deviceId(app))
                        .put("profiles", cards);
                request(BASE + "/api/support-code/profile", body, 4 << 20);
            } catch (Exception ignored) {
                // 静默：登记失败不影响任何功能
            }
        }, "support-code-profile").start();
    }

    /** 主卡头像压到 256px JPEG 后 base64；超限或失败返回 null。 */
    private static String supportProfileAvatarBase64(String path) {
        try {
            if (path == null || path.isEmpty()) return null;
            Bitmap source = BitmapFactory.decodeFile(path);
            if (source == null) return null;
            float scale = Math.min(256f / source.getWidth(), 256f / source.getHeight());
            if (scale < 1f) {
                source = Bitmap.createScaledBitmap(source,
                        Math.max(1, Math.round(source.getWidth() * scale)),
                        Math.max(1, Math.round(source.getHeight() * scale)), true);
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            source.compress(Bitmap.CompressFormat.JPEG, 82, out);
            if (out.size() > 320 * 1024) return null;
            return android.util.Base64.encodeToString(out.toByteArray(), android.util.Base64.NO_WRAP);
        } catch (Exception ignored) {
            return null;
        }
    }

    static void postMessage(Context context, String ticketId, String text, String requestId) throws Exception {
        request(BASE + "/api/tickets/" + ticketId + "/message",
                new JSONObject().put("device_id", deviceId(context)).put("text", text).put("request_id", requestId), 16384);
    }

    static void pickAttachment(Activity activity, java.util.function.Consumer<Uri> callback) {
        attachmentCallback = callback;
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"image/*", "video/*"});
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try {
            activity.startActivityForResult(intent, PICK_ATTACHMENT);
        } catch (Exception error) {
            attachmentCallback = null;
            callback.accept(null);
        }
    }

    static boolean handleActivityResult(Activity activity, int requestCode, int resultCode, Intent data) {
        if (requestCode != PICK_ATTACHMENT) return false;
        java.util.function.Consumer<Uri> callback = attachmentCallback;
        attachmentCallback = null;
        if (callback == null) return true;
        if (resultCode != Activity.RESULT_OK || data == null || data.getData() == null) return true;
        Uri uri = data.getData();
        try {
            activity.getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (Exception ignored) {
            // Some providers don't offer persistable grants; the URI still works for this session.
        }
        callback.accept(uri);
        return true;
    }

    // Size is probed BEFORE any bytes are read so oversized videos are rejected
    // without being loaded or copied.
    private static SelectedAttachment probeAttachment(Context context, Uri uri) throws Exception {
        String name = "";
        long size = -1;
        try (Cursor cursor = context.getContentResolver().query(uri,
                new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                name = cursor.getString(0);
                if (!cursor.isNull(1)) size = cursor.getLong(1);
            }
        } catch (Exception ignored) { }
        if (size < 0) {
            try (AssetFileDescriptor descriptor = context.getContentResolver().openAssetFileDescriptor(uri, "r")) {
                if (descriptor != null) size = descriptor.getLength();
            } catch (Exception ignored) { }
        }
        if (size > MAX_ATTACHMENT_BYTES) throw new TooLarge();
        String mime = context.getContentResolver().getType(uri);
        if (mime == null) mime = "";
        if (!(mime.startsWith("image/") || mime.startsWith("video/"))) throw new IllegalStateException("unsupported_attachment");
        if (name == null || name.isEmpty()) name = mime.startsWith("video/") ? "video.mp4" : "image.jpg";
        return new SelectedAttachment(uri, name, mime, size);
    }

    private static void postMessageOrAttachment(Context context, String ticketId, String text,
                                                String requestId, SelectedAttachment attachment) throws Exception {
        if (attachment == null) {
            postMessage(context, ticketId, text, requestId);
            return;
        }
        String boundary = "Boundary-" + UUID.randomUUID();
        byte[] device = multipartField(boundary, "device_id", deviceId(context));
        byte[] message = multipartField(boundary, "text", text);
        byte[] requestField = multipartField(boundary, "request_id", requestId);
        byte[] prefix = ("--" + boundary + "\r\n" +
                "Content-Disposition: form-data; name=\"attachment\"; filename=\"" +
                attachment.name.replaceAll("[^A-Za-z0-9._-]", "_") + "\"\r\n" +
                "Content-Type: " + attachment.mime + "\r\n\r\n").getBytes(StandardCharsets.UTF_8);
        byte[] suffix = ("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8);
        long overhead = device.length + message.length + requestField.length + prefix.length + suffix.length;

        // When the provider can't report a size, measure through a temp file
        // (aborting past the cap) so the upload can still use a fixed length.
        File temporary = null;
        long size = attachment.size;
        InputStream source = null;
        try {
            if (size < 0) {
                temporary = File.createTempFile("meqr-attachment-", ".upload", context.getCacheDir());
                size = copyAttachment(context, attachment.uri, temporary);
                if (size <= 0 || size > MAX_ATTACHMENT_BYTES) throw new TooLarge();
                source = new FileInputStream(temporary);
            } else {
                source = context.getContentResolver().openInputStream(attachment.uri);
            }
            if (source == null) throw new IllegalStateException("attachment_unreadable");
            HttpURLConnection connection = (HttpURLConnection) new URL(BASE + "/api/tickets/" + ticketId + "/message").openConnection();
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(180000);
            connection.setRequestMethod("POST");
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);
            connection.setFixedLengthStreamingMode(overhead + size);
            try (OutputStream output = connection.getOutputStream(); InputStream input = source) {
                source = null;
                output.write(device);
                output.write(message);
                output.write(requestField);
                output.write(prefix);
                byte[] buffer = new byte[64 * 1024];
                int count;
                while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
                output.write(suffix);
            }
            int status = connection.getResponseCode();
            if (status < 200 || status > 299) throw new IllegalStateException("HTTP " + status);
            connection.disconnect();
        } finally {
            if (source != null) try { source.close(); } catch (Exception ignored) { }
            if (temporary != null && !temporary.delete()) temporary.deleteOnExit();
        }
    }

    private static byte[] multipartField(String boundary, String name, String value) {
        return ("--" + boundary + "\r\nContent-Disposition: form-data; name=\"" + name + "\"\r\n\r\n" + value + "\r\n")
                .getBytes(StandardCharsets.UTF_8);
    }

    private static long copyAttachment(Context context, Uri uri, File destination) throws Exception {
        long total = 0;
        try (InputStream input = context.getContentResolver().openInputStream(uri);
             OutputStream output = new FileOutputStream(destination)) {
            if (input == null) throw new IllegalStateException("attachment_unreadable");
            byte[] buffer = new byte[64 * 1024];
            int count;
            while ((count = input.read(buffer)) != -1) {
                total += count;
                if (total > MAX_ATTACHMENT_BYTES) throw new TooLarge();
                output.write(buffer, 0, count);
            }
        }
        return total;
    }

    static JSONArray fetchTickets(Context context) throws Exception {
        final long startEpoch;
        synchronized (SupportTickets.class) { startEpoch = blankEpoch; }
        JSONObject response = request(BASE + "/api/tickets/by-device/" + deviceId(context), null, 262144);
        String blank = response.optString("blank_support_code");
        if (blank.matches(BLANK_CODE_PATTERN)) {
            synchronized (SupportTickets.class) {
                if (startEpoch == blankEpoch) {
                    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("blank_code", blank).apply();
                }
            }
        }
        JSONArray tickets = response.optJSONArray("tickets");
        return tickets == null ? new JSONArray() : tickets;
    }

    static String alertText(Context context) {
        String value = alertText;
        if (value == null) {
            value = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("pending_alert", "");
            alertText = value.isEmpty() ? null : value;
        }
        return alertText;
    }

    static void clearAlert() { alertText = null; }

    static void clearAlert(Context context) {
        alertText = null;
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove("pending_alert").apply();
    }

    static void refreshAlerts(Activity activity, I18n i18n, Runnable onChange) {
        long now = System.currentTimeMillis();
        if (now - lastAlertCheck < ALERT_THROTTLE_MS) return;
        lastAlertCheck = now;
        new Thread(() -> {
            JSONArray tickets;
            try { tickets = fetchTickets(activity); } catch (Exception error) { return; }
            String alert = computeAlert(activity, i18n, tickets);
            String previous = alertText;
            alertText = alert;
            if (!Objects.equals(previous, alert) && onChange != null) activity.runOnUiThread(onChange);
        }, "ticket-alerts").start();
    }

    // Progress is driven by the team only: status, needs_info and admin_note.
    // The user's own supplementary messages never raise the banner.
    private static String alertState(JSONObject ticket) {
        return ticket.optString("status") + "|" + ticket.optBoolean("needs_info") + "|" + ticket.optString("admin_note");
    }

    // Snapshots written before the admin-note-only format carried user_messages in
    // a fourth segment; strip it so upgrading users don't get a spurious banner.
    static String normalizeAlertState(String state) {
        if (state == null) return null;
        int first = state.indexOf('|');
        int second = first < 0 ? -1 : state.indexOf('|', first + 1);
        int third = second < 0 ? -1 : state.indexOf('|', second + 1);
        if (third < 0) return state;
        if (state.endsWith("]") || state.endsWith("null")) return state.substring(0, third);
        return state;
    }

    private static String computeAlert(Context context, I18n i18n, JSONArray tickets) {
        try {
            SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            JSONObject old;
            try { old = new JSONObject(prefs.getString("snapshot", "{}")); }
            catch (Exception invalid) { old = new JSONObject(); }
            JSONObject next = new JSONObject();
            int needsInfo = 0, changed = 0;
            for (int i = 0; i < tickets.length(); i++) {
                JSONObject ticket = tickets.optJSONObject(i);
                if (ticket == null) continue;
                String id = ticket.optString("id");
                if (id.isEmpty()) continue;
                boolean needs = ticket.optBoolean("needs_info");
                String state = alertState(ticket);
                next.put(id, state);
                String prev = normalizeAlertState(old.optString(id, null));
                boolean previouslyNeeded = false;
                if (prev != null) {
                    String[] parts = prev.split("\\|", 3);
                    previouslyNeeded = parts.length > 1 && "true".equals(parts[1]);
                }
                if (needs && !previouslyNeeded) needsInfo++;
                else if (prev != null && !prev.equals(state)) changed++;
            }
            String pending = prefs.getString("pending_alert", "");
            if (needsInfo > 0) pending = i18n.tf("ticketNeedsInfoBanner", needsInfo);
            else if (changed > 0) pending = i18n.tf("ticketUpdatedBanner", changed);
            prefs.edit().putString("snapshot", next.toString()).putString("pending_alert", pending).apply();
            return pending.isEmpty() ? null : pending;
        } catch (Exception ignored) { }
        return null;
    }

    static void show(Activity activity, I18n i18n) {
        clearAlert(activity);
        int padding = Math.round(16 * activity.getResources().getDisplayMetrics().density);
        LinearLayout content = new LinearLayout(activity);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(padding, padding / 2, padding, padding / 2);

        android.widget.Button submitTicket = Ui.button(activity, i18n.t("ticketSubmit"));
        submitTicket.setTextColor(Color.WHITE);
        submitTicket.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        submitTicket.setBackground(Ui.tealButton(Math.max(1, padding / 2)));
        LinearLayout.LayoutParams submitParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(padding * 2, Math.round(48 * activity.getResources().getDisplayMetrics().density)));
        submitParams.setMargins(0, 0, 0, padding / 2);
        content.addView(submitTicket, submitParams);

        TextView codeLabel = Ui.text(activity, i18n.t("ticketBlankCode"), Ui.MUTED, 12);
        content.addView(codeLabel);
        LinearLayout codeRow = new LinearLayout(activity);
        codeRow.setOrientation(LinearLayout.HORIZONTAL);
        codeRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView code = Ui.boldText(activity, "", Ui.TEAL_DEEP, 20);
        code.setTypeface(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD);
        code.setTextIsSelectable(true);
        code.setPadding(0, padding / 4, 0, 0);
        codeRow.addView(code, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        android.widget.Button copy = Ui.button(activity, i18n.t("copy"));
        codeRow.addView(copy, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        content.addView(codeRow);
        TextView codeHint = Ui.text(activity, i18n.t("ticketBlankCodeHint"), Ui.MUTED, 12);
        codeHint.setPadding(0, padding / 4, 0, padding / 2);
        content.addView(codeHint);

        LinearLayout rows = new LinearLayout(activity);
        rows.setOrientation(LinearLayout.VERTICAL);
        content.addView(rows);

        ScrollView scroll = new ScrollView(activity);
        scroll.addView(content);
        AlertDialog dialog = new AlertDialog.Builder(Ui.dialogContext(activity))
                .setTitle(i18n.t("myTickets"))
                .setView(scroll)
                .setPositiveButton(i18n.t("done"), null)
                .setNeutralButton(i18n.t("ticketRefresh"), null)
                .create();
        final boolean[] dismissed = {false};
        dialog.setOnDismissListener(d -> dismissed[0] = true);

        Runnable updateCode = () -> {
            if (activity.isFinishing() || activity.isDestroyed() || dismissed[0]) return;
            String value = cachedBlankCode(activity);
            code.setText(value.isEmpty() ? i18n.t("ticketsLoading") : value);
            copy.setEnabled(!value.isEmpty());
        };
        copy.setOnClickListener(v -> {
            String value = cachedBlankCode(activity);
            if (value.isEmpty()) return;
            android.content.ClipboardManager clipboard =
                    (android.content.ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
            if (clipboard != null) {
                clipboard.setPrimaryClip(android.content.ClipData.newPlainText(i18n.t("supportCode"), value));
            }
            Toast.makeText(activity, i18n.t("copied"), Toast.LENGTH_SHORT).show();
        });

        Runnable refresh = new Runnable() {
            @Override public void run() {
                if (activity.isFinishing() || activity.isDestroyed() || dismissed[0]) return;
                rows.removeAllViews();
                TextView loading = Ui.text(activity, i18n.t("ticketsLoading"), Ui.MUTED, 14);
                loading.setGravity(Gravity.CENTER);
                loading.setPadding(0, padding, 0, padding);
                rows.addView(loading);
                new Thread(() -> {
                    JSONArray tickets = null;
                    try { tickets = fetchTickets(activity); } catch (Exception ignored) { }
                    JSONArray result = tickets;
                    AppLog.event(activity, "ticket_list_refresh", result == null ? "failed" : "ok");
                    activity.runOnUiThread(() -> {
                        if (activity.isFinishing() || activity.isDestroyed() || dismissed[0] || !dialog.isShowing()) return;
                        rows.removeAllViews();
                        updateCode.run();
                        if (result == null) {
                            TextView failure = Ui.text(activity, i18n.t("ticketsLoadFailed"), Ui.TEAL, 14);
                            failure.setGravity(Gravity.CENTER);
                            failure.setPadding(0, padding, 0, padding);
                            failure.setOnClickListener(v -> run());
                            rows.addView(failure);
                            return;
                        }
                        if (result.length() == 0) {
                            TextView empty = Ui.text(activity, i18n.t("ticketsEmpty"), Ui.MUTED, 14);
                            empty.setGravity(Gravity.CENTER);
                            empty.setPadding(0, padding, 0, padding);
                            rows.addView(empty);
                            return;
                        }
                        for (int i = 0; i < result.length(); i++) {
                            JSONObject ticket = result.optJSONObject(i);
                            if (ticket == null) continue;
                            rows.addView(ticketRow(activity, i18n, ticket));
                        }
                    });
                }, "tickets-refresh").start();
            }
        };

        submitTicket.setOnClickListener(v -> showSubmitForm(activity, i18n, () -> {
            updateCode.run();
            refresh.run();
        }));

        dialog.show();
        android.widget.Button refreshButton = dialog.getButton(AlertDialog.BUTTON_NEUTRAL);
        if (refreshButton != null) refreshButton.setOnClickListener(v -> refresh.run());
        updateCode.run();
        refreshBlankCode(activity, updateCode);
        refresh.run();
    }

    private static void showSubmitForm(Activity activity, I18n i18n, Runnable onSubmitted) {
        int padding = Math.round(20 * activity.getResources().getDisplayMetrics().density);
        LinearLayout content = new LinearLayout(activity);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(padding, padding / 2, padding, padding / 2);

        EditText title = Ui.field(activity, i18n.t("ticketFormTitle"), "", false);
        title.setFilters(new InputFilter[]{new InputFilter.LengthFilter(80)});
        content.addView(title);

        EditText description = Ui.field(activity, i18n.t("ticketFormDescription"), "", true);
        description.setMinLines(4);
        description.setFilters(new InputFilter[]{new InputFilter.LengthFilter(5000)});
        content.addView(description);

        EditText contact = Ui.field(activity, i18n.t("ticketFormContact"), "", false);
        contact.setFilters(new InputFilter[]{new InputFilter.LengthFilter(120)});
        content.addView(contact);

        TextView evidenceLabel = Ui.boldText(activity, i18n.t("ticketFormEvidence"), Ui.TEXT, 14);
        evidenceLabel.setPadding(0, padding / 2, 0, padding / 4);
        content.addView(evidenceLabel);

        LinearLayout evidenceRows = new LinearLayout(activity);
        evidenceRows.setOrientation(LinearLayout.VERTICAL);
        content.addView(evidenceRows);

        List<SelectedAttachment> evidence = new ArrayList<>();
        android.widget.Button addEvidence = Ui.button(activity, i18n.t("ticketFormAddEvidence"));
        content.addView(addEvidence, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // beta 构建：按公测约定自动附带日志与支持码；稳定版：用户手动选择
        final android.widget.CheckBox[] attachLog = {null};
        final android.widget.CheckBox[] attachCode = {null};
        if (!BuildConfig.BETA_BUILD) {
            attachLog[0] = new android.widget.CheckBox(activity);
            attachLog[0].setText(i18n.t("ticketAttachLog"));
            attachLog[0].setTextColor(Ui.TEXT);
            attachLog[0].setTextSize(14);
            content.addView(attachLog[0]);
            attachCode[0] = new android.widget.CheckBox(activity);
            attachCode[0].setText(i18n.t("ticketAttachCode"));
            attachCode[0].setTextColor(Ui.TEXT);
            attachCode[0].setTextSize(14);
            content.addView(attachCode[0]);
            TextView attachFooter = Ui.text(activity, i18n.t("ticketAttachFooter"), Ui.MUTED, 12);
            attachFooter.setPadding(0, padding / 4, 0, padding / 2);
            content.addView(attachFooter);
        }

        TextView hint = Ui.text(activity, i18n.t("ticketFormLogHint"), Ui.MUTED, 12);
        hint.setPadding(0, padding / 2, 0, padding / 2);
        if (BuildConfig.BETA_BUILD) content.addView(hint);

        TextView error = Ui.text(activity, "", Color.rgb(179, 38, 30), 13);
        content.addView(error);

        ProgressBar progress = new ProgressBar(activity);
        progress.setVisibility(View.GONE);
        content.addView(progress);

        ScrollView scroll = new ScrollView(activity);
        scroll.addView(content);
        AlertDialog dialog = new AlertDialog.Builder(Ui.dialogContext(activity))
                .setTitle(i18n.t("ticketSubmit"))
                .setView(scroll)
                .setNegativeButton(i18n.t("cancel"), null)
                .setPositiveButton(i18n.t("ticketSubmit"), null)
                .create();
        dialog.setCanceledOnTouchOutside(false);
        MainActivity.handleDialogBack(dialog, () -> {
            android.widget.Button cancel = dialog.getButton(AlertDialog.BUTTON_NEGATIVE);
            if (cancel != null && cancel.isEnabled()) cancel.performClick();
        });

        Runnable[] renderEvidence = new Runnable[1];
        renderEvidence[0] = () -> {
            evidenceRows.removeAllViews();
            for (int index = 0; index < evidence.size(); index++) {
                final int removeIndex = index;
                SelectedAttachment item = evidence.get(index);
                LinearLayout row = new LinearLayout(activity);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                TextView label = Ui.text(activity, attachmentLine(item.name, item.mime, item.size), Ui.TEXT, 13);
                row.addView(label, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
                android.widget.Button remove = Ui.button(activity, "×");
                remove.setContentDescription(i18n.t("removeImage"));
                remove.setOnClickListener(v -> {
                    evidence.remove(removeIndex);
                    renderEvidence[0].run();
                });
                row.addView(remove, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                evidenceRows.addView(row);
            }
            addEvidence.setEnabled(evidence.size() < MAX_EVIDENCE);
        };
        renderEvidence[0].run();

        addEvidence.setOnClickListener(v -> {
            if (evidence.size() >= MAX_EVIDENCE) {
                Toast.makeText(activity, i18n.t("ticketFormEvidenceLimit"), Toast.LENGTH_SHORT).show();
                return;
            }
            pickAttachment(activity, uri -> {
                if (activity.isFinishing() || activity.isDestroyed() || !dialog.isShowing()) return;
                if (uri == null) {
                    Toast.makeText(activity, i18n.t("ticketAttachmentFailed"), Toast.LENGTH_LONG).show();
                    return;
                }
                try {
                    SelectedAttachment probed = probeAttachment(activity, uri);
                    if (evidence.size() >= MAX_EVIDENCE) {
                        Toast.makeText(activity, i18n.t("ticketFormEvidenceLimit"), Toast.LENGTH_SHORT).show();
                        return;
                    }
                    evidence.add(probed);
                    renderEvidence[0].run();
                } catch (TooLarge tooLarge) {
                    Toast.makeText(activity, i18n.t("ticketAttachmentTooLarge"), Toast.LENGTH_LONG).show();
                } catch (Exception failure) {
                    Toast.makeText(activity, i18n.t("ticketAttachmentFailed"), Toast.LENGTH_LONG).show();
                }
            });
        });

        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String titleText = title.getText().toString().trim();
            String descriptionText = description.getText().toString().trim();
            String contactText = contact.getText().toString().trim();
            if (titleText.isEmpty()) {
                title.setError(i18n.t("ticketFormTitleRequired"));
                return;
            }
            if (descriptionText.isEmpty()) {
                description.setError(i18n.t("ticketFormDescriptionRequired"));
                return;
            }
            String sentCode = cachedBlankCode(activity);
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setEnabled(false);
            title.setEnabled(false);
            description.setEnabled(false);
            contact.setEnabled(false);
            addEvidence.setEnabled(false);
            progress.setVisibility(View.VISIBLE);
            error.setText("");

            new Thread(() -> {
                JSONObject receipt = null;
                String failure = null;
                try {
                    boolean includeLog = BuildConfig.BETA_BUILD || (attachLog[0] != null && attachLog[0].isChecked());
                    boolean includeCode = BuildConfig.BETA_BUILD || (attachCode[0] != null && attachCode[0].isChecked());
                    receipt = submitTicket(activity, titleText, descriptionText, contactText, evidence,
                            includeLog, includeCode);
                } catch (Exception exception) {
                    failure = exception instanceof SubmitRateLimited
                            ? i18n.t("ticketFormRateLimited") : i18n.t("ticketFormFailed");
                }
                JSONObject finalReceipt = receipt;
                String finalFailure = failure;
                activity.runOnUiThread(() -> {
                    if (activity.isFinishing() || activity.isDestroyed() || !dialog.isShowing()) return;
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                    dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setEnabled(true);
                    title.setEnabled(true);
                    description.setEnabled(true);
                    contact.setEnabled(true);
                    addEvidence.setEnabled(evidence.size() < MAX_EVIDENCE);
                    progress.setVisibility(View.GONE);
                    if (finalFailure != null) {
                        AppLog.event(activity, "ticket_submit", "failed");
                        error.setText(finalFailure);
                        return;
                    }
                    AppLog.event(activity, "ticket_submit", "ok");
                    String ticketId = finalReceipt.optString("ticket", finalReceipt.optString("ticket_id"));
                    String code = finalReceipt.optString("support_code");
                    String next = finalReceipt.optString("next_support_code");
                    String shownCode = code.isEmpty() ? sentCode : code;
                    blankCodeConsumed(activity, shownCode, next);
                    dialog.dismiss();
                    if (onSubmitted != null) onSubmitted.run();
                    new AlertDialog.Builder(Ui.dialogContext(activity))
                            .setTitle(i18n.t("ticketFormSubmitted"))
                            .setMessage(i18n.tf("ticketFormSubmittedBody", ticketId, shownCode))
                            .setPositiveButton(i18n.t("done"), null)
                            .show();
                });
            }, "ticket-submit").start();
        }));
        dialog.show();
    }

    private static final class UploadPart {
        final String field;
        final String name;
        final String mime;
        final Uri uri;
        final File file;
        final long size;

        UploadPart(String field, String name, String mime, Uri uri, File file, long size) {
            this.field = field;
            this.name = name;
            this.mime = mime;
            this.uri = uri;
            this.file = file;
            this.size = size;
        }
    }

    private static JSONObject submitTicket(Context context, String title, String description,
                                           String contact, List<SelectedAttachment> evidence,
                                           boolean includeLog, boolean includeCode) throws Exception {
        String boundary = "Boundary-" + UUID.randomUUID();
        List<byte[]> fields = new ArrayList<>();
        fields.add(multipartField(boundary, "device_id", deviceId(context)));
        String code = includeCode ? cachedBlankCode(context) : "";
        if (!code.isEmpty()) fields.add(multipartField(boundary, "support_code", code));
        fields.add(multipartField(boundary, "title", title));
        fields.add(multipartField(boundary, "description", description));
        if (!contact.isEmpty()) fields.add(multipartField(boundary, "contact", contact));
        fields.add(multipartField(boundary, "app_version", appVersion(context)));
        fields.add(multipartField(boundary, "platform", "android"));

        List<UploadPart> parts = new ArrayList<>();
        List<File> temporaries = new ArrayList<>();
        HttpURLConnection connection = null;
        try {
            for (SelectedAttachment attachment : evidence) {
                long size = attachment.size;
                File temporary = null;
                if (size < 0) {
                    temporary = File.createTempFile("meqr-evidence-", ".upload", context.getCacheDir());
                    size = copyAttachment(context, attachment.uri, temporary);
                    if (size <= 0 || size > MAX_ATTACHMENT_BYTES) throw new TooLarge();
                    temporaries.add(temporary);
                } else if (size <= 0 || size > MAX_ATTACHMENT_BYTES) {
                    throw new TooLarge();
                }
                parts.add(new UploadPart("evidence", attachment.name, attachment.mime,
                        temporary == null ? attachment.uri : null, temporary, size));
            }
            File logSnapshot = includeLog ? AppLog.snapshot(context) : null;
            if (logSnapshot != null) {
                long logSize = logSnapshot.length();
                if (logSize > MAX_LOG_BYTES) throw new IllegalStateException("log_too_large");
                temporaries.add(logSnapshot);
                parts.add(new UploadPart("log", "meqr-log.txt", "text/plain",
                        null, logSnapshot, logSize));
            }

            byte[] ending = ("--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8);
            long overhead = ending.length;
            for (byte[] field : fields) overhead += field.length;
            for (UploadPart part : parts) {
                overhead += multipartFileHeader(boundary, part).length + part.size + 2;
            }

            connection = (HttpURLConnection) new URL(BASE + "/api/tickets").openConnection();
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(180000);
            connection.setRequestMethod("POST");
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);
            connection.setFixedLengthStreamingMode(overhead);
            try (OutputStream output = connection.getOutputStream()) {
                for (byte[] field : fields) output.write(field);
                for (UploadPart part : parts) {
                    output.write(multipartFileHeader(boundary, part));
                    try (InputStream input = openUpload(context, part)) {
                        byte[] buffer = new byte[64 * 1024];
                        int count;
                        while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
                    }
                    output.write('\r');
                    output.write('\n');
                }
                output.write(ending);
            }
            int status = connection.getResponseCode();
            if (status == 429) throw new SubmitRateLimited();
            if (status < 200 || status > 299) throw new IllegalStateException("HTTP " + status);
            try (InputStream input = connection.getInputStream();
                 ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[1024];
                int count;
                while ((count = input.read(buffer)) != -1) {
                    if (output.size() + count > 16384) throw new IllegalStateException("Response too large");
                    output.write(buffer, 0, count);
                }
                return new JSONObject(output.toString("UTF-8"));
            }
        } finally {
            if (connection != null) connection.disconnect();
            for (File temporary : temporaries) {
                if (temporary != null && !temporary.delete()) temporary.deleteOnExit();
            }
        }
    }

    private static byte[] multipartFileHeader(String boundary, UploadPart part) {
        String name = part.name == null ? "file" : part.name.replaceAll("[^A-Za-z0-9._-]", "_");
        return ("--" + boundary + "\r\n" +
                "Content-Disposition: form-data; name=\"" + part.field + "\"; filename=\"" + name + "\"\r\n" +
                "Content-Type: " + part.mime + "\r\n\r\n").getBytes(StandardCharsets.UTF_8);
    }

    private static InputStream openUpload(Context context, UploadPart part) throws Exception {
        if (part.file != null) return new FileInputStream(part.file);
        InputStream input = context.getContentResolver().openInputStream(part.uri);
        if (input == null) throw new IllegalStateException("attachment_unreadable");
        return input;
    }

    private static String appVersion(Context context) {
        try {
            String version = context.getPackageManager().getPackageInfo(context.getPackageName(), 0).versionName;
            return version == null ? "" : version;
        } catch (Exception ignored) {
            return "";
        }
    }

    private static View ticketRow(Activity activity, I18n i18n, JSONObject ticket) {
        int padding = Math.round(12 * activity.getResources().getDisplayMetrics().density);
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(padding, padding, padding, padding);
        row.setBackground(Ui.rounded(Ui.SURFACE_2, padding, Ui.BORDER, Math.max(1, padding / 12)));

        LinearLayout heading = new LinearLayout(activity);
        heading.setOrientation(LinearLayout.HORIZONTAL);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        String title = ticket.optString("title");
        TextView name = Ui.boldText(activity, title.isEmpty() ? ticket.optString("id") : title, Ui.TEXT, 15);
        name.setMaxLines(2);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        heading.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        if (ticket.optBoolean("needs_info")) {
            TextView badge = Ui.boldText(activity, i18n.t("ticketNeedsInfo"), Color.WHITE, 11);
            badge.setBackground(Ui.rounded(Color.rgb(179, 38, 30), padding / 2));
            badge.setPadding(padding / 2, padding / 6, padding / 2, padding / 6);
            heading.addView(badge);
        }
        row.addView(heading);

        String code = ticket.optString("support_code");
        TextView meta = Ui.text(activity, statusText(i18n, ticket.optString("status"))
                + (code.isEmpty() ? "" : " · " + code), Ui.MUTED, 12);
        meta.setPadding(0, padding / 4, 0, 0);
        row.addView(meta);
        TextView time = Ui.text(activity, formatTime(ticket.optString("created_at")), Ui.DIM, 11);
        time.setPadding(0, padding / 6, 0, 0);
        row.addView(time);

        row.setOnClickListener(v -> showDetail(activity, i18n, ticket));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, 0, 0, padding / 2);
        row.setLayoutParams(params);
        return row;
    }

    private static String draftTextKey(String ticketId) { return "msg_text_" + ticketId; }
    private static String draftFingerprintKey(String ticketId) { return "msg_fp_" + ticketId; }
    private static String draftRequestKey(String ticketId) { return "msg_req_" + ticketId; }
    private static String draftAttachmentKey(String ticketId) { return "msg_att_" + ticketId; }

    // Same unsent draft → same request_id, so a retry after a lost receipt stays
    // idempotent on the server. Any content change mints a fresh one.
    static String draftFingerprint(String text, String name, long size, String mime) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest((text + "\n" + name + "|" + size + "|" + mime).getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : hash) hex.append(String.format("%02x", b));
            return hex.toString();
        } catch (Exception error) {
            return text + "\n" + name + "|" + size + "|" + mime;
        }
    }

    private static void showDetail(Activity activity, I18n i18n, JSONObject ticket) {
        int padding = Math.round(18 * activity.getResources().getDisplayMetrics().density);
        String ticketId = ticket.optString("id");
        SharedPreferences prefs = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        JSONObject[] current = {ticket};

        LinearLayout page = new LinearLayout(activity);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(padding, padding / 2, padding, padding / 2);
        LinearLayout detail = new LinearLayout(activity);
        detail.setOrientation(LinearLayout.VERTICAL);
        page.addView(detail);

        EditText followUp = new EditText(activity);
        followUp.setHint(i18n.t("ticketAddInfoPlaceholder"));
        followUp.setTextColor(Ui.TEXT);
        followUp.setHintTextColor(Ui.DIM);
        followUp.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        followUp.setFilters(new InputFilter[]{new InputFilter.LengthFilter(2000)});
        followUp.setMinLines(3);
        followUp.setText(prefs.getString(draftTextKey(ticketId), ""));
        page.addView(followUp);

        SelectedAttachment[] selected = {null};
        LinearLayout attachmentRow = new LinearLayout(activity);
        attachmentRow.setOrientation(LinearLayout.HORIZONTAL);
        attachmentRow.setGravity(Gravity.CENTER_VERTICAL);
        attachmentRow.setVisibility(View.GONE);
        TextView attachmentLabel = Ui.text(activity, "", Ui.TEXT, 13);
        attachmentRow.addView(attachmentLabel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        android.widget.Button removeAttachment = Ui.button(activity, "×");
        removeAttachment.setContentDescription(i18n.t("removeImage"));
        attachmentRow.addView(removeAttachment, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        page.addView(attachmentRow);
        removeAttachment.setOnClickListener(v -> {
            selected[0] = null;
            attachmentRow.setVisibility(View.GONE);
        });

        String draftAttachment = prefs.getString(draftAttachmentKey(ticketId), "");
        if (!draftAttachment.isEmpty()) {
            try {
                JSONObject saved = new JSONObject(draftAttachment);
                Uri uri = Uri.parse(saved.getString("uri"));
                SelectedAttachment restored = probeAttachment(activity, uri);
                if (restored.name.equals(saved.optString("name")) && restored.size == saved.optLong("size")) {
                    selected[0] = restored;
                    attachmentLabel.setText(attachmentLine(restored.name, restored.mime, restored.size));
                    attachmentRow.setVisibility(View.VISIBLE);
                }
            } catch (Exception ignored) {
                // The picked file is gone or no longer readable; drop only the attachment.
            }
        }

        LinearLayout actions = new LinearLayout(activity);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        android.widget.Button attach = Ui.button(activity, i18n.t("ticketAddFile"));
        actions.addView(attach, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        android.widget.Button send = Ui.button(activity, i18n.t("ticketSend"));
        LinearLayout.LayoutParams sendParams = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        sendParams.setMargins(padding / 2, 0, 0, 0);
        actions.addView(send, sendParams);
        page.addView(actions);

        attach.setOnClickListener(v -> pickAttachment(activity, uri -> {
            if (activity.isFinishing() || activity.isDestroyed()) return;
            if (uri == null) {
                Toast.makeText(activity, i18n.t("ticketAttachmentFailed"), Toast.LENGTH_LONG).show();
                return;
            }
            try {
                SelectedAttachment probed = probeAttachment(activity, uri);
                selected[0] = probed;
                attachmentLabel.setText(attachmentLine(probed.name, probed.mime, probed.size));
                attachmentRow.setVisibility(View.VISIBLE);
            } catch (TooLarge tooLarge) {
                Toast.makeText(activity, i18n.t("ticketAttachmentTooLarge"), Toast.LENGTH_LONG).show();
            } catch (Exception error) {
                Toast.makeText(activity, i18n.t("ticketAttachmentFailed"), Toast.LENGTH_LONG).show();
            }
        }));

        Runnable rebuild = () -> renderDetail(detail, activity, i18n, current[0], padding);
        rebuild.run();

        ScrollView scroll = new ScrollView(activity);
        scroll.addView(page);
        AlertDialog dialog = new AlertDialog.Builder(Ui.dialogContext(activity))
                .setTitle(i18n.t("myTickets"))
                .setView(scroll)
                .setPositiveButton(i18n.t("done"), null)
                .create();

        send.setOnClickListener(v -> {
            String text = followUp.getText().toString().trim();
            SelectedAttachment attachment = selected[0];
            if (text.isEmpty() && attachment == null) return;
            String fingerprint = draftFingerprint(text,
                    attachment == null ? "" : attachment.name,
                    attachment == null ? -1 : attachment.size,
                    attachment == null ? "" : attachment.mime);
            String requestId = fingerprint.equals(prefs.getString(draftFingerprintKey(ticketId), ""))
                    ? prefs.getString(draftRequestKey(ticketId), "")
                    : "";
            if (requestId.isEmpty()) requestId = UUID.randomUUID().toString();
            SharedPreferences.Editor draft = prefs.edit()
                    .putString(draftTextKey(ticketId), followUp.getText().toString())
                    .putString(draftFingerprintKey(ticketId), fingerprint)
                    .putString(draftRequestKey(ticketId), requestId);
            if (attachment != null) {
                try {
                    draft.putString(draftAttachmentKey(ticketId), new JSONObject()
                            .put("uri", attachment.uri.toString())
                            .put("name", attachment.name)
                            .put("mime", attachment.mime)
                            .put("size", attachment.size).toString());
                } catch (Exception ignored) { }
            } else {
                draft.remove(draftAttachmentKey(ticketId));
            }
            draft.apply();
            send.setEnabled(false);
            attach.setEnabled(false);
            String finalRequestId = requestId;
            new Thread(() -> {
                String failure = null;
                try {
                    postMessageOrAttachment(activity, ticketId, text, finalRequestId, attachment);
                    JSONObject fresh = null;
                    try {
                        JSONArray tickets = fetchTickets(activity);
                        for (int i = 0; i < tickets.length(); i++) {
                            JSONObject candidate = tickets.optJSONObject(i);
                            if (candidate != null && ticketId.equals(candidate.optString("id"))) { fresh = candidate; break; }
                        }
                    } catch (Exception ignored) { }
                    if (fresh != null) current[0] = fresh;
                    else optimisticAppend(current[0], text, attachment);
                    prefs.edit().remove(draftTextKey(ticketId)).remove(draftFingerprintKey(ticketId))
                            .remove(draftRequestKey(ticketId)).remove(draftAttachmentKey(ticketId)).apply();
                } catch (Exception error) {
                    failure = error.getMessage();
                }
                String result = failure;
                activity.runOnUiThread(() -> {
                    if (activity.isFinishing() || activity.isDestroyed() || !dialog.isShowing()) return;
                    send.setEnabled(true);
                    attach.setEnabled(true);
                    if (result != null) {
                        Toast.makeText(activity, i18n.t("ticketSendFailed"), Toast.LENGTH_LONG).show();
                        return;
                    }
                    followUp.setText("");
                    selected[0] = null;
                    attachmentRow.setVisibility(View.GONE);
                    rebuild.run();
                    Toast.makeText(activity, i18n.t("ticketSent"), Toast.LENGTH_SHORT).show();
                });
            }, "ticket-message").start();
        });

        dialog.show();
    }

    private static void optimisticAppend(JSONObject ticket, String text, SelectedAttachment attachment) {
        try {
            JSONArray messages = ticket.optJSONArray("user_messages");
            if (messages == null) {
                messages = new JSONArray();
                ticket.put("user_messages", messages);
            }
            JSONObject message = new JSONObject()
                    .put("text", text)
                    .put("at", java.time.OffsetDateTime.now(java.time.ZoneOffset.UTC)
                            .format(java.time.format.DateTimeFormatter.ISO_OFFSET_DATE_TIME));
            if (attachment != null) {
                message.put("attachments", new JSONArray().put(new JSONObject()
                        .put("name", attachment.name).put("mime_type", attachment.mime).put("byte_size", attachment.size)));
            }
            messages.put(message);
        } catch (Exception ignored) { }
    }

    private static void renderDetail(LinearLayout content, Activity activity, I18n i18n, JSONObject ticket, int padding) {
        content.removeAllViews();
        if (ticket.optBoolean("needs_info")) {
            TextView warning = Ui.boldText(activity, i18n.t("ticketNeedsInfo"), Color.WHITE, 13);
            warning.setBackground(Ui.rounded(Color.rgb(179, 38, 30), padding / 2));
            warning.setPadding(padding / 2, padding / 3, padding / 2, padding / 3);
            content.addView(warning);
            TextView hint = Ui.text(activity, i18n.t("ticketNeedsInfoHint"), Ui.MUTED, 12);
            hint.setPadding(0, padding / 4, 0, padding / 2);
            content.addView(hint);
        }

        String title = ticket.optString("title");
        content.addView(Ui.boldText(activity, title.isEmpty() ? i18n.t("myTickets") : title, Ui.TEXT, 18));
        TextView status = Ui.text(activity, statusText(i18n, ticket.optString("status")), Ui.TEAL_DEEP, 13);
        status.setPadding(0, padding / 4, 0, padding / 2);
        content.addView(status);

        addMetaLine(content, activity, i18n.tf("ticketIdLabel", ticket.optString("id")));
        String code = ticket.optString("support_code");
        if (!code.isEmpty()) addMetaLine(content, activity, i18n.tf("supportCodeIs", code));
        String created = ticket.optString("created_at");
        if (!created.isEmpty()) addMetaLine(content, activity, i18n.tf("ticketSubmittedAt", formatTime(created)));
        String updated = ticket.optString("updated_at");
        if (!updated.isEmpty()) addMetaLine(content, activity, i18n.tf("ticketUpdatedAt", formatTime(updated)));

        TextView replyLabel = Ui.boldText(activity, i18n.t("ticketReply"), Ui.TEXT, 14);
        replyLabel.setPadding(0, padding / 2, 0, padding / 6);
        content.addView(replyLabel);
        String note = ticket.optString("admin_note");
        TextView reply = Ui.text(activity, note.trim().isEmpty() ? i18n.t("ticketNoReply") : note, Ui.TEXT, 14);
        reply.setTextIsSelectable(true);
        content.addView(reply);

        JSONArray messages = ticket.optJSONArray("user_messages");
        if (messages != null && messages.length() > 0) {
            TextView historyLabel = Ui.boldText(activity, i18n.t("ticketMyMessages"), Ui.TEXT, 14);
            historyLabel.setPadding(0, padding / 2, 0, padding / 6);
            content.addView(historyLabel);
            for (int index = 0; index < messages.length(); index++) {
                JSONObject message = messages.optJSONObject(index);
                if (message == null) continue;
                String text = message.optString("text");
                if (!text.isEmpty()) {
                    TextView history = Ui.text(activity, text, Ui.TEXT, 14);
                    history.setTextIsSelectable(true);
                    content.addView(history);
                }
                for (String line : attachmentLines(message)) {
                    content.addView(Ui.text(activity, line, Ui.MUTED, 13));
                }
                String when = formatTime(message.optString("at"));
                if (!when.isEmpty()) {
                    TextView stamp = Ui.text(activity, when, Ui.DIM, 11);
                    stamp.setPadding(0, padding / 8, 0, padding / 4);
                    content.addView(stamp);
                }
            }
        }
    }

    // The server returns both an attachments array (mime_type/byte_size) and a
    // single attachment field (mime/size); accept either.
    static List<String> attachmentLines(JSONObject message) {
        List<String> lines = new ArrayList<>();
        JSONArray attachments = message.optJSONArray("attachments");
        if (attachments != null) {
            for (int i = 0; i < attachments.length(); i++) {
                JSONObject attachment = attachments.optJSONObject(i);
                if (attachment != null) lines.add(describeAttachment(attachment));
            }
        }
        if (lines.isEmpty()) {
            JSONObject single = message.optJSONObject("attachment");
            if (single != null) lines.add(describeAttachment(single));
        }
        return lines;
    }

    private static String describeAttachment(JSONObject attachment) {
        String mime = attachment.optString("mime_type");
        if (mime.isEmpty()) mime = attachment.optString("mime");
        long size = attachment.optLong("byte_size", -1);
        if (size < 0) size = attachment.optLong("size", -1);
        return attachmentLine(attachment.optString("name"), mime, size);
    }

    private static String attachmentLine(String name, String mime, long size) {
        String icon = mime != null && mime.startsWith("video/") ? "🎬 " : "🖼 ";
        return icon + (name == null || name.isEmpty() ? "attachment" : name) + (size >= 0 ? " · " + formatSize(size) : "");
    }

    static String formatSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format(java.util.Locale.US, "%.1f KB", bytes / 1024f);
        return String.format(java.util.Locale.US, "%.1f MB", bytes / (1024f * 1024f));
    }

    private static void addMetaLine(LinearLayout content, Activity activity, String text) {
        TextView line = Ui.text(activity, text, Ui.MUTED, 12);
        line.setTextIsSelectable(true);
        line.setPadding(0, Math.round(3 * activity.getResources().getDisplayMetrics().density), 0, 0);
        content.addView(line);
    }

    private static String statusText(I18n i18n, String status) {
        switch (status) {
            case "open": return i18n.t("ticketStatusOpen");
            case "processing": return i18n.t("ticketStatusProcessing");
            case "resolved": return i18n.t("ticketStatusResolved");
            case "closed": return i18n.t("ticketStatusClosed");
            default: return status;
        }
    }

    private static String formatTime(String iso) {
        try {
            java.time.OffsetDateTime parsed = java.time.OffsetDateTime.parse(iso);
            return java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
                    .format(parsed.atZoneSameInstant(java.time.ZoneId.systemDefault()));
        } catch (Exception error) {
            return "";
        }
    }

    private static JSONObject request(String url, JSONObject payload, int limit) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(20000);
        connection.setInstanceFollowRedirects(false);
        connection.setUseCaches(false);
        try {
            if (payload != null) {
                connection.setRequestMethod("POST");
                connection.setDoOutput(true);
                connection.setRequestProperty("Content-Type", "application/json");
                byte[] body = payload.toString().getBytes(StandardCharsets.UTF_8);
                connection.setFixedLengthStreamingMode(body.length);
                try (java.io.OutputStream output = connection.getOutputStream()) { output.write(body); }
            }
            int status = connection.getResponseCode();
            if (status < 200 || status > 299) throw new IllegalStateException("HTTP " + status);
            try (InputStream input = connection.getInputStream(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[1024];
                int count;
                while ((count = input.read(buffer)) != -1) {
                    if (output.size() + count > limit) throw new IllegalStateException("Response too large");
                    output.write(buffer, 0, count);
                }
                return new JSONObject(output.toString("UTF-8"));
            }
        } finally { connection.disconnect(); }
    }
}

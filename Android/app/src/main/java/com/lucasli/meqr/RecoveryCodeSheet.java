package com.lucasli.meqr;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 引继码管理与恢复弹层。视觉沿用 BetaEnrollmentSheet 的底部弹层、分页、
 * 页码点、大字标题与 Logo 头部；网络与本地落盘复用 ProfileSyncClient。
 */
final class RecoveryCodeSheet {
    private static final int PAGE_MAIN = 0;
    private static final int PAGE_CODE = 1;
    private static final int PAGE_RECOVER = 2;

    private static final int ACCENT_DEEP = Color.rgb(0x16, 0x8F, 0x84);
    private static final int IOS_BLUE_LIGHT = Color.rgb(0x00, 0x7A, 0xFF);
    private static final int IOS_BLUE_DARK = Color.rgb(0x0A, 0x84, 0xFF);
    private static final int AMBER_DARK = Color.rgb(0xE6, 0xB4, 0x5C);
    private static final int AMBER_LIGHT = Color.rgb(0x9A, 0x62, 0x00);
    private static final int[] RAINBOW = {
            Color.rgb(0x39, 0xC5, 0xBB),
            Color.rgb(0x00, 0xA0, 0xE9),
            Color.rgb(0x88, 0xDD, 0x44),
            Color.rgb(0xEE, 0x11, 0x66),
            Color.rgb(0xFF, 0x99, 0x00),
            Color.rgb(0x88, 0x44, 0x99),
    };

    private final Activity activity;
    private final List<MeQrProfile> profiles;
    private final ProfileStore store;
    private final Runnable refreshed;
    private final MeQrProfile target;
    private final ProfileSyncClient client;
    private final I18n i18n;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final int[] page;

    private Dialog dialog;
    private FrameLayout host;
    private boolean busy;
    private String message = "";
    private String busyLabel = "";
    private String displayedCode = "";
    private boolean codeFromRecovery;
    private JSONObject binding;
    private boolean statusRequested, statusLoading, statusLoaded, statusFailed, statusExists;
    private long statusCreated;
    private int statusEpoch;
    private String recoverDraft = "";
    private EditText codeInput;

    private interface Work { void run() throws Exception; }

    private RecoveryCodeSheet(Activity activity, List<MeQrProfile> profiles, ProfileStore store,
            MeQrProfile target, Runnable refreshed, boolean recover) {
        this.activity = activity;
        this.profiles = profiles;
        this.store = store;
        this.target = target;
        this.refreshed = refreshed;
        this.client = new ProfileSyncClient(activity);
        this.i18n = new I18n(activity);
        this.page = new int[]{recover ? PAGE_RECOVER : PAGE_MAIN};
        try {
            binding = target == null ? null : client.secret(target.id);
        } catch (Exception error) {
            message = error.getLocalizedMessage();
            binding = null;
        }
    }

    static void showManage(Activity activity, List<MeQrProfile> profiles, ProfileStore store,
            MeQrProfile target, Runnable refreshed) {
        new RecoveryCodeSheet(activity, profiles, store, target, refreshed, false).show();
    }

    static void showRecover(Activity activity, List<MeQrProfile> profiles, ProfileStore store,
            Runnable refreshed) {
        new RecoveryCodeSheet(activity, profiles, store, null, refreshed, true).show();
    }

    private void show() {
        dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setCanceledOnTouchOutside(true);

        LinearLayout sheet = new LinearLayout(activity);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setBackground(topRounded(Ui.SURFACE, dp(22)));
        sheet.setClipToOutline(true);

        FrameLayout handleRow = new FrameLayout(activity);
        View handle = new View(activity);
        handle.setBackground(Ui.rounded(Color.argb(120, 128, 138, 152), dp(2)));
        FrameLayout.LayoutParams handleParams = new FrameLayout.LayoutParams(
                dp(36), dp(4), Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        handleParams.topMargin = dp(8);
        handleRow.addView(handle, handleParams);
        sheet.addView(handleRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(18)));

        View rainbow = new View(activity);
        rainbow.setBackground(new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT, RAINBOW));
        sheet.addView(rainbow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(3)));

        host = new FrameLayout(activity);
        sheet.addView(host, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        renderPage();

        dialog.setContentView(sheet);
        Window window = dialog.getWindow();
        int sheetHeight = Math.round(activity.getResources()
                .getDisplayMetrics().heightPixels * 0.92f);
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            window.setWindowAnimations(R.style.BetaSheetAnimation);
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            WindowManager.LayoutParams attributes = window.getAttributes();
            attributes.gravity = Gravity.BOTTOM;
            attributes.width = ViewGroup.LayoutParams.MATCH_PARENT;
            attributes.height = sheetHeight;
            attributes.dimAmount = 0.52f;
            window.setAttributes(attributes);
        }
        dialog.setOnDismissListener(ignored -> {
            worker.shutdown();
            if (refreshed != null) refreshed.run();
        });
        dialog.show();
        if (window != null) {
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, sheetHeight);
        }
    }

    private void renderPage() {
        if (host == null) return;
        host.removeAllViews();
        LinearLayout content;
        if (busy) content = buildBusyPage();
        else if (page[0] == PAGE_CODE) content = buildCodePage();
        else if (page[0] == PAGE_RECOVER) content = buildRecoverPage();
        else content = buildMainPage();
        content.setAlpha(0f);
        host.addView(content, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        content.post(() -> content.animate().alpha(1f).setDuration(180L).start());
        if (!busy && page[0] == PAGE_MAIN) requestStatus();
    }

    private LinearLayout buildBusyPage() {
        LinearLayout view = page();
        view.addView(header(activity, i18n.t("recoveryKicker")));
        view.addView(title(activity, i18n.t("recoveryTitle"), 30, -0.012f),
                topParams(activity, 16));
        ProgressBar progress = new ProgressBar(activity);
        LinearLayout.LayoutParams progressParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        progressParams.gravity = Gravity.CENTER_HORIZONTAL;
        progressParams.setMargins(0, dp(42), 0, 0);
        view.addView(progress, progressParams);
        TextView label = bodyText(activity, busyLabel.isEmpty()
                ? i18n.t("recoveryGenerating") : busyLabel);
        label.setGravity(Gravity.CENTER);
        label.setTextColor(Ui.TEXT);
        label.setTextSize(16);
        view.addView(label, topParams(activity, 14));
        if (!message.isEmpty()) {
            view.addView(messageText(activity, message), topParams(activity, 16));
        }
        return view;
    }

    private LinearLayout buildMainPage() {
        LinearLayout view = page();
        view.addView(header(activity, i18n.t("recoveryKicker")));
        view.addView(title(activity, i18n.t("recoveryIntroTitle"), 30, -0.012f),
                topParams(activity, 16));

        ScrollView scroll = new ScrollView(activity);
        scroll.setFillViewport(true);
        scroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        LinearLayout body = new LinearLayout(activity);
        body.setOrientation(LinearLayout.VERTICAL);
        body.addView(bodyText(activity, i18n.t("recoveryIntroBody")), topParams(activity, 14));

        if (target != null && target.name != null && !target.name.trim().isEmpty()) {
            TextView current = secondaryText(activity,
                    i18n.tf("recoveryCurrentCard", target.name.trim()), 13);
            current.setTextColor(Ui.DIM);
            body.addView(current, topParams(activity, 10));
        }
        if (!message.isEmpty()) {
            body.addView(messageText(activity, message), topParams(activity, 12));
        }
        boolean owner = binding != null && "owner".equals(binding.optString("role"));
        if (target == null) {
            body.addView(bodyText(activity, i18n.t("recoveryNoCard")), topParams(activity, 18));
        } else if (binding == null) {
            body.addView(warningCard(activity, i18n.t("recoveryBackupHint")),
                    topParams(activity, 18));
        } else if (!owner) {
            body.addView(bodyText(activity, i18n.t("recoveryOwnerOnly")), topParams(activity, 18));
        } else {
            body.addView(statusCard(activity), topParams(activity, 18));
        }
        scroll.addView(body, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        view.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        view.addView(pageDots(activity, PAGE_MAIN), topParams(activity, 8));

        if (target != null && binding == null) {
            Button generate = primaryButton(activity, i18n.t("recoveryGenerateWithBackup"),
                    this::requestGenerate);
            view.addView(generate, buttonParams(activity, 10));
        } else if (owner) {
            Button generate = primaryButton(activity,
                    statusExists ? i18n.t("recoveryRegenerate") : i18n.t("recoveryGenerate"),
                    this::requestGenerate);
            view.addView(generate, buttonParams(activity, 10));
        }
        Button recover = secondaryButton(activity, i18n.t("recoveryRecoverEntry"), () -> {
            message = "";
            page[0] = PAGE_RECOVER;
            renderPage();
        });
        view.addView(recover, buttonParams(activity, 8));
        view.addView(quietButton(activity, i18n.t("done"), dialog::dismiss),
                quietParams(activity, 2));
        return view;
    }

    private LinearLayout buildCodePage() {
        LinearLayout view = page();
        view.addView(header(activity, i18n.t("recoveryKicker")));
        view.addView(title(activity,
                codeFromRecovery ? i18n.t("recoveryNewCodeTitle") : i18n.t("recoveryCodeTitle"),
                codeFromRecovery ? 27 : 30, -0.012f), topParams(activity, 16));

        ScrollView scroll = new ScrollView(activity);
        scroll.setFillViewport(true);
        scroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        LinearLayout body = new LinearLayout(activity);
        body.setOrientation(LinearLayout.VERTICAL);
        body.addView(bodyText(activity,
                codeFromRecovery ? i18n.t("recoveryNewCodeBody") : i18n.t("recoveryCodeHint")),
                topParams(activity, 14));

        if (!displayedCode.isEmpty()) {
            TextView code = new TextView(activity);
            code.setText(ProfileSyncClient.formatRecoveryCode(displayedCode));
            code.setTextColor(Ui.TEXT);
            code.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
            code.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
            code.setLetterSpacing(0.04f);
            code.setGravity(Gravity.CENTER);
            code.setIncludeFontPadding(false);
            code.setAutoSizeTextTypeUniformWithConfiguration(13, 24, 1,
                    TypedValue.COMPLEX_UNIT_SP);
            code.setBackground(Ui.rounded(Ui.SURFACE_2, dp(14), ACCENT_DEEP, dp(1)));
            code.setPadding(dp(12), dp(18), dp(12), dp(18));
            body.addView(code, topParams(activity, 18));
        }
        if (statusCreated > 0) {
            TextView issued = secondaryText(activity,
                    i18n.tf("recoveryIssuedAt", formatTime(statusCreated)), 13);
            issued.setTextColor(Ui.DIM);
            body.addView(issued, topParams(activity, 8));
        }
        body.addView(warningCard(activity, i18n.t("recoveryCodeWarning")),
                topParams(activity, 18));
        if (!message.isEmpty()) {
            body.addView(messageText(activity, message), topParams(activity, 12));
        }
        scroll.addView(body, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        view.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        view.addView(pageDots(activity, PAGE_CODE), topParams(activity, 8));
        Button copy = primaryButton(activity, i18n.t("recoveryCopy"), this::copyCode);
        view.addView(copy, buttonParams(activity, 10));
        if (target != null && binding != null && "owner".equals(binding.optString("role"))) {
            view.addView(secondaryButton(activity, i18n.t("recoveryRegenerate"),
                    this::confirmRegenerate), buttonParams(activity, 8));
        }
        view.addView(quietButton(activity, i18n.t("done"), dialog::dismiss),
                quietParams(activity, 2));
        return view;
    }

    private LinearLayout buildRecoverPage() {
        LinearLayout view = page();
        view.addView(header(activity, i18n.t("recoveryKicker")));
        view.addView(title(activity, i18n.t("recoveryRecoverTitle"), 30, -0.012f),
                topParams(activity, 16));

        ScrollView scroll = new ScrollView(activity);
        scroll.setFillViewport(true);
        scroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        LinearLayout body = new LinearLayout(activity);
        body.setOrientation(LinearLayout.VERTICAL);
        body.addView(bodyText(activity, i18n.t("recoveryRecoverBody")), topParams(activity, 14));

        codeInput = new EditText(activity);
        codeInput.setTextColor(Ui.TEXT);
        codeInput.setHintTextColor(Ui.DIM);
        codeInput.setSingleLine(true);
        codeInput.setHint("XXXX-XXXX-XXXX-XXXX-XXXX");
        codeInput.setTextSize(20);
        codeInput.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        codeInput.setLetterSpacing(0.06f);
        codeInput.setGravity(Gravity.CENTER);
        codeInput.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        codeInput.setFilters(new InputFilter[]{new InputFilter.LengthFilter(24)});
        codeInput.setBackground(Ui.rounded(Ui.SURFACE_2, dp(12), Ui.BORDER, dp(1)));
        codeInput.setPadding(dp(10), dp(14), dp(10), dp(14));
        codeInput.setText(ProfileSyncClient.formatRecoveryCode(recoverDraft));
        codeInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { }
            @Override public void afterTextChanged(Editable value) {
                recoverDraft = value.toString();
                String formatted = ProfileSyncClient.formatRecoveryCode(value.toString());
                if (!formatted.equals(value.toString())) {
                    codeInput.removeTextChangedListener(this);
                    codeInput.setText(formatted);
                    codeInput.setSelection(formatted.length());
                    codeInput.addTextChangedListener(this);
                }
            }
        });
        body.addView(codeInput, topParams(activity, 18));
        body.addView(secondaryText(activity, i18n.t("recoveryRecoverHint"), 13),
                topParams(activity, 10));
        if (!message.isEmpty()) {
            body.addView(messageText(activity, message), topParams(activity, 12));
        }
        scroll.addView(body, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        view.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        view.addView(pageDots(activity, PAGE_RECOVER), topParams(activity, 8));
        view.addView(primaryButton(activity, i18n.t("recoveryRecoverAction"), this::requestRecover),
                buttonParams(activity, 10));
        view.addView(secondaryButton(activity, i18n.t("back"), () -> {
            message = "";
            page[0] = PAGE_MAIN;
            renderPage();
        }), buttonParams(activity, 8));
        view.addView(quietButton(activity, i18n.t("done"), dialog::dismiss),
                quietParams(activity, 2));
        return view;
    }

    private void requestStatus() {
        if (statusRequested || binding == null || !"owner".equals(binding.optString("role"))) return;
        statusRequested = true;
        statusLoading = true;
        statusLoaded = false;
        statusFailed = false;
        final int epoch = statusEpoch;
        renderPage();
        worker.execute(() -> {
            boolean exists = false, failed = false;
            long created = 0;
            try {
                JSONObject status = client.recoveryStatus(binding);
                exists = status.optBoolean("exists");
                created = status.optLong("created");
            } catch (Exception error) {
                failed = true;
            }
            final boolean resultExists = exists, resultFailed = failed;
            final long resultCreated = created;
            activity.runOnUiThread(() -> {
                if (epoch != statusEpoch) return;
                statusLoading = false;
                statusLoaded = true;
                statusFailed = resultFailed;
                statusExists = resultExists;
                statusCreated = resultCreated;
                if (dialog != null && dialog.isShowing()) renderPage();
            });
        });
    }

    private TextView statusCard(Activity context) {
        String text;
        if (statusLoading) text = i18n.t("recoveryStatusLoading");
        else if (statusFailed) text = i18n.t("recoveryStatusFailed");
        else if (statusLoaded && statusExists) {
            text = statusCreated > 0
                    ? i18n.tf("recoveryIssuedAt", formatTime(statusCreated))
                    : i18n.t("recoveryNeverIssued");
        } else text = i18n.t("recoveryNeverIssued");
        TextView view = secondaryText(context, text, 14);
        view.setTextColor(statusExists ? Ui.TEXT : Ui.MUTED);
        view.setBackground(Ui.rounded(Ui.SURFACE_2, dp(14), Ui.BORDER, dp(1)));
        view.setPadding(dp(14), dp(12), dp(14), dp(12));
        return view;
    }

    private void requestGenerate() {
        if (target == null) return;
        if (binding == null && !ensurePrivacy()) return;
        if (binding != null && (statusExists || statusFailed || !statusLoaded)) {
            confirmRegenerate();
            return;
        }
        generate();
    }

    private void confirmRegenerate() {
        new AlertDialog.Builder(Ui.dialogContext(activity))
                .setTitle(i18n.t("recoveryRegenerateTitle"))
                .setMessage(i18n.t("recoveryRegenerateBody"))
                .setNegativeButton(i18n.t("cancel"), null)
                .setPositiveButton(i18n.t("recoveryRegenerate"), (d, w) -> generate())
                .show();
    }

    private void generate() {
        if (target == null || busy) return;
        busyLabel = binding == null ? i18n.t("recoveryBackingUp") : i18n.t("recoveryGenerating");
        run(() -> {
            JSONObject b = binding;
            if (b == null) {
                b = client.create(target);
                binding = b;
            }
            JSONObject response = client.issueRecoveryCode(b);
            displayedCode = response.getString("code");
            codeFromRecovery = false;
            statusEpoch++;
            statusExists = true;
            statusLoaded = true;
            statusRequested = true;
            statusFailed = false;
            statusCreated = response.optLong("created", System.currentTimeMillis() / 1000L);
            page[0] = PAGE_CODE;
        });
    }

    private void requestRecover() {
        String raw = codeInput == null ? recoverDraft : codeInput.getText().toString();
        String code = ProfileSyncClient.normalizeRecoveryCode(raw);
        if (!ProfileSyncClient.isRecoveryCode(code)) {
            message = i18n.t("recoveryErrInvalid");
            renderPage();
            return;
        }
        busyLabel = i18n.t("recoveryRestoring");
        run(() -> {
            String token = ProfileSyncClient.token();
            JSONObject response = client.redeem(code, ProfileSyncClient.deviceName(), token);
            String profileId = response.getString("profileId");
            MeQrProfile original = findProfileFor(profileId);
            if (original == null) {
                original = new MeQrProfile();
                original.sortOrder = profiles.size();
            }
            MeQrProfile restored = client.apply(response, original, token);
            JSONObject next = ProfileSyncClient.binding(response, token);
            next.put("baseline", ProfileSyncClient.document(restored, client.images(restored)));
            commit(restored, next);
            ProfileSyncClient.clearRevoked(activity);
            displayedCode = response.optString("recoveryCode", "");
            codeFromRecovery = true;
            statusEpoch++;
            statusExists = !displayedCode.isEmpty();
            statusLoaded = true;
            statusRequested = true;
            statusFailed = false;
            statusCreated = System.currentTimeMillis() / 1000L;
            page[0] = PAGE_CODE;
        });
    }

    /** 同一 profile 已经绑定时替换原卡，否则新增一张，绝不清空其他本地卡。 */
    private MeQrProfile findProfileFor(String profileId) {
        for (MeQrProfile profile : new ArrayList<>(profiles)) {
            try {
                JSONObject current = client.secret(profile.id);
                if (current != null && profileId.equals(current.optString("profileId"))) {
                    return profile;
                }
            } catch (Exception ignored) {
                // 凭证损坏不影响其他卡；恢复时按新卡处理。
            }
        }
        return null;
    }

    private void commit(MeQrProfile profile, JSONObject next) throws Exception {
        List<MeQrProfile> updated = new ArrayList<>(profiles);
        int index = -1;
        for (int i = 0; i < updated.size(); i++) {
            if (updated.get(i).id.equals(profile.id)) index = i;
        }
        if (index < 0) updated.add(profile);
        else updated.set(index, profile);
        store.save(updated);
        CountDownLatch applied = new CountDownLatch(1);
        activity.runOnUiThread(() -> {
            try {
                profiles.clear();
                profiles.addAll(updated);
            } finally {
                applied.countDown();
            }
        });
        applied.await();
        client.saveSecret(profile.id, next);
    }

    private void copyCode() {
        if (displayedCode.isEmpty()) return;
        String formatted = ProfileSyncClient.formatRecoveryCode(displayedCode);
        ((ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE))
                .setPrimaryClip(ClipData.newPlainText(i18n.t("recoveryCopyLabel"), formatted));
        message = i18n.t("recoveryCopied");
        renderPage();
    }

    private boolean ensurePrivacy() {
        if (activity.getSharedPreferences("settings", Context.MODE_PRIVATE)
                .getBoolean("sync_privacy_ack_v1", false)) return true;
        new AlertDialog.Builder(Ui.dialogContext(activity))
                .setTitle(i18n.t("syncPrivacyTitle"))
                .setMessage(i18n.t("syncPrivacyBody"))
                .setNeutralButton(i18n.t("viewFullPolicy"), (d, w) -> {
                    dialog.dismiss();
                    activity.startActivity(new android.content.Intent(
                            android.content.Intent.ACTION_VIEW,
                            android.net.Uri.parse("https://meqrcode.cn/legal")));
                })
                .setNegativeButton(i18n.t("cancel"), null)
                .setPositiveButton(i18n.t("syncPrivacyAgree"), (d, w) ->
                        activity.getSharedPreferences("settings", Context.MODE_PRIVATE)
                                .edit().putBoolean("sync_privacy_ack_v1", true).apply())
                .show();
        return false;
    }

    private void run(Work work) {
        if (busy) return;
        busy = true;
        message = "";
        renderPage();
        worker.execute(() -> {
            Exception failure = null;
            try {
                work.run();
            } catch (Exception error) {
                failure = error;
            } catch (OutOfMemoryError error) {
                failure = new IOException(i18n.t("syncErrImageMemory"));
            }
            final Exception error = failure;
            activity.runOnUiThread(() -> {
                if (activity.isFinishing() || activity.isDestroyed()
                        || dialog == null || !dialog.isShowing()) return;
                busy = false;
                if (error != null) {
                    String text = error.getLocalizedMessage();
                    message = text == null || text.isEmpty()
                            ? i18n.tf("syncErrUnavailable", "?") : text;
                }
                renderPage();
            });
        });
    }

    private static String formatTime(long epochSeconds) {
        return new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
                .format(new java.util.Date(epochSeconds * 1000L));
    }

    private LinearLayout page() {
        LinearLayout page = new LinearLayout(activity);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setGravity(Gravity.START);
        page.setPadding(dp(26), dp(20), dp(26),
                Math.max(dp(18), navigationBottom(activity) + dp(8)));
        return page;
    }

    private LinearLayout header(Activity context, String kickerText) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        ImageView icon = new ImageView(context);
        icon.setImageResource(R.mipmap.ic_launcher);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        icon.setClipToOutline(true);
        icon.setBackground(Ui.rounded(Color.WHITE, dp(11)));
        int iconSize = dp(46);
        row.addView(icon, new LinearLayout.LayoutParams(iconSize, iconSize));

        LinearLayout texts = new LinearLayout(context);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams textsParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        textsParams.setMargins(dp(12), 0, 0, 0);
        row.addView(texts, textsParams);

        TextView name = new TextView(context);
        name.setText(i18n.t("recoveryBrand"));
        name.setTextColor(Ui.TEXT);
        name.setTextSize(15);
        name.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        name.setIncludeFontPadding(false);
        texts.addView(name);

        TextView kicker = new TextView(context);
        kicker.setText(kickerText);
        kicker.setTextColor(ACCENT_DEEP);
        kicker.setTextSize(11);
        kicker.setTypeface(Typeface.create("sans-serif-black", Typeface.NORMAL));
        kicker.setLetterSpacing(0.16f);
        kicker.setIncludeFontPadding(false);
        kicker.setGravity(Gravity.START);
        LinearLayout.LayoutParams kickerParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        kickerParams.setMargins(0, dp(4), 0, 0);
        texts.addView(kicker, kickerParams);
        return row;
    }

    private TextView title(Activity context, String text, float size, float tracking) {
        TextView view = new TextView(context);
        view.setText(text);
        view.setTextColor(Ui.TEXT);
        view.setTextSize(size);
        view.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        view.setLetterSpacing(tracking);
        view.setIncludeFontPadding(false);
        view.setLineSpacing(0, 1.03f);
        view.setGravity(Gravity.START);
        return view;
    }

    private TextView bodyText(Activity context, String text) {
        TextView view = secondaryText(context, text, 17);
        view.setLineSpacing(dp(6), 1f);
        return view;
    }

    private TextView secondaryText(Activity context, String text, float size) {
        TextView view = new TextView(context);
        view.setText(text);
        view.setTextColor(Ui.MUTED);
        view.setTextSize(size);
        view.setIncludeFontPadding(false);
        view.setLineSpacing(dp(4), 1f);
        view.setGravity(Gravity.START);
        return view;
    }

    private TextView warningCard(Activity context, String text) {
        int color = isDarkTheme() ? AMBER_DARK : AMBER_LIGHT;
        TextView view = new TextView(context);
        view.setText(text);
        view.setTextColor(color);
        view.setTextSize(14);
        view.setIncludeFontPadding(false);
        view.setLineSpacing(dp(4), 1f);
        view.setBackground(Ui.rounded(Color.argb(18, 255, 180, 80), dp(14),
                Color.argb(80, 255, 180, 80), dp(1)));
        view.setPadding(dp(14), dp(12), dp(14), dp(12));
        return view;
    }

    private TextView messageText(Activity context, String text) {
        int color = isDarkTheme() ? Color.rgb(255, 128, 128) : Color.rgb(190, 40, 40);
        TextView view = new TextView(context);
        view.setText(text);
        view.setTextColor(color);
        view.setTextSize(14);
        view.setIncludeFontPadding(false);
        view.setLineSpacing(dp(4), 1f);
        return view;
    }

    private View pageDots(Activity context, int active) {
        LinearLayout dots = new LinearLayout(context);
        dots.setOrientation(LinearLayout.HORIZONTAL);
        dots.setGravity(Gravity.CENTER_VERTICAL);
        for (int index = 0; index < 3; index++) {
            boolean current = index == active;
            View dot = new View(context);
            dot.setBackground(Ui.rounded(
                    current ? ACCENT_DEEP : Color.argb(64, Color.red(Ui.MUTED),
                            Color.green(Ui.MUTED), Color.blue(Ui.MUTED)),
                    dp(3)));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    dp(current ? 18 : 6), dp(6));
            if (index > 0) params.setMargins(dp(6), 0, 0, 0);
            dots.addView(dot, params);
        }
        dots.setPadding(0, dp(4), 0, dp(4));
        return dots;
    }

    private Button primaryButton(Activity context, String label, Runnable action) {
        Button button = baseButton(context, label);
        button.setTextSize(17);
        button.setTextColor(Color.WHITE);
        button.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        button.setBackground(ripple(Ui.TEAL, dp(26), Color.argb(48, 255, 255, 255)));
        button.setOnClickListener(v -> action.run());
        return button;
    }

    private Button secondaryButton(Activity context, String label, Runnable action) {
        Button button = baseButton(context, label);
        button.setTextSize(17);
        button.setTextColor(isDarkTheme() ? IOS_BLUE_DARK : IOS_BLUE_LIGHT);
        button.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        int fill = isDarkTheme() ? Ui.SURFACE_2 : Color.rgb(0xEF, 0xF1, 0xF4);
        button.setBackground(ripple(fill, dp(26),
                isDarkTheme() ? Color.argb(36, 255, 255, 255) : Color.argb(24, 0, 0, 0)));
        button.setOnClickListener(v -> action.run());
        return button;
    }

    private Button quietButton(Activity context, String label, Runnable action) {
        Button button = baseButton(context, label);
        button.setTextSize(16);
        button.setTextColor(Ui.MUTED);
        button.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        button.setBackgroundColor(Color.TRANSPARENT);
        button.setOnClickListener(v -> action.run());
        return button;
    }

    private Button baseButton(Activity context, String label) {
        Button button = new Button(Ui.dialogContext(context));
        button.setAllCaps(false);
        button.setText(label);
        button.setGravity(Gravity.CENTER);
        button.setIncludeFontPadding(false);
        button.setMinWidth(0);
        button.setMinHeight(0);
        button.setMinimumWidth(0);
        button.setMinimumHeight(0);
        button.setPadding(0, 0, 0, 0);
        button.setStateListAnimator(null);
        button.setBackgroundTintList(null);
        return button;
    }

    private static RippleDrawable ripple(int color, int radius, int rippleColor) {
        return new RippleDrawable(ColorStateList.valueOf(rippleColor),
                Ui.rounded(color, radius), Ui.rounded(Color.WHITE, radius));
    }

    private static boolean isDarkTheme() {
        return Color.luminance(Ui.SURFACE) < 0.5f;
    }

    private LinearLayout.LayoutParams topParams(Activity context, int top) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, dp(top), 0, 0);
        return params;
    }

    private LinearLayout.LayoutParams buttonParams(Activity context, int top) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(52));
        params.setMargins(0, dp(top), 0, 0);
        return params;
    }

    private LinearLayout.LayoutParams quietParams(Activity context, int top) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
        params.setMargins(0, dp(top), 0, 0);
        return params;
    }

    private GradientDrawable topRounded(int color, int radius) {
        GradientDrawable drawable = Ui.rounded(color, 0);
        drawable.setCornerRadii(new float[]{radius, radius, radius, radius, 0, 0, 0, 0});
        return drawable;
    }

    private int navigationBottom(Context context) {
        int id = context.getResources().getIdentifier(
                "navigation_bar_height", "dimen", "android");
        return id > 0 ? context.getResources().getDimensionPixelSize(id) : 0;
    }

    private int dp(int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }
}

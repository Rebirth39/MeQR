package com.lucasli.meqr;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.text.InputType;
import android.text.Spannable;
import android.text.SpannableStringBuilder;
import android.text.TextPaint;
import android.text.method.LinkMovementMethod;
import android.text.style.ClickableSpan;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Space;
import android.widget.TextView;

import java.util.Locale;

/**
 * Android port of the iOS beta-enrollment easter egg.
 *
 * <p>Tap the version line in 更多设置 → 关于软件 five times within two seconds
 * between taps, then enter one of the trigger words. The copy is intentionally
 * Chinese-only, matching the iOS hidden CN-fan programme.
 *
 * <p>The first two pages mirror {@code BetaEnrollmentView.swift}. Android adds a
 * third page because the beta APK is distributed directly instead of TestFlight.
 */
final class BetaEnrollmentSheet {
    private static final String PREFS = "settings";
    private static final String ENROLLED_KEY = "betaEnrolled";

    private static final String PRIVACY_URL = "https://meqrcode.cn/legal/#privacy";
    private static final String APK_URL = "https://b.meqrcode.cn/v1.9.0/MeQR-1.9.0-beta2.apk";
    private static final String BETA_INFO_URL = "https://b.meqrcode.cn/v1.9.0/beta.json";
    private static final String APK_BASE_URL = "https://b.meqrcode.cn/v1.9.0/";

    private static final String[] TRIGGER_WORDS = {"重生rebirth", "喜劳转扩", "beta", "3939"};

    // Copy mirrors BetaEnrollmentView.swift (1.9.0 beta) sentence by sentence.
    private static final String WELCOME_KICKER = "PUBLIC BETA · 公测计划";
    private static final String WELCOME_TITLE = "发现这里的你，\n是骨灰级粉丝了。";
    private static final String WELCOME_BODY_1 =
            "大家好，这里是重生Rebirth。能找到这个页面，说明你已经是「喜劳转扩MeQR」项目的骨灰级粉丝了。";
    private static final String WELCOME_BODY_2 =
            "欢迎来到「喜劳转扩MeQR」公测报名页面。在公测版里，你可以提前体验「喜劳转扩」App 的新功能，也可能遇到还在开发、尚未完全打磨好的功能。";
    private static final String WELCOME_ACTION = "感兴趣，往下看 →";

    private static final String NOTES_TITLE = "参加公测前，请先了解这些事";
    private static final String NOTE_1 =
            "App 内的提交工单功能已经开启。请前往左上角菜单 →「更多设置」→「提交工单」，向我们反馈公测版的问题。";
    private static final String NOTE_1_BOLD_1 =
            "如果你决定参加公测，提交工单时 App 会将你的 MeQR通行码上传到服务器，方便我们后续联系你。";
    private static final String NOTE_1_BOLD_2 =
            "请不要通过工单上传网站提交，否则我们可能无法跟进，问题修复也会延后。";
    private static final String NOTE_2_BOLD =
            "提交工单时，App 也会上传软件使用日志";
    private static final String NOTE_2_PREFIX = "。我们会根据";
    private static final String NOTE_2_LINK = "「喜劳转扩MeQR」隐私政策";
    private static final String NOTE_2_SUFFIX = "处理你的个人信息。";
    private static final String NOTE_3_BOLD = "你会更频繁地收到更新。";
    private static final String NOTE_3_SUFFIX =
            "新功能或问题修复完成后，我们会尽快发布更新（安卓端将直接通过 App 内更新提示发放）。请及时更新到最新 beta 版本。";
    private static final String NOTES_FOOTER = "如果这些都没问题，欢迎加入公测计划。";
    private static final String NOTES_DECLINE = "如果你还不太想参加，也可以下拉这个表单退出。";
    private static final String DOWNLOAD_NOTE =
            "通过点击下方的按钮，\n我们将开始为你下载最新测试版安装包。";
    private static final String JOIN_ACTION = "加入公测计划";
    private static final String BETA_STATUS = "当前已是公测版本";
    private static final String BETA_UPDATE_HINT = "点按上方状态查看最新公测版本";
    private static final String BACK_ACTION = "返回";

    // Android-only third page: direct APK download instead of TestFlight.
    private static final String LINKS_KICKER = "YOU'RE IN";
    private static final String LINKS_TITLE = "感谢你参与我们的测试计划。";
    private static final String LINKS_BODY =
            "点击下方按钮，我们将会开始为你下载「喜劳转扩」Beta 版更新。";
    private static final String LINKS_VERSION_LABEL = "当前最新 beta 版本：";
    private static final String DOWNLOAD_ACTION = "下载公测版 APK";
    private static final String DONE_ACTION = "完成";

    private static final int PAGE_WELCOME = 0;
    private static final int PAGE_NOTES = 1;
    private static final int PAGE_LINKS = 2;

    private static final int TEAL = Color.rgb(0x39, 0xC5, 0xBB);
    private static final int ACCENT_DEEP = Color.rgb(0x16, 0x8F, 0x84);
    private static final int IOS_BLUE_LIGHT = Color.rgb(0x00, 0x7A, 0xFF);
    private static final int IOS_BLUE_DARK = Color.rgb(0x0A, 0x84, 0xFF);

    private static final int[] RAINBOW = {
            Color.rgb(0x39, 0xC5, 0xBB),
            Color.rgb(0x00, 0xA0, 0xE9),
            Color.rgb(0x88, 0xDD, 0x44),
            Color.rgb(0xEE, 0x11, 0x66),
            Color.rgb(0xFF, 0x99, 0x00),
            Color.rgb(0x88, 0x44, 0x99),
    };

    private BetaEnrollmentSheet() {
    }

    static boolean matches(String input) {
        if (input == null) return false;
        String normalized = input.trim().toLowerCase(Locale.ROOT);
        for (String word : TRIGGER_WORDS) {
            if (word.equals(normalized)) return true;
        }
        return false;
    }

    static boolean isEnrolled(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getBoolean(ENROLLED_KEY, false);
    }

    private static void setEnrolled(Context context) {
        SharedPreferences preferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        preferences.edit().putBoolean(ENROLLED_KEY, true).apply();
    }

    /** Small trigger-word prompt shown after five taps on the About version line. */
    static void showPrompt(Activity activity, I18n i18n) {
        final EditText input = Ui.field(activity, "", "", false);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setBackground(Ui.rounded(Ui.SURFACE_2, dp(activity, 12), Ui.BORDER, dp(activity, 1)));
        input.setPadding(dp(activity, 14), 0, dp(activity, 14), 0);

        LinearLayout wrap = new LinearLayout(activity);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(dp(activity, 22), dp(activity, 6), dp(activity, 22), 0);
        wrap.addView(input, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, 48)));

        final boolean[] matched = {false};
        AlertDialog dialog = new AlertDialog.Builder(Ui.dialogContext(activity))
                .setTitle("…")
                .setView(wrap)
                .setNegativeButton(i18n.t("cancel"), null)
                .setPositiveButton("OK", (dismissed, which) ->
                        matched[0] = matches(input.getText().toString()))
                .create();
        dialog.setOnDismissListener(ignored -> {
            if (!matched[0]) return;
            // Let the prompt window finish going away before opening the sheet.
            activity.getWindow().getDecorView().post(() -> show(activity));
        });
        dialog.setOnShowListener(ignored -> {
            input.requestFocus();
            Window window = dialog.getWindow();
            if (window != null) {
                window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
            }
        });
        dialog.show();
    }

    /** Bottom sheet with the welcome, notes and download states. */
    static void show(Activity activity) {
        final Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setCanceledOnTouchOutside(true);

        final DragSheet sheet = new DragSheet(activity);
        sheet.setBackground(topRounded(Ui.SURFACE, dp(activity, 22)));
        sheet.setClipToOutline(true);
        sheet.setDialog(dialog);

        LinearLayout content = new LinearLayout(activity);
        content.setOrientation(LinearLayout.VERTICAL);
        sheet.addView(content, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        View rainbow = new View(activity);
        rainbow.setBackground(new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT, RAINBOW));
        content.addView(rainbow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, 3)));

        final FrameLayout host = new FrameLayout(activity);
        content.addView(host, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        // A light system-style grabber, overlaid so it does not push the header down.
        View handle = new View(activity);
        handle.setBackground(Ui.rounded(Color.argb(120, 128, 138, 152), dp(activity, 2)));
        FrameLayout.LayoutParams handleParams = new FrameLayout.LayoutParams(
                dp(activity, 36), dp(activity, 4), Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        handleParams.topMargin = dp(activity, 8);
        sheet.addView(handle, handleParams);

        final int[] page = {isEnrolled(activity) ? PAGE_LINKS : PAGE_WELCOME};
        renderPage(activity, host, sheet, dialog, page);

        dialog.setContentView(sheet);
        Window window = dialog.getWindow();
        int sheetHeight = Math.round(activity.getResources().getDisplayMetrics().heightPixels * 0.92f);
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            window.setWindowAnimations(R.style.BetaSheetAnimation);
            WindowManager.LayoutParams attributes = window.getAttributes();
            attributes.gravity = Gravity.BOTTOM;
            attributes.width = ViewGroup.LayoutParams.MATCH_PARENT;
            attributes.height = sheetHeight;
            attributes.dimAmount = 0.52f;
            window.setAttributes(attributes);
        }
        dialog.show();
        if (window != null) {
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, sheetHeight);
        }
    }

    private static void renderPage(Activity activity, FrameLayout host, DragSheet sheet,
            Dialog dialog, int[] page) {
        host.removeAllViews();
        sheet.setActiveScroll(null);

        LinearLayout content;
        switch (page[0]) {
            case PAGE_NOTES:
                content = buildNotesPage(activity, host, sheet, dialog, page);
                break;
            case PAGE_LINKS:
                content = buildLinksPage(activity, dialog);
                break;
            default:
                content = buildWelcomePage(activity, host, sheet, dialog, page);
                break;
        }
        content.setAlpha(0f);
        host.addView(content, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        content.post(() -> content.animate().alpha(1f).setDuration(180L).start());
    }

    private static LinearLayout buildWelcomePage(Activity activity, FrameLayout host,
            DragSheet sheet, Dialog dialog, int[] page) {
        LinearLayout pageView = page(activity);
        pageView.addView(header(activity, WELCOME_KICKER));
        pageView.addView(title(activity, WELCOME_TITLE, 34, -0.014f),
                topParams(activity, 16));

        ScrollView scroll = new ScrollView(activity);
        scroll.setFillViewport(true);
        scroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        LinearLayout body = new LinearLayout(activity);
        body.setOrientation(LinearLayout.VERTICAL);
        body.addView(bodyText(activity, WELCOME_BODY_1));
        body.addView(bodyText(activity, WELCOME_BODY_2), topParams(activity, 16));
        scroll.addView(body, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        pageView.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        sheet.setActiveScroll(scroll);

        pageView.addView(pageDots(activity, 0), topParams(activity, 10));
        Button next = primaryButton(activity, WELCOME_ACTION, () -> {
            page[0] = PAGE_NOTES;
            renderPage(activity, host, sheet, dialog, page);
        });
        pageView.addView(next, buttonParams(activity, 12));
        return pageView;
    }

    private static LinearLayout buildNotesPage(Activity activity, FrameLayout host,
            DragSheet sheet, Dialog dialog, int[] page) {
        LinearLayout pageView = page(activity);
        pageView.addView(header(activity, WELCOME_KICKER));
        pageView.addView(title(activity, NOTES_TITLE, 26, -0.012f),
                topParams(activity, 16));

        ScrollView scroll = new ScrollView(activity);
        scroll.setFillViewport(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        LinearLayout notes = new LinearLayout(activity);
        notes.setOrientation(LinearLayout.VERTICAL);
        notes.setPadding(0, dp(activity, 16), 0, 0);

        SpannableStringBuilder note1 = new SpannableStringBuilder(NOTE_1);
        appendBold(note1, NOTE_1_BOLD_1, true);
        appendBold(note1, NOTE_1_BOLD_2, true);
        notes.addView(noteRow(activity, "01", note1, null));
        notes.addView(noteRow(activity, "02", noteTwo(activity), () -> openUrl(activity, PRIVACY_URL)),
                topParams(activity, 18));
        SpannableStringBuilder note3 = new SpannableStringBuilder();
        appendBold(note3, NOTE_3_BOLD, true);
        appendBold(note3, NOTE_3_SUFFIX, false);
        notes.addView(noteRow(activity, "03", note3, null), topParams(activity, 18));

        scroll.addView(notes, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        pageView.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        sheet.setActiveScroll(scroll);

        if (!BuildConfig.BETA_BUILD) {
            TextView footer = secondaryText(activity, NOTES_FOOTER, 15);
            pageView.addView(footer, topParams(activity, 14));
            TextView downloadNote = secondaryText(activity, DOWNLOAD_NOTE, 13);
            downloadNote.setTextColor(Ui.DIM);
            pageView.addView(downloadNote, topParams(activity, 8));
        }
        pageView.addView(secondaryText(activity, NOTES_DECLINE, 15),
                topParams(activity, BuildConfig.BETA_BUILD ? 14 : 16));
        pageView.addView(pageDots(activity, 1), topParams(activity, 10));

        LinearLayout actionRow = new LinearLayout(activity);
        actionRow.setOrientation(LinearLayout.HORIZONTAL);
        actionRow.setGravity(Gravity.CENTER_VERTICAL);
        Button back = secondaryButton(activity, BACK_ACTION, () -> {
            page[0] = PAGE_WELCOME;
            renderPage(activity, host, sheet, dialog, page);
        });
        actionRow.addView(back, new LinearLayout.LayoutParams(
                dp(activity, 88), dp(activity, 52)));
        LinearLayout.LayoutParams actionParams = new LinearLayout.LayoutParams(
                0, dp(activity, 52), 1);
        actionParams.setMargins(dp(activity, 12), 0, 0, 0);
        if (BuildConfig.BETA_BUILD) {
            // 已经是 beta 构建时不再提供报名入口，只提示当前版本；点按仍可进入下载页获取更新。
            TextView status = new TextView(activity);
            status.setText(BETA_STATUS);
            status.setTextSize(17);
            status.setTextColor(ACCENT_DEEP);
            status.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
            status.setGravity(Gravity.CENTER);
            status.setIncludeFontPadding(false);
            status.setSingleLine(true);
            status.setClickable(true);
            status.setFocusable(true);
            status.setContentDescription(BETA_STATUS + "，" + BETA_UPDATE_HINT);
            status.setOnClickListener(v -> {
                page[0] = PAGE_LINKS;
                renderPage(activity, host, sheet, dialog, page);
            });
            actionRow.addView(status, actionParams);
        } else {
            Button join = primaryButton(activity, JOIN_ACTION, () -> {
                setEnrolled(activity);
                page[0] = PAGE_LINKS;
                renderPage(activity, host, sheet, dialog, page);
            });
            actionRow.addView(join, actionParams);
        }
        pageView.addView(actionRow, buttonParams(activity, 12));
        return pageView;
    }

    private static LinearLayout buildLinksPage(Activity activity, Dialog dialog) {
        LinearLayout pageView = page(activity);
        pageView.addView(header(activity, LINKS_KICKER));
        pageView.addView(title(activity, LINKS_TITLE, 28, -0.012f),
                topParams(activity, 16));
        pageView.addView(bodyText(activity, LINKS_BODY), topParams(activity, 16));

        LinearLayout versionCard = new LinearLayout(activity);
        versionCard.setOrientation(LinearLayout.VERTICAL);
        versionCard.setBackground(Ui.rounded(Ui.SURFACE_2, dp(activity, 14),
                Ui.BORDER, dp(activity, 1)));
        versionCard.setPadding(dp(activity, 16), dp(activity, 14),
                dp(activity, 16), dp(activity, 14));
        TextView label = secondaryText(activity, LINKS_VERSION_LABEL, 13);
        label.setTextColor(Ui.DIM);
        versionCard.addView(label);
        TextView version = Ui.boldText(activity, "…", Ui.TEXT, 17);
        version.setIncludeFontPadding(false);
        versionCard.addView(version, topParams(activity, 5));
        pageView.addView(versionCard, topParams(activity, 18));

        Space spacer = new Space(activity);
        pageView.addView(spacer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        Button download = primaryButton(activity, DOWNLOAD_ACTION,
                () -> openUrl(activity, APK_URL));
        fetchBetaInfo(activity, version, download);
        pageView.addView(download, buttonParams(activity, 12));
        Button done = quietButton(activity, DONE_ACTION, dialog::dismiss);
        LinearLayout.LayoutParams doneParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, 44));
        doneParams.setMargins(0, dp(activity, 4), 0, 0);
        pageView.addView(done, doneParams);
        return pageView;
    }

    private static SpannableStringBuilder noteTwo(Activity activity) {
        SpannableStringBuilder text = new SpannableStringBuilder();
        appendBold(text, NOTE_2_BOLD, true);
        text.append(NOTE_2_PREFIX);
        int start = text.length();
        text.append(NOTE_2_LINK);
        int end = text.length();
        text.setSpan(new ClickableSpan() {
            @Override public void onClick(View widget) {
                openUrl(activity, PRIVACY_URL);
            }

            @Override public void updateDrawState(TextPaint drawState) {
                super.updateDrawState(drawState);
                drawState.setColor(ACCENT_DEEP);
                drawState.setUnderlineText(false);
            }
        }, start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        text.append(NOTE_2_SUFFIX);
        return text;
    }

    /** 从公测页抓取当前 beta 版本号并展示；失败则回退到内置文案与内置下载地址。 */
    private static void fetchBetaInfo(Activity activity, TextView version, Button download) {
        String fallbackText = "1.9.0 (26)";
        new Thread(() -> {
            String text = fallbackText;
            String url = APK_URL;
            try {
                java.net.HttpURLConnection connection =
                        (java.net.HttpURLConnection) new java.net.URL(BETA_INFO_URL).openConnection();
                connection.setConnectTimeout(5000);
                connection.setReadTimeout(5000);
                byte[] raw;
                try (java.io.InputStream in = connection.getInputStream()) {
                    java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
                    byte[] buffer = new byte[4096];
                    int read;
                    while ((read = in.read(buffer)) != -1) out.write(buffer, 0, read);
                    raw = out.toByteArray();
                }
                org.json.JSONObject info = new org.json.JSONObject(new String(raw, "UTF-8"))
                        .getJSONObject("latest");
                text = info.getString("versionName") + " (" + info.getInt("versionCode") + ")";
                String apk = info.optString("apk", "");
                if (!apk.isEmpty()) url = APK_BASE_URL + apk;
                String apkUrl = info.optString("apkUrl", "");
                if (!apkUrl.isEmpty()) url = apkUrl;
            } catch (Exception ignored) {
                // 网络失败：保持内置版本号与下载地址
            }
            String finalText = text;
            String finalUrl = url;
            activity.runOnUiThread(() -> {
                version.setText(finalText);
                download.setOnClickListener(v -> openUrl(activity, finalUrl));
            });
        }, "beta-info").start();
    }

    private static SpannableStringBuilder appendBold(
            SpannableStringBuilder text, String value, boolean bold) {
        int start = text.length();
        text.append(value);
        if (bold) {
            text.setSpan(new StyleSpan(Typeface.BOLD), start, text.length(),
                    Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return text;
    }

    private static LinearLayout noteRow(Activity activity, String index, CharSequence text,
            Runnable action) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.TOP);

        TextView number = new TextView(activity);
        number.setText(index);
        number.setTextColor(ACCENT_DEEP);
        number.setTextSize(13);
        number.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        number.setIncludeFontPadding(false);
        number.setPadding(0, dp(activity, 3), 0, 0);
        row.addView(number, new LinearLayout.LayoutParams(dp(activity, 30),
                ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView body = new TextView(activity);
        body.setText(text);
        body.setTextSize(16);
        body.setTextColor(Ui.TEXT);
        body.setIncludeFontPadding(false);
        body.setLineSpacing(dp(activity, 5), 1f);
        body.setGravity(Gravity.START);
        body.setMovementMethod(LinkMovementMethod.getInstance());
        body.setHighlightColor(Color.TRANSPARENT);
        body.setLinksClickable(true);
        row.addView(body, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        if (action != null) {
            row.setClickable(true);
            row.setFocusable(true);
            row.setOnClickListener(v -> action.run());
        }
        return row;
    }

    private static LinearLayout page(Activity activity) {
        LinearLayout page = new LinearLayout(activity);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setGravity(Gravity.START);
        page.setPadding(dp(activity, 26), dp(activity, 20), dp(activity, 26),
                Math.max(dp(activity, 18), navigationBottom(activity) + dp(activity, 8)));
        return page;
    }

    private static LinearLayout header(Activity activity, String kickerText) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        ImageView icon = new ImageView(activity);
        icon.setImageResource(R.mipmap.ic_launcher);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        icon.setClipToOutline(true);
        icon.setBackground(Ui.rounded(Color.WHITE, dp(activity, 11)));
        int iconSize = dp(activity, 46);
        row.addView(icon, new LinearLayout.LayoutParams(iconSize, iconSize));

        LinearLayout texts = new LinearLayout(activity);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setGravity(Gravity.CENTER_VERTICAL);
        // Weight keeps the name's measured width independent of the kicker; a
        // WRAP_CONTENT column can otherwise clip the longer first line.
        LinearLayout.LayoutParams textsParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        textsParams.setMargins(dp(activity, 12), 0, 0, 0);
        row.addView(texts, textsParams);

        TextView name = new TextView(activity);
        name.setText("喜劳转扩 MeQR");
        name.setTextColor(Ui.TEXT);
        name.setTextSize(15);
        name.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        name.setIncludeFontPadding(false);
        texts.addView(name);

        TextView kicker = new TextView(activity);
        kicker.setText(kickerText);
        kicker.setTextColor(ACCENT_DEEP);
        kicker.setTextSize(11);
        kicker.setTypeface(Typeface.create("sans-serif-black", Typeface.NORMAL));
        kicker.setLetterSpacing(0.16f);
        kicker.setIncludeFontPadding(false);
        kicker.setGravity(Gravity.START);
        LinearLayout.LayoutParams kickerParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        kickerParams.setMargins(0, dp(activity, 4), 0, 0);
        texts.addView(kicker, kickerParams);
        return row;
    }

    private static TextView title(Activity activity, String text, float size, float tracking) {
        TextView view = new TextView(activity);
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

    private static TextView bodyText(Activity activity, String text) {
        TextView view = secondaryText(activity, text, 17);
        view.setLineSpacing(dp(activity, 6), 1f);
        return view;
    }

    private static TextView secondaryText(Activity activity, String text, float size) {
        TextView view = new TextView(activity);
        view.setText(text);
        view.setTextColor(Ui.MUTED);
        view.setTextSize(size);
        view.setIncludeFontPadding(false);
        view.setLineSpacing(dp(activity, 4), 1f);
        view.setGravity(Gravity.START);
        return view;
    }

    private static View pageDots(Activity activity, int active) {
        LinearLayout dots = new LinearLayout(activity);
        dots.setOrientation(LinearLayout.HORIZONTAL);
        dots.setGravity(Gravity.CENTER_VERTICAL);
        for (int index = 0; index < 2; index++) {
            boolean current = index == active;
            View dot = new View(activity);
            dot.setBackground(Ui.rounded(
                    current ? ACCENT_DEEP : Color.argb(64, Color.red(Ui.MUTED),
                            Color.green(Ui.MUTED), Color.blue(Ui.MUTED)),
                    dp(activity, 3)));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    dp(activity, current ? 18 : 6), dp(activity, 6));
            if (index > 0) params.setMargins(dp(activity, 6), 0, 0, 0);
            dots.addView(dot, params);
        }
        dots.setPadding(0, dp(activity, 4), 0, dp(activity, 4));
        return dots;
    }

    private static Button primaryButton(Activity activity, String label, Runnable action) {
        Button button = baseButton(activity, label);
        button.setTextSize(17);
        button.setTextColor(Color.WHITE);
        button.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        button.setBackground(ripple(TEAL, dp(activity, 26),
                Color.argb(48, 255, 255, 255)));
        button.setOnClickListener(v -> action.run());
        return button;
    }

    private static Button secondaryButton(Activity activity, String label, Runnable action) {
        Button button = baseButton(activity, label);
        button.setTextSize(17);
        button.setTextColor(isDarkTheme() ? IOS_BLUE_DARK : IOS_BLUE_LIGHT);
        button.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        int fill = isDarkTheme() ? Ui.SURFACE_2 : Color.rgb(0xEF, 0xF1, 0xF4);
        button.setBackground(ripple(fill, dp(activity, 26),
                isDarkTheme() ? Color.argb(36, 255, 255, 255) : Color.argb(24, 0, 0, 0)));
        button.setOnClickListener(v -> action.run());
        return button;
    }

    private static Button quietButton(Activity activity, String label, Runnable action) {
        Button button = baseButton(activity, label);
        button.setTextSize(16);
        button.setTextColor(Ui.MUTED);
        button.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        button.setBackgroundColor(Color.TRANSPARENT);
        button.setOnClickListener(v -> action.run());
        return button;
    }

    private static Button baseButton(Activity activity, String label) {
        Button button = new Button(Ui.dialogContext(activity));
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
        // Clip the ripple to the capsule instead of its rectangular bounds.
        return new RippleDrawable(ColorStateList.valueOf(rippleColor),
                Ui.rounded(color, radius), Ui.rounded(Color.WHITE, radius));
    }

    private static boolean isDarkTheme() {
        return Color.luminance(Ui.SURFACE) < 0.5f;
    }

    private static LinearLayout.LayoutParams topParams(Activity activity, int top) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, dp(activity, top), 0, 0);
        return params;
    }

    private static LinearLayout.LayoutParams buttonParams(Activity activity, int top) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, 52));
        params.setMargins(0, dp(activity, top), 0, 0);
        return params;
    }

    private static void openUrl(Activity activity, String url) {
        try {
            activity.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (android.content.ActivityNotFoundException ignored) {
            // No browser installed; nothing useful to show for this hidden flow.
        }
    }

    private static GradientDrawable topRounded(int color, int radius) {
        GradientDrawable drawable = Ui.rounded(color, 0);
        drawable.setCornerRadii(new float[]{radius, radius, radius, radius, 0, 0, 0, 0});
        return drawable;
    }

    private static int navigationBottom(Context context) {
        int id = context.getResources().getIdentifier(
                "navigation_bar_height", "dimen", "android");
        return id > 0 ? context.getResources().getDimensionPixelSize(id) : 0;
    }

    private static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    /**
     * Sheet root that supports drag-to-dismiss. Vertical drags starting on the
     * handle area, or at the top of the active scroll view, move the sheet down;
     * releasing past the threshold dismisses it.
     */
    @android.annotation.SuppressLint("ClickableViewAccessibility")
    private static final class DragSheet extends FrameLayout {
        private Dialog dialog;
        private ScrollView activeScroll;
        private final int touchSlop;
        private final int dragZone;
        private float downX;
        private float downY;
        private float downRawY;
        private boolean tracking;
        private boolean dragging;

        DragSheet(Context context) {
            super(context);
            touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
            dragZone = dp(context, 74);
        }

        void setDialog(Dialog value) {
            dialog = value;
        }

        void setActiveScroll(ScrollView value) {
            activeScroll = value;
        }

        private boolean canStartDrag(float y) {
            if (y <= dragZone) return true;
            return activeScroll == null || activeScroll.getScrollY() <= 0;
        }

        @Override public boolean onInterceptTouchEvent(MotionEvent event) {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downX = event.getX();
                    downY = event.getY();
                    downRawY = event.getRawY();
                    dragging = false;
                    tracking = canStartDrag(downY);
                    return false;
                case MotionEvent.ACTION_MOVE:
                    if (!tracking) return false;
                    float dy = event.getRawY() - downRawY;
                    float dx = event.getX() - downX;
                    if (!dragging && dy > touchSlop && dy > Math.abs(dx) * 1.2f) {
                        dragging = true;
                        return true;
                    }
                    return dragging;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (!dragging) {
                        tracking = false;
                        return false;
                    }
                    return true;
                default:
                    return dragging;
            }
        }

        @Override public boolean onTouchEvent(MotionEvent event) {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downX = event.getX();
                    downY = event.getY();
                    downRawY = event.getRawY();
                    tracking = canStartDrag(downY);
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (dragging) {
                        setTranslationY(Math.max(0f, event.getRawY() - downRawY));
                        return true;
                    }
                    if (tracking) {
                        float dy = event.getRawY() - downRawY;
                        float dx = event.getX() - downX;
                        if (dy > touchSlop && dy > Math.abs(dx) * 1.2f) {
                            dragging = true;
                            setTranslationY(Math.max(0f, dy));
                        }
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                    if (dragging) {
                        finishDrag(event.getRawY() - downRawY);
                        return true;
                    }
                    tracking = false;
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    if (dragging) {
                        animate().translationY(0f).setDuration(180L).start();
                    }
                    dragging = false;
                    tracking = false;
                    return true;
                default:
                    return true;
            }
        }

        private void finishDrag(float distance) {
            dragging = false;
            tracking = false;
            float threshold = Math.max(dp(getContext(), 96), getHeight() * 0.22f);
            if (distance > threshold) {
                final Dialog target = dialog;
                animate().translationY(getHeight()).setDuration(180L)
                        .withEndAction(() -> {
                            if (target != null) target.dismiss();
                        }).start();
            } else {
                animate().translationY(0f).setDuration(180L).start();
            }
        }
    }
}

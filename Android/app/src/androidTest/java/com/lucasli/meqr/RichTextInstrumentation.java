package com.lucasli.meqr;

import android.app.Activity;
import android.app.Instrumentation;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.os.Bundle;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Device-side validation for the share-card rich-text feature.
 *
 * <p>Runs on the emulator through the debug test APK. It checks the runs model
 * round-trip, the WYSIWYG editor span operations, legacy plain-text compatibility,
 * and exports the styled test card as 3:4 and 16:9 PNGs under
 * {@code Android/data/com.lucasli.meqr/files/sharecard-test/}.</p>
 */
public final class RichTextInstrumentation extends Instrumentation {

    @Override
    public void onCreate(Bundle arguments) {
        super.onCreate(arguments);
        start();
    }

    @Override
    public void onStart() {
        Bundle result = new Bundle();
        try {
            runOnMainSync(this::verifyEditor);
            verifyDraftStore();
            File output = exportTestCards();
            result.putString("stream", "Rich text: model, editor, legacy and exports passed\n"
                    + "output=" + output.getAbsolutePath() + "\n");
            finish(Activity.RESULT_OK, result);
        } catch (Throwable failure) {
            result.putString("stream", "FAIL: " + android.util.Log.getStackTraceString(failure));
            finish(Activity.RESULT_CANCELED, result);
        }
    }

    private void verifyEditor() {
        RichText initial = RichText.plain("Lucas", true);
        RichEditText field = new RichEditText(getTargetContext());
        AtomicReference<RichText> latest = new AtomicReference<>();
        RichTextEditor editor = new RichTextEditor(getTargetContext(), field, initial, true,
                (source, value) -> latest.set(value));

        field.setSelection(0, 2);
        editor.toggleItalic();
        editor.toggleUnderline();
        editor.applyColor("#EE1166");
        editor.adjustSize(RichText.SCALE_STEP);

        RichText styled = editor.getRichText();
        check(styled.plainText().equals("Lucas"), "Editor changed the text");
        RichText.Run first = styled.getRuns().get(0);
        check(first.t.equals("Lu"), "Selection style was not limited to the selected range: " + first.t);
        check(first.b, "Bold selection lost");
        check(first.i, "Italic selection lost");
        check(first.u, "Underline selection lost");
        check(first.c.equals("#EE1166"), "Colour selection lost: " + first.c);
        check(Math.abs(first.s - 1.1f) < 0.001f, "Size selection lost: " + first.s);

        // A collapsed caret inherits the style under it, and the next inserted
        // character must keep bold + italic + underline + colour + size.
        field.setSelection(1);
        field.getText().insert(1, "X");
        RichText afterTyping = editor.getRichText();
        check(afterTyping.plainText().equals("LXucas"), "Typed text missing");
        RichText.Run inserted = runAt(afterTyping, 1);
        check(inserted != null && inserted.b && inserted.i && inserted.u,
                "New input did not inherit the caret decoration");
        check(inserted != null && inserted.c.equals("#EE1166"),
                "New input did not inherit the caret colour");
        check(inserted != null && Math.abs(inserted.s - 1.1f) < 0.001f,
                "New input did not inherit the caret size");

        // Deletions must also notify the persistence layer.
        field.getText().delete(1, 2);
        check(latest.get() != null && latest.get().plainText().equals("Lucas"),
                "Deletion was not propagated to the rich-text listener");

        // The field itself must be WYSIWYG, not a plain-text mirror.
        check(field.getText() instanceof android.text.Spanned, "EditText is not spannable");
        android.text.style.StyleSpan[] fieldSpans = field.getText().getSpans(
                0, field.length(), android.text.style.StyleSpan.class);
        StringBuilder spanDebug = new StringBuilder();
        for (android.text.style.StyleSpan span : fieldSpans) {
            spanDebug.append('[').append(field.getText().getSpanStart(span)).append(',')
                    .append(field.getText().getSpanEnd(span)).append(':')
                    .append(span.getStyle()).append(']');
        }
        StringBuilder runDebug = new StringBuilder();
        for (RichText.Run run : latest.get().getRuns()) {
            runDebug.append('[').append(run.t).append(':').append(run.b).append(']');
        }
        check(fieldSpans.length >= 1,
                "EditText lost its bold span; spans=" + spanDebug + " runs=" + runDebug);
        check(latest.get() != null, "Editor never notified its listener");
    }

    private void verifyDraftStore() throws Exception {
        ShareCardState state = new ShareCardState(getTargetContext());
        String id = "rt-draft-test";
        RichText value = RichText.fromStored(new org.json.JSONArray(
                "[{\"t\":\"A\",\"b\":1,\"i\":0,\"u\":1,\"c\":\"#EE1166\",\"s\":1.2}]"), false);
        state.saveRichText(id, "name", value);
        RichText matching = state.loadRichText(id, "name", RichText.plain("A", true));
        check(matching.plainText().equals("A"), "Rich draft text was not restored");
        check(matching.getRuns().get(0).b && matching.getRuns().get(0).u,
                "Rich draft decoration was not restored");
        check(matching.getRuns().get(0).c.equals("#EE1166"),
                "Rich draft colour was not restored");
        check(Math.abs(matching.getRuns().get(0).s - 1.2f) < 0.001f,
                "Rich draft size was not restored");
        RichText stale = state.loadRichText(id, "name", RichText.plain("B", true));
        check(stale.plainText().equals("B"), "Stale rich draft was not rejected");
        state.clearRichText(id, "name");
        check(state.loadRichText(id, "name", RichText.plain("C", true)).plainText().equals("C"),
                "Cleared rich draft still overrides the card");
    }

    private File exportTestCards() throws Exception {
        File external = getTargetContext().getExternalFilesDir(null);
        File dir = new File(external == null ? getTargetContext().getFilesDir() : external,
                "sharecard-test");
        if (!dir.isDirectory() && !dir.mkdirs()) throw new java.io.IOException("Cannot create " + dir);
        File avatar = new File(dir, "rt-avatar.png");
        writeAvatar(avatar);

        MeQrProfile profile = new MeQrProfile();
        profile.backgroundColor = "#E8F4F2";
        profile.avatarPath = avatar.getAbsolutePath();
        List<RichText.Run> nameRuns = new ArrayList<>();
        nameRuns.add(new RichText.Run("测试卡", true, false, false, "#EE1166", 1.15f));
        nameRuns.add(new RichText.Run(" Lucas", true, true, true, "#1E88E5", 1.3f));
        nameRuns.add(new RichText.Run(" ♪", false, false, false, RichText.AUTO_COLOR, 1f));
        profile.setRichName(new RichText(nameRuns));

        List<RichText.Run> bioRuns = new ArrayList<>();
        bioRuns.add(new RichText.Run("摄影 / 旅行 / 音游\n", false, false, false,
                RichText.AUTO_COLOR, 1f));
        bioRuns.add(new RichText.Run("Project Sekai", true, true, true, "#8E24AA", 1.2f));
        bioRuns.add(new RichText.Run(" 🎧 欢迎扩列", false, false, false, "#43A047", 1.1f));
        profile.setRichSubtitle(new RichText(bioRuns));
        java.util.Collections.addAll(profile.tags, "测试", "MeQR", "Project Sekai");

        MeQrItem item = new MeQrItem();
        item.platform = "qq";
        item.qrContent = "https://meqrcode.cn";

        verifyRunsJson(profile);

        for (ShareCardRenderer.Aspect aspect : new ShareCardRenderer.Aspect[]{
                ShareCardRenderer.Aspect.PORTRAIT_34,
                ShareCardRenderer.Aspect.LANDSCAPE_169}) {
            ShareCardRenderer.ShareCardConfig config = new ShareCardRenderer.ShareCardConfig();
            config.aspect = aspect;
            config.surface = ShareCardRenderer.Surface.WHITE;
            config.background = ShareCardRenderer.Background.GRADIENT;
            config.showTags = true;
            config.showPlatformName = true;
            Bitmap bitmap = ShareCardRenderer.render(profile, item, config);
            try {
                check(bitmap.getWidth() == aspect.width && bitmap.getHeight() == aspect.height,
                        "Wrong canvas size for " + aspect);
                verifyQr(bitmap, item.qrContent);
                File target = new File(dir, "rt-" + aspect.name() + ".png");
                try (FileOutputStream stream = new FileOutputStream(target)) {
                    if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)) {
                        throw new java.io.IOException("PNG write failed");
                    }
                }
            } finally {
                bitmap.recycle();
            }
        }

        JSONObject report = new JSONObject();
        report.put("name", profile.richName().toJsonArray());
        report.put("subtitle", profile.richSubtitle().toJsonArray());
        try (java.io.FileWriter writer = new java.io.FileWriter(
                new File(dir, "rt-runs.json"), java.nio.charset.StandardCharsets.UTF_8)) {
            writer.write(report.toString(2));
        }

        // Legacy plain-text cards must still serialize as strings and render on the
        // untouched pre-rich code path.
        MeQrProfile legacy = new MeQrProfile();
        legacy.name = "旧卡片 · Legacy";
        legacy.subtitle = "纯文本简介\n第二行";
        JSONObject legacyJson = legacy.toJson();
        check(legacyJson.opt("name") instanceof String, "Legacy name was not written as a string");
        check(legacyJson.opt("subtitle") instanceof String, "Legacy bio was not written as a string");
        ShareCardRenderer.ShareCardConfig legacyConfig = new ShareCardRenderer.ShareCardConfig();
        legacyConfig.aspect = ShareCardRenderer.Aspect.PORTRAIT_34;
        Bitmap legacyBitmap = ShareCardRenderer.render(legacy, item, legacyConfig);
        try {
            check(legacyBitmap.getWidth() == ShareCardRenderer.Aspect.PORTRAIT_34.width,
                    "Legacy render failed");
            File target = new File(dir, "rt-legacy-PORTRAIT_34.png");
            try (FileOutputStream stream = new FileOutputStream(target)) {
                check(legacyBitmap.compress(Bitmap.CompressFormat.PNG, 100, stream),
                        "Legacy PNG write failed");
            }
        } finally {
            legacyBitmap.recycle();
        }

        return dir;
    }

    private void verifyRunsJson(MeQrProfile profile) throws Exception {
        JSONObject json = profile.toJson();
        Object rawName = json.opt("name");
        Object rawBio = json.opt("subtitle");
        check(rawName instanceof JSONArray, "Rich name was not written as a runs array");
        check(rawBio instanceof JSONArray, "Rich bio was not written as a runs array");
        assertFullRunFields((JSONArray) rawName);
        assertFullRunFields((JSONArray) rawBio);

        MeQrProfile restored = MeQrProfile.fromJson(json);
        check(restored.hasRichName(), "Name runs did not survive JSON round-trip");
        check(restored.hasRichSubtitle(), "Bio runs did not survive JSON round-trip");
        check(restored.richName().plainText().equals(profile.name), "Name text changed in round-trip");
        check(restored.richSubtitle().plainText().equals(profile.subtitle), "Bio text changed in round-trip");
        RichText.Run expected = profile.richName().getRuns().get(1);
        RichText.Run actual = restored.richName().getRuns().get(1);
        check(expected.b == actual.b && expected.i == actual.i && expected.u == actual.u,
                "Run decoration flags changed in round-trip");
        check(expected.c.equals(actual.c), "Run colour changed in round-trip");
        check(Math.abs(expected.s - actual.s) < 0.001f, "Run size changed in round-trip");
    }

    private static void assertFullRunFields(JSONArray runs) {
        for (int index = 0; index < runs.length(); index++) {
            JSONObject run = runs.optJSONObject(index);
            check(run != null, "Run is not an object");
            check(run.has("t") && run.has("b") && run.has("i") && run.has("u")
                    && run.has("c") && run.has("s"), "Run is missing fields: " + run);
        }
    }

    private static RichText.Run runAt(RichText value, int index) {
        int offset = 0;
        for (RichText.Run run : value.getRuns()) {
            int end = offset + run.t.length();
            if (index >= offset && index < end) return run;
            offset = end;
        }
        return null;
    }

    private static void verifyQr(Bitmap bitmap, String expected) throws Exception {
        int[] pixels = new int[bitmap.getWidth() * bitmap.getHeight()];
        bitmap.getPixels(pixels, 0, bitmap.getWidth(), 0, 0, bitmap.getWidth(), bitmap.getHeight());
        com.google.zxing.BinaryBitmap binary = new com.google.zxing.BinaryBitmap(
                new com.google.zxing.common.HybridBinarizer(
                        new com.google.zxing.RGBLuminanceSource(bitmap.getWidth(),
                                bitmap.getHeight(), pixels)));
        String decoded = new com.google.zxing.qrcode.QRCodeReader().decode(binary).getText();
        check(expected.equals(decoded), "QR round trip failed");
    }

    private static void writeAvatar(File target) throws Exception {
        Bitmap bitmap = Bitmap.createBitmap(320, 320, Bitmap.Config.ARGB_8888);
        try {
            Canvas canvas = new Canvas(bitmap);
            Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            paint.setShader(new LinearGradient(0, 0, 320, 320,
                    0xFFA9DCD6, 0xFFEE1166, Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, 320, 320, paint);
            paint.setShader(null);
            paint.setColor(Color.argb(220, 255, 255, 255));
            canvas.drawCircle(160, 140, 78, paint);
            paint.setColor(Color.argb(200, 30, 30, 30));
            canvas.drawRect(90, 225, 230, 255, paint);
            try (FileOutputStream stream = new FileOutputStream(target)) {
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream), "Avatar write failed");
            }
        } finally {
            bitmap.recycle();
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}

package com.lucasli.meqr;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.inspector.WindowInspector;
import android.widget.SeekBar;
import android.widget.TextView;
import org.json.JSONObject;
import java.util.Arrays;
import java.util.Collections;

public final class ReleaseParityInstrumentation extends Instrumentation {
    private Activity activity;

    @Override public void onCreate(Bundle arguments) { super.onCreate(arguments); start(); }

    @Override public void onStart() {
        Bundle result = new Bundle();
        try {
            check(getTargetContext().getPackageName().endsWith(".releasecheck"), "Isolated package required");
            try (java.io.InputStream input = getTargetContext().getAssets().open("tags-v1.json");
                 java.io.ByteArrayOutputStream output = new java.io.ByteArrayOutputStream()) {
                byte[] buffer = new byte[8192];
                int count;
                while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
                RemoteTagCatalog.install(output.toByteArray(), RemoteTagCatalog.Source.BUNDLED);
            }
            modelChecks();
            new I18n(getTargetContext()).setLanguageMode(I18n.ZH_HANS);
            getTargetContext().getSharedPreferences("settings", 0).edit()
                    .putString("legal_ack_version", "2026-09-16").putBoolean("android_profile_v1", true).commit();
            java.text.SimpleDateFormat format = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.ROOT);
            format.setTimeZone(java.util.TimeZone.getTimeZone("Asia/Shanghai"));
            String today = format.format(new java.util.Date());
            getTargetContext().getSharedPreferences("activity", 0).edit()
                    .putString("local.day", today).putString("local.month", today.substring(0, 7)).commit();
            activity = startActivitySync(new Intent().setClassName(getTargetContext(), "com.lucasli.meqr.MainActivity")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            waitForIdleSync();
            onMain(() -> {
                invoke("showEditor", new Class<?>[]{MeQrProfile.class}, new Object[]{null});
                invoke("appendTag", new Class<?>[]{String.class}, new Object[]{"世界计划"});
                View toggle = find(null, "白底 世界计划");
                check(toggle != null, "White style control exists");
                toggle.performClick();
                check(OrdinaryTagStyle.isWhite(profile(), "世界计划"), "White style changes model");
                check(profile().tagColors("世界计划").length == 6, "White style preserves preset segments");
                invoke("showTagColorEditor", new Class<?>[]{String.class}, new Object[]{"世界计划"});
                check(find("世界计划", null) != null, "Color editor remains available");
            });
            waitForIdleSync();
            onMain(() -> find("取消", null).performClick());
            onMain(() -> {
                MeQrProfile glass = new MeQrProfile();
                glass.template = "rhodes"; glass.cardGlassEnabled = true; glass.cardOpacity = .65f;
                invoke("showEditor", new Class<?>[]{MeQrProfile.class}, new Object[]{glass});
                SeekBar strength = (SeekBar) find(null, "磨砂强度");
                check(strength != null && strength.isShown(), "Independent strength slider exists");
                strength.setProgress(0);
                check(profile().resolvedCardGlassStrength() == 0 && profile().cardOpacity == .65f, "Strength independent of opacity");
                strength.setProgress(20);
                check(profile().resolvedCardGlassStrength() == 1, "Slider reaches full strength");
                for (int index = 0; index < 15; index++)
                    invoke("appendTag", new Class<?>[]{String.class}, new Object[]{"Limit " + index});
                check(profile().tags.size() == 15, "UI accepts fifteen tags");
                invoke("appendTag", new Class<?>[]{String.class}, new Object[]{"Limit overflow"});
                check(profile().tags.size() == 15, "UI rejects sixteenth tag");
            });
            result.putString("stream", "PASS: ordinary white style, first non-white ink, offline kind, JSON/sync round trips, CP/CB fixed styles, white fill, glass strength/opacity, legacy defaults, UI controls and 15-tag limit\n");
            finish(Activity.RESULT_OK, result);
        } catch (Throwable failure) {
            result.putString("stream", android.util.Log.getStackTraceString(failure));
            finish(Activity.RESULT_CANCELED, result);
        } finally {
            if (activity != null) runOnMainSync(activity::finish);
        }
    }

    private void modelChecks() throws Exception {
        check(MeQrProfile.MAX_TAGS == 15, "Fifteen tag limit");
        MeQrProfile maximum = new MeQrProfile();
        for (int index = 0; index < 15; index++) maximum.tags.add("Saved tag " + index);
        check(MeQrProfile.fromJson(maximum.toJson()).tags.size() == 15, "JSON restores fifteen tags");
        maximum.tags.add("Overflow");
        check(MeQrProfile.fromJson(maximum.toJson()).tags.size() == 15, "JSON restore caps overflow");
        MeQrProfile profile = new MeQrProfile();
        profile.name = "Release fixture";
        for (String tag : Arrays.asList("世界计划", "Wonderlands×Showtime", "maimai")) {
            profile.tags.add(tag);
            TagReference reference = new TagReference(tag); reference.appearance = "white";
            profile.tagReferences.add(reference);
        }
        check(OrdinaryTagStyle.textColor(profile, "世界计划", profile.tagColors("世界计划")) == 0xFF39C5BB, "Work representative color");
        check(OrdinaryTagStyle.textColor(profile, "maimai", new int[]{Color.WHITE, Color.WHITE, 0xFF32C5FF}) == 0xFF32C5FF, "Skip consecutive whites");
        check(OrdinaryTagStyle.textColor(profile, "maimai", new int[]{Color.WHITE}) != Color.WHITE, "Readable all-white fallback");
        profile.referenceFor("maimai").catalogID = "offline-missing";
        check(OrdinaryTagStyle.textColor(profile, "maimai", new int[]{Color.WHITE, 0xFF32C5FF}) == 0xFF32C5FF, "Offline kind snapshot");
        profile.cardGlassEnabled = true; profile.cardGlassStrength = .8f;
        MeQrProfile restored = MeQrProfile.fromJson(profile.toJson());
        check(restored.tags.size() == 3 && OrdinaryTagStyle.isWhite(restored, "世界计划"), "JSON retains white");
        check(restored.resolvedCardGlassStrength() == .8f, "JSON retains strength");
        JSONObject document = ProfileSyncClient.document(profile, Collections.emptyMap());
        MeQrProfile synced = new ProfileSyncClient(getTargetContext()).apply(
                new JSONObject().put("document", document), new MeQrProfile(), "unused");
        check(OrdinaryTagStyle.isWhite(synced, "世界计划"), "iOS-compatible appearance survives sync");
        check("work".equals(synced.referenceFor("maimai").catalogKind), "Sync retains offline kind");
        check(ProfileSyncClient.same(document, ProfileSyncClient.document(synced, Collections.emptyMap())), "Sync DTO round trip");
        JSONObject legacy = profile.toJson(); legacy.remove("cardGlassStrength");
        check(MeQrProfile.fromJson(legacy).resolvedCardGlassStrength() == .5f, "Legacy glass default");
        profile.cardGlassStrength = Float.NaN;
        check(profile.resolvedCardGlassStrength() == .5f, "Invalid strength fallback");
        MeQrProfile pair = new MeQrProfile();
        pair.tags.addAll(Arrays.asList("星乃一歌", "天马咲希"));
        check(pair.combineTags("星乃一歌", "天马咲希", TagPair.CP, I18n.ZH_HANS), "CP creation");
        String name = pair.tags.get(0); pair.referenceFor(name).appearance = "white";
        check(!OrdinaryTagStyle.isWhite(pair, name), "CP stays filled");
        pair.referenceFor(name).pairing = pair.tagPair(name).withKind(TagPair.CB);
        pair.referenceFor(name).appearance = "filled";
        check(OrdinaryTagStyle.isWhite(pair, name), "CB stays white");
        Bitmap bitmap = Bitmap.createBitmap(100, 30, Bitmap.Config.ARGB_8888);
        TagSegmentDrawable background = new TagSegmentDrawable(new int[]{Color.RED, Color.BLUE}, 15, 2);
        background.setBounds(0, 0, 100, 30); background.draw(new Canvas(bitmap));
        check(bitmap.getPixel(50, 15) == Color.WHITE && bitmap.getPixel(25, 0) == Color.RED, "Opaque white with colored border");
        bitmap.recycle();
        for (String template : Arrays.asList("standard", "rhodes")) {
            restored.template = template;
            Bitmap card = CardRenderer.render(restored, new I18n(getTargetContext()), 360);
            check(card.getWidth() == 360, "Production renderer handles white tags");
            java.io.File output = new java.io.File(getTargetContext().getExternalFilesDir(null), "white-" + template + ".png");
            try (java.io.FileOutputStream stream = new java.io.FileOutputStream(output)) {
                card.compress(Bitmap.CompressFormat.PNG, 100, stream);
            }
            card.recycle();
        }
    }

    private MeQrProfile profile() {
        try {
            java.lang.reflect.Field field = MainActivity.class.getDeclaredField("editSession"); field.setAccessible(true);
            Object session = field.get(activity);
            java.lang.reflect.Field profile = session.getClass().getDeclaredField("profile"); profile.setAccessible(true);
            return (MeQrProfile) profile.get(session);
        } catch (Exception error) { throw new RuntimeException(error); }
    }

    private void invoke(String method, Class<?>[] types, Object[] arguments) {
        try {
            java.lang.reflect.Method target = MainActivity.class.getDeclaredMethod(method, types);
            target.setAccessible(true); target.invoke(activity, arguments);
        } catch (Exception error) { throw new RuntimeException(error); }
    }

    private View find(String text, String description) {
        java.util.List<View> roots = WindowInspector.getGlobalWindowViews();
        for (int index = roots.size() - 1; index >= 0; index--) {
            View root = roots.get(index);
            View found = find(root, text, description);
            if (found != null) return found;
        }
        return null;
    }

    private void onMain(Runnable action) {
        Throwable[] failure = {null};
        runOnMainSync(() -> { try { action.run(); } catch (Throwable error) { failure[0] = error; } });
        if (failure[0] != null) throw new AssertionError(failure[0]);
    }

    private View find(View view, String text, String description) {
        if (text != null && view instanceof TextView && text.contentEquals(((TextView) view).getText())) return view;
        if (description != null && view.getContentDescription() != null && description.contentEquals(view.getContentDescription())) return view;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int index = 0; index < group.getChildCount(); index++) {
                View found = find(group.getChildAt(index), text, description);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}

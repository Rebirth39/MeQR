package com.lucasli.meqr;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inspector.WindowInspector;
import android.widget.ImageView;
import android.widget.LinearLayout;
import java.io.File;
import java.io.FileOutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

public final class SettingsIconsInstrumentation extends Instrumentation {
    private Activity activity;

    @Override public void onCreate(Bundle arguments) { super.onCreate(arguments); start(); }

    @Override public void onStart() {
        Bundle result = new Bundle();
        try {
            check(getTargetContext().getPackageName().endsWith(".settingscheck"), "Isolated package required");
            new I18n(getTargetContext()).setLanguageMode(I18n.ZH_HANS);
            getTargetContext().getSharedPreferences("settings", 0).edit()
                    .putString("legal_ack_version", "2026-09-16").putBoolean("android_profile_v1", true).commit();
            SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT);
            format.setTimeZone(TimeZone.getTimeZone("Asia/Shanghai"));
            String today = format.format(new Date());
            getTargetContext().getSharedPreferences("activity", 0).edit()
                    .putString("local.day", today).putString("local.month", today.substring(0, 7)).commit();
            activity = startActivitySync(new Intent().setClassName(getTargetContext(), MainActivity.class.getName())
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            waitForIdleSync();
            for (boolean dark : new boolean[]{false, true}) {
                Throwable[] failure = {null};
                runOnMainSync(() -> {
                    try {
                        java.lang.reflect.Method theme = MainActivity.class.getDeclaredMethod("setDarkTheme", boolean.class);
                        theme.setAccessible(true);
                        theme.invoke(activity, dark);
                        java.lang.reflect.Method settings = MainActivity.class.getDeclaredMethod("showSettings");
                        settings.setAccessible(true);
                        settings.invoke(activity);
                    } catch (Throwable error) { failure[0] = error; }
                });
                check(failure[0] == null, "Settings opens: " + failure[0]);
                waitForIdleSync();
                runOnMainSync(() -> {
                    try {
                        int rows = 0;
                        for (View root : WindowInspector.getGlobalWindowViews()) rows += checkRows(root);
                        check(rows == 11, "All eleven settings rows render icons, found " + rows);
                    } catch (Throwable error) { failure[0] = error; }
                });
                check(failure[0] == null, "Rendered settings icons: " + failure[0]);
                getUiAutomation().waitForIdle(400, 4000);
                Bitmap screenshot = getUiAutomation().takeScreenshot();
                check(screenshot != null, "Settings screenshot available");
                try (FileOutputStream output = new FileOutputStream(new File(getTargetContext().getExternalFilesDir(null),
                        dark ? "settings-dark.png" : "settings-light.png"))) {
                    screenshot.compress(Bitmap.CompressFormat.PNG, 100, output);
                } finally { screenshot.recycle(); }
                sendKeyDownUpSync(KeyEvent.KEYCODE_BACK);
                waitForIdleSync();
            }
            result.putString("stream", "PASS: all 11 real settings rows have nonempty rendered icons in light and dark themes\n");
            finish(Activity.RESULT_OK, result);
        } catch (Throwable failure) {
            result.putString("stream", android.util.Log.getStackTraceString(failure));
            finish(Activity.RESULT_CANCELED, result);
        } finally {
            if (activity != null) runOnMainSync(activity::finish);
        }
    }

    private int checkRows(View view) {
        if (!(view instanceof ViewGroup)) return 0;
        ViewGroup group = (ViewGroup) view;
        if (group instanceof LinearLayout && group.isClickable() && group.getChildCount() == 3
                && group.getChildAt(0) instanceof ImageView) {
            Drawable icon = ((ImageView) group.getChildAt(0)).getDrawable();
            check(icon != null, "Settings row has a drawable");
            Rect bounds = new Rect(icon.getBounds());
            Bitmap bitmap = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888);
            icon.setBounds(0, 0, 48, 48);
            icon.draw(new Canvas(bitmap));
            icon.setBounds(bounds);
            int painted = 0;
            for (int vertical = 0; vertical < 48; vertical++)
                for (int horizontal = 0; horizontal < 48; horizontal++)
                    if ((bitmap.getPixel(horizontal, vertical) >>> 24) != 0) painted++;
            bitmap.recycle();
            check(painted > 20, "Settings icon paints visible pixels");
            return 1;
        }
        int rows = 0;
        for (int index = 0; index < group.getChildCount(); index++) rows += checkRows(group.getChildAt(index));
        return rows;
    }

    private void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}

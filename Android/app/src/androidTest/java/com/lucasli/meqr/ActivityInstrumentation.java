package com.lucasli.meqr;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.view.inspector.WindowInspector;
import android.widget.TextView;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class ActivityInstrumentation extends Instrumentation {
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    @Override public void onCreate(Bundle arguments) {
        super.onCreate(arguments);
        start();
    }

    @Override public void onStart() {
        Bundle result = new Bundle();
        try {
            check(getTargetContext().getPackageName().endsWith(".activitycheck"), "Isolated package required");
            SharedPreferences state = getTargetContext().getSharedPreferences("activity-test-state", 0);
            state.edit().clear().commit();
            MockTransport mock = new MockTransport();
            long[] now = {1792458000000L};
            ActivityReporter reporter = new ActivityReporter(state, mock, () -> now[0]);
            reporter.report(Collections.emptyList());
            check(mock.paths.size() == 2, "First open must report automatically");
            check("2026-10-20".equals(state.getString("local.day", "")), "Cache only acknowledged day");
            reporter.report(Collections.emptyList());
            check(mock.paths.size() == 2, "Same day must not send again");
            now[0] += 86400000L;
            mock.day = "2026-10-21";
            reporter.report(Collections.emptyList());
            check(mock.localBodies.size() == 2 && !mock.localBodies.get(1).getBoolean("countMonth"), "Next day must not add another monthly count");
            List<JSONObject> bindings = Arrays.asList(
                    ProfileSyncClient.json("profileId", "first", "token", "secret"),
                    ProfileSyncClient.json("profileId", "first", "token", "secret"));
            mock.failNext = true;
            reporter.report(bindings);
            check(!state.contains("sync.day.first"), "Failed response cannot mark success");
            reporter.report(bindings);
            check("2026-10-21".equals(state.getString("sync.day.first", "")), "Retry must accept server ACK");
            int requestCount = mock.paths.size();
            reporter.report(bindings);
            check(mock.paths.size() == requestCount, "Sync cache must suppress same-day request");
            check(!state.contains("sync.month.first"), "Synced clients must not track month state");
            mock.wrongReply = true;
            reporter.report(Collections.singletonList(ProfileSyncClient.json("profileId", "invalid", "token", "secret")));
            check(!state.contains("sync.day.invalid"), "Invalid ACK must not mark success");
            checkNoConsentUI();
            result.putString("stream", "PASS: automatic first-open reporting, anonymous payload, daily/monthly flags, sync daily-only cache, failed ACK retry, duplicate bindings, invalid ACK, no statistics authorization dialog\n");
            finish(Activity.RESULT_OK, result);
        } catch (Throwable failure) {
            result.putString("stream", android.util.Log.getStackTraceString(failure));
            finish(Activity.RESULT_CANCELED, result);
        }
    }

    private void checkNoConsentUI() throws Exception {
        getTargetContext().getSharedPreferences("settings", 0).edit()
                .putString("legal_ack_version", "2026-09-16")
                .putBoolean("android_profile_v1", true).commit();
        java.text.SimpleDateFormat format = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.ROOT);
        format.setTimeZone(java.util.TimeZone.getTimeZone("Asia/Shanghai"));
        String today = format.format(new java.util.Date());
        getTargetContext().getSharedPreferences("activity", 0).edit()
                .putString("local.day", today).putString("local.month", today.substring(0, 7)).commit();
        Activity activity = startActivitySync(new Intent().setClassName(getTargetContext(), "com.lucasli.meqr.MainActivity")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        SystemClock.sleep(1200);
        runOnMainSync(() -> {
            for (String title : Arrays.asList("使用统计说明", "使用統計說明", "Usage statistics", "利用統計について")) {
                check(findText(title) == null, "Must not show a statistics authorization dialog");
            }
        });
        runOnMainSync(activity::finish);
    }

    private TextView findText(String text) {
        for (View root : WindowInspector.getGlobalWindowViews()) {
            TextView found = findText(root, text);
            if (found != null) return found;
        }
        return null;
    }

    private TextView findText(View view, String text) {
        if (view instanceof TextView && text.contentEquals(((TextView) view).getText())) return (TextView) view;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int index = 0; index < group.getChildCount(); index++) {
                TextView found = findText(group.getChildAt(index), text);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static final class MockTransport implements ActivityReporter.Transport {
        final List<String> paths = new ArrayList<>();
        final List<JSONObject> localBodies = new ArrayList<>();
        String day = "2026-10-20";
        boolean failNext;
        boolean wrongReply;

        @Override public JSONObject request(String path, String token, JSONObject body) throws Exception {
            paths.add(path);
            if (failNext) {
                failNext = false;
                throw new java.io.IOException("Test response loss");
            }
            if ("activity-period".equals(path)) {
                check(token == null && body == null, "Anonymous period must not include identity");
                return ProfileSyncClient.json("day", day, "month", day.substring(0, 7));
            }
            if ("activity".equals(path)) {
                check(token == null && body.length() == 3 && body.has("day") && body.has("countDay") && body.has("countMonth"), "Anonymous payload must contain only period and count flags");
                localBodies.add(body);
            } else {
                check("secret".equals(token) && body.length() == 0, "Sync report must only use existing auth");
            }
            return ProfileSyncClient.json("day", day, "month", day.substring(0, 7), "acknowledged", !wrongReply,
                    "scope", "activity".equals(path) ? "local_installations" : "sync_profiles",
                    "dayCounted", body.optBoolean("countDay"), "monthCounted", body.optBoolean("countMonth"));
        }
    }
}

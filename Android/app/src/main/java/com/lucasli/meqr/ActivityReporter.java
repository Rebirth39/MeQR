package com.lucasli.meqr;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONObject;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TimeZone;
import java.util.concurrent.atomic.AtomicBoolean;

final class ActivityReporter {
    private static final AtomicBoolean IN_FLIGHT = new AtomicBoolean();

    interface Transport {
        JSONObject request(String path, String token, JSONObject body) throws Exception;
    }

    interface Clock {
        long now();
    }

    private final SharedPreferences state;
    private final Transport transport;
    private final Clock clock;

    ActivityReporter(SharedPreferences state, Transport transport, Clock clock) {
        this.state = state;
        this.transport = transport;
        this.clock = clock;
    }

    static void schedule(Context context, List<String> profileIDs) {
        Context app = context.getApplicationContext();
        if (!IN_FLIGHT.compareAndSet(false, true)) return;
        List<String> snapshot = new ArrayList<>(profileIDs);
        new Thread(() -> {
            try {
                ProfileSyncClient client = new ProfileSyncClient(app);
                List<JSONObject> bindings = new ArrayList<>();
                for (String profileID : snapshot) {
                    JSONObject binding = client.secret(profileID);
                    if (binding != null) bindings.add(binding);
                }
                ActivityReporter reporter = new ActivityReporter(app.getSharedPreferences("activity", Context.MODE_PRIVATE),
                        (path, token, body) -> client.api(path, body == null ? "GET" : "POST", token, body),
                        System::currentTimeMillis);
                reporter.report(bindings);
            } catch (Exception ignored) {
            } finally {
                IN_FLIGHT.set(false);
            }
        }, "meqr-activity").start();
    }

    void report(List<JSONObject> bindings) {
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT);
        format.setTimeZone(TimeZone.getTimeZone("Asia/Shanghai"));
        String today = format.format(new Date(clock.now()));
        if (bindings.isEmpty()) {
            if (today.equals(state.getString("local.day", ""))
                    && today.substring(0, 7).equals(state.getString("local.month", ""))) return;
            try {
                JSONObject period = transport.request("activity-period", null, null);
                String day = period.getString("day"), month = period.getString("month");
                if (day.length() != 10 || !month.equals(day.substring(0, 7))) return;
                boolean countDay = !day.equals(state.getString("local.day", ""));
                boolean countMonth = !month.equals(state.getString("local.month", ""));
                if (!countDay && !countMonth) return;
                JSONObject body = ProfileSyncClient.json(
                        "day", day, "countDay", countDay, "countMonth", countMonth);
                String scope = "local_installations";
                if (BuildConfig.BETA_BUILD) {
                    body.put("beta", true);
                    scope = "beta_installations";
                }
                JSONObject reply = transport.request("activity", null, body);
                if (!reply.optBoolean("acknowledged") || !scope.equals(reply.optString("scope"))
                        || !day.equals(reply.optString("day")) || !month.equals(reply.optString("month"))
                        || !(reply.opt("dayCounted") instanceof Boolean) || !(reply.opt("monthCounted") instanceof Boolean)
                        || reply.getBoolean("dayCounted") != countDay || reply.getBoolean("monthCounted") != countMonth) return;
                SharedPreferences.Editor editor = state.edit();
                if (countDay) editor.putString("local.day", day);
                if (countMonth) editor.putString("local.month", month);
                editor.apply();
            } catch (Exception ignored) {
            }
        } else {
            Set<String> visited = new HashSet<>();
            for (JSONObject binding : bindings) {
                try {
                    String profileID = binding.getString("profileId"), key = "sync.day." + profileID;
                    if (!visited.add(profileID) || today.equals(state.getString(key, ""))) continue;
                    JSONObject reply = transport.request("profiles/" + profileID + "/activity",
                            binding.getString("token"), new JSONObject());
                    String serverDay = reply.optString("day");
                    if (reply.optBoolean("acknowledged") && "sync_profiles".equals(reply.optString("scope"))
                            && serverDay.length() == 10) state.edit().putString(key, serverDay).apply();
                } catch (Exception ignored) {
                }
            }
        }
    }
}

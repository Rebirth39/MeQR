package com.lucasli.meqr;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.os.Build;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Small, private, append-only usage log for troubleshooting.
 *
 * <p>Only event names and short technical details belong here. Never pass names,
 * QR contents, tag names, user-entered URLs, support codes, or ticket text.</p>
 */
final class AppLog {
    private static final String DIRECTORY = "logs";
    private static final String FILE_NAME = "events.log";
    private static final int MAX_LINES = 300;
    private static final long MAX_BYTES = 64L * 1024L;
    private static final int MAX_DETAIL_CHARS = 160;
    private static final Object LOCK = new Object();

    private AppLog() {
    }

    static File file(Context context) {
        File directory = new File(context.getFilesDir(), DIRECTORY);
        if (!directory.exists()) directory.mkdirs();
        File file = new File(directory, FILE_NAME);
        if (!file.exists()) {
            try {
                file.createNewFile();
            } catch (IOException ignored) {
                // The log is best-effort; a missing file simply means no log is attached.
            }
        }
        return file;
    }

    /** Stable copy of the current log, so a concurrent append cannot change its length. */
    static File snapshot(Context context) {
        synchronized (LOCK) {
            File source = file(context);
            File temporary = null;
            try {
                temporary = File.createTempFile("meqr-log-", ".txt", context.getCacheDir());
                try (InputStream input = new FileInputStream(source);
                     OutputStream output = new FileOutputStream(temporary)) {
                    byte[] buffer = new byte[16 * 1024];
                    int count;
                    while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
                }
                return temporary;
            } catch (Exception ignored) {
                if (temporary != null && !temporary.delete()) temporary.deleteOnExit();
                return null;
            }
        }
    }

    static void appLaunch(Context context) {
        String version = "";
        try {
            PackageInfo info = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
            version = info.versionName == null ? "" : info.versionName;
        } catch (Exception ignored) {
        }
        event(context, "app_launch", version + " SDK " + Build.VERSION.SDK_INT);
    }

    static void event(Context context, String event) {
        event(context, event, "");
    }

    static void event(Context context, String event, String detail) {
        if (context == null || event == null || event.isEmpty()) return;
        String cleanDetail = clean(detail);
        String line = Instant.now().toString() + "\t" + clean(event)
                + (cleanDetail.isEmpty() ? "" : "\t" + cleanDetail);
        synchronized (LOCK) {
            File file = file(context);
            try {
                try (Writer writer = new OutputStreamWriter(
                        new FileOutputStream(file, true), StandardCharsets.UTF_8)) {
                    writer.write(line);
                    writer.write("\n");
                }
                trimIfNeeded(file);
            } catch (Exception ignored) {
                // Usage logging must never affect the user flow.
            }
        }
    }

    private static String clean(String value) {
        if (value == null) return "";
        StringBuilder result = new StringBuilder(Math.min(value.length(), MAX_DETAIL_CHARS));
        for (int index = 0; index < value.length() && result.length() < MAX_DETAIL_CHARS; index++) {
            char character = value.charAt(index);
            result.append(character == '\t' || character == '\r' || character == '\n'
                    || Character.isISOControl(character) ? ' ' : character);
        }
        return result.toString().trim();
    }

    private static void trimIfNeeded(File file) throws IOException {
        if (file.length() <= MAX_BYTES && countLines(file) <= MAX_LINES) return;
        Deque<String> lines = new ArrayDeque<>();
        try (BufferedReader reader = Files.newBufferedReader(file.toPath(), StandardCharsets.UTF_8)) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isEmpty()) continue;
                lines.addLast(line);
            }
        }
        while (lines.size() > MAX_LINES) lines.removeFirst();
        long bytes = 0;
        for (String line : lines) bytes += line.getBytes(StandardCharsets.UTF_8).length + 1;
        while (!lines.isEmpty() && bytes > MAX_BYTES) {
            bytes -= lines.removeFirst().getBytes(StandardCharsets.UTF_8).length + 1;
        }
        File temporary = new File(file.getParentFile(), FILE_NAME + ".tmp");
        try (BufferedWriter writer = Files.newBufferedWriter(temporary.toPath(), StandardCharsets.UTF_8)) {
            for (String line : lines) {
                writer.write(line);
                writer.newLine();
            }
        }
        try {
            Files.move(temporary.toPath(), file.toPath(),
                    StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException atomicFailure) {
            Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static int countLines(File file) throws IOException {
        int count = 0;
        try (BufferedReader reader = Files.newBufferedReader(file.toPath(), StandardCharsets.UTF_8)) {
            while (reader.readLine() != null) count++;
        }
        return count;
    }
}

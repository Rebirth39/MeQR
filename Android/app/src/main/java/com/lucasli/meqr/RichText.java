package com.lucasli.meqr;

import android.graphics.Color;
import android.text.SpannableString;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;
import android.text.style.UnderlineSpan;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Selection-level rich text for the share-card name and bio fields.
 *
 * <p>The wire format is the shared runs array from the rich-text spec:</p>
 *
 * <pre>{@code
 * [{"t":"文本","b":0,"i":0,"u":0,"c":"#EE1166","s":1.0}]
 * }</pre>
 *
 * <p>{@code t} is the text (may contain {@code \n}); {@code b/i/u} are 0 or 1;
 * {@code c} is an optional App-only hex colour ({@code ""} means "follow the
 * renderer's base colour"); {@code s} is an App-only size multiplier clamped to
 * {@link #MIN_SCALE}..{@link #MAX_SCALE}. Missing fields fall back to
 * {@code 0/0/0/""/1.0}, unknown fields are ignored, and invalid JSON falls back to
 * the legacy plain string.</p>
 *
 * <p>Android always writes {@code b}, {@code i}, {@code u}, {@code c} and {@code s}
 * for every run so iOS, Android and the web reader see the same object shape.</p>
 */
public final class RichText {

    /** Smallest supported size multiplier. */
    public static final float MIN_SCALE = 0.8f;

    /** Largest supported size multiplier. */
    public static final float MAX_SCALE = 1.5f;

    /** Size picker step. */
    public static final float SCALE_STEP = 0.1f;

    /** Stored colour value meaning "use the field's base colour". */
    public static final String AUTO_COLOR = "";

    private static final float EPSILON = 0.001f;

    /** One styled span of text. */
    public static final class Run {
        public String t = "";
        public boolean b;
        public boolean i;
        public boolean u;
        public String c = AUTO_COLOR;
        public float s = 1f;

        public Run() {
        }

        public Run(String text, boolean bold, boolean italic, boolean underline,
                   String color, float scale) {
            t = text == null ? "" : text;
            b = bold;
            i = italic;
            u = underline;
            c = normalizeColor(color);
            s = clampScale(scale);
        }

        public Run copy() {
            return new Run(t, b, i, u, c, s);
        }

        /** True when two runs can be merged without changing rendering. */
        boolean sameStyle(Run other) {
            return other != null
                    && b == other.b
                    && i == other.i
                    && u == other.u
                    && c.equals(other.c)
                    && Math.abs(s - other.s) < EPSILON;
        }

        /** Serializes every field, including the App-only colour and size. */
        public JSONObject toJson() throws JSONException {
            JSONObject object = new JSONObject();
            object.put("t", t);
            object.put("b", b ? 1 : 0);
            object.put("i", i ? 1 : 0);
            object.put("u", u ? 1 : 0);
            object.put("c", c);
            // Avoid float binary tails such as 1.149999976158142 in the shared JSON.
            object.put("s", Math.round((double) s * 100d) / 100d);
            return object;
        }

        static Run fromJson(JSONObject object) {
            if (object == null) return null;
            String text = object.optString("t", "");
            boolean bold = object.optInt("b", 0) != 0 || object.optBoolean("b", false);
            boolean italic = object.optInt("i", 0) != 0 || object.optBoolean("i", false);
            boolean underline = object.optInt("u", 0) != 0 || object.optBoolean("u", false);
            String color = object.optString("c", AUTO_COLOR);
            float scale = (float) object.optDouble("s", 1d);
            return new Run(text, bold, italic, underline, color, scale);
        }
    }

    private final List<Run> runs = new ArrayList<>();

    public RichText() {
    }

    public RichText(List<Run> source) {
        if (source != null) {
            for (Run run : source) {
                if (run != null && !run.t.isEmpty()) runs.add(run.copy());
            }
        }
        normalize();
    }

    /** Creates a single-run value. */
    public static RichText plain(String text) {
        return plain(text, false);
    }

    /** Creates a single-run value with an explicit bold default. */
    public static RichText plain(String text, boolean bold) {
        RichText value = new RichText();
        if (text != null && !text.isEmpty()) {
            value.runs.add(new Run(text, bold, false, false, AUTO_COLOR, 1f));
        }
        return value;
    }

    /**
     * Parses a stored field value. A JSON array becomes runs; a legacy string
     * becomes a single run; malformed JSON starting with {@code '['} also falls
     * back to the string content instead of throwing.
     */
    public static RichText fromStored(Object raw, boolean defaultBold) {
        if (raw instanceof JSONArray) {
            try {
                return fromJsonArray((JSONArray) raw);
            } catch (RuntimeException ignored) {
                return new RichText();
            }
        }
        if (raw instanceof String) {
            String value = (String) raw;
            String trimmed = value.trim();
            if (trimmed.startsWith("[")) {
                try {
                    return fromJsonArray(new JSONArray(trimmed));
                } catch (JSONException | RuntimeException ignored) {
                    return plain(value, defaultBold);
                }
            }
            return plain(value, defaultBold);
        }
        return new RichText();
    }

    /** Parses a runs array using the documented per-field fallbacks. */
    public static RichText fromJsonArray(JSONArray array) {
        List<Run> parsed = new ArrayList<>();
        if (array != null) {
            for (int index = 0; index < array.length(); index++) {
                JSONObject object = array.optJSONObject(index);
                if (object == null) continue;
                Run run = Run.fromJson(object);
                if (run != null && !run.t.isEmpty()) parsed.add(run);
            }
        }
        if (parsed.isEmpty() && array != null && array.length() == 0) {
            return new RichText();
        }
        RichText value = new RichText(parsed);
        return value;
    }

    /** Serializes the value as the shared runs array. */
    public JSONArray toJsonArray() {
        JSONArray array = new JSONArray();
        for (Run run : runs) {
            try {
                array.put(run.toJson());
            } catch (JSONException ignored) {
                // All fields are finite and non-null; skip defensively.
            }
        }
        return array;
    }

    /** @return unmodifiable view of the runs */
    public List<Run> getRuns() {
        return Collections.unmodifiableList(runs);
    }

    public boolean isEmpty() {
        return plainText().isEmpty();
    }

    public String plainText() {
        StringBuilder value = new StringBuilder();
        for (Run run : runs) value.append(run.t);
        return value.toString();
    }

    /**
     * True when this value carries styling other than the field's implicit
     * default (the name is bold by default, the bio is regular). This keeps
     * plain text stored as the legacy string so old installs still read it.
     */
    public boolean hasCustomStyling(boolean defaultBold) {
        for (Run run : runs) {
            if (run.b != defaultBold || run.i || run.u
                    || !run.c.isEmpty() || Math.abs(run.s - 1f) > EPSILON) {
                return true;
            }
        }
        return false;
    }

    public RichText copy() {
        return new RichText(runs);
    }

    /** Returns a copy with leading/trailing whitespace removed, preserving spans. */
    public RichText trimmed() {
        String plain = plainText();
        int start = 0;
        int end = plain.length();
        while (start < end && Character.isWhitespace(plain.charAt(start))) start++;
        while (end > start && Character.isWhitespace(plain.charAt(end - 1))) end--;
        if (start == 0 && end == plain.length()) return copy();
        List<Run> trimmed = new ArrayList<>();
        int offset = 0;
        for (Run run : runs) {
            int runStart = offset;
            int runEnd = offset + run.t.length();
            offset = runEnd;
            int from = Math.max(start, runStart);
            int to = Math.min(end, runEnd);
            if (to <= from) continue;
            String text = run.t.substring(from - runStart, to - runStart);
            trimmed.add(new Run(text, run.b, run.i, run.u, run.c, run.s));
        }
        return new RichText(trimmed);
    }

    /** Converts to the WYSIWYG span model used by the editor. */
    public SpannableString toSpannable() {
        SpannableStringBuilder builder = new SpannableStringBuilder();
        for (Run run : runs) {
            int start = builder.length();
            builder.append(run.t);
            int end = builder.length();
            if (end <= start) continue;
            if (run.b) builder.setSpan(new StyleSpan(android.graphics.Typeface.BOLD),
                    start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            if (run.i) builder.setSpan(new StyleSpan(android.graphics.Typeface.ITALIC),
                    start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            if (run.u) builder.setSpan(new UnderlineSpan(),
                    start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            int color = parseColor(run.c);
            if (color != Color.TRANSPARENT) {
                builder.setSpan(new ForegroundColorSpan(color),
                        start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            if (Math.abs(run.s - 1f) > EPSILON) {
                builder.setSpan(new RelativeSizeSpan(run.s),
                        start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
        }
        return new SpannableString(builder);
    }

    /**
     * Reads the effective style of every character. Used after the user edits
     * spans in an {@code EditText}; adjacent equal characters are merged into
     * runs so the persisted array stays compact.
     */
    public static RichText fromSpannable(CharSequence text) {
        if (text == null || text.length() == 0) return new RichText();
        Spanned spanned = text instanceof Spanned
                ? (Spanned) text : new SpannableString(text.toString());
        List<Run> result = new ArrayList<>();
        Run current = null;
        StringBuilder buffer = new StringBuilder();
        int length = text.length();
        // 只在样式区间边界查询，避免逐字符扫描全部 span。
        for (int index = 0; index < length;) {
            int end = spanned.nextSpanTransition(index, length, Object.class);
            Run next = new Run("", hasStyle(spanned, index, android.graphics.Typeface.BOLD),
                    hasStyle(spanned, index, android.graphics.Typeface.ITALIC),
                    spanned.getSpans(index, index + 1, UnderlineSpan.class).length > 0,
                    colorAt(spanned, index), scaleAt(spanned, index));
            if (current == null || !current.sameStyle(next)) {
                if (current != null) { current.t = buffer.toString(); result.add(current); }
                current = next;
                buffer.setLength(0);
            }
            buffer.append(text, index, end);
            index = end;
        }
        if (current != null) { current.t = buffer.toString(); result.add(current); }
        return new RichText(result);
    }

    /** Normalizes a user colour to upper-case {@code #RRGGBB}/{@code #AARRGGBB} or "". */
    public static String normalizeColor(String value) {
        if (value == null) return AUTO_COLOR;
        String trimmed = value.trim();
        if (trimmed.isEmpty() || "auto".equalsIgnoreCase(trimmed)
                || "none".equalsIgnoreCase(trimmed)) {
            return AUTO_COLOR;
        }
        try {
            return formatColor(Color.parseColor(trimmed));
        } catch (IllegalArgumentException ignored) {
            return AUTO_COLOR;
        }
    }

    /** Clamps a size multiplier to the documented range. */
    public static float clampScale(float value) {
        if (!Float.isFinite(value)) return 1f;
        return Math.max(MIN_SCALE, Math.min(MAX_SCALE, value));
    }

    /** Rounds a size multiplier to the 0.1 picker step, then clamps it. */
    public static float stepScale(float value) {
        return clampScale(Math.round(value * 10f) / 10f);
    }

    /** Formats opaque colours as #RRGGBB to match the cross-platform spec. */
    public static String formatColor(int color) {
        int alpha = Color.alpha(color);
        if (alpha == 255) return String.format(Locale.US, "#%06X", color & 0xFFFFFF);
        return String.format(Locale.US, "#%08X", color);
    }

    private static int parseColor(String value) {
        if (value == null || value.trim().isEmpty()) return Color.TRANSPARENT;
        try {
            return Color.parseColor(value.trim());
        } catch (IllegalArgumentException ignored) {
            return Color.TRANSPARENT;
        }
    }

    private static boolean hasStyle(Spanned text, int index, int style) {
        StyleSpan[] spans = text.getSpans(index, index + 1, StyleSpan.class);
        for (StyleSpan span : spans) {
            if ((span.getStyle() & style) != 0) return true;
        }
        return false;
    }

    private static String colorAt(Spanned text, int index) {
        ForegroundColorSpan[] spans = text.getSpans(index, index + 1, ForegroundColorSpan.class);
        if (spans.length == 0) return AUTO_COLOR;
        return formatColor(spans[spans.length - 1].getForegroundColor());
    }

    private static float scaleAt(Spanned text, int index) {
        RelativeSizeSpan[] spans = text.getSpans(index, index + 1, RelativeSizeSpan.class);
        float scale = 1f;
        for (RelativeSizeSpan span : spans) scale *= span.getSizeChange();
        return clampScale(scale);
    }

    /** Merges adjacent equal runs and drops empty ones. */
    private void normalize() {
        List<Run> merged = new ArrayList<>();
        for (Run run : runs) {
            if (run == null || run.t.isEmpty()) continue;
            if (!merged.isEmpty() && merged.get(merged.size() - 1).sameStyle(run)) {
                merged.get(merged.size() - 1).t += run.t;
            } else {
                merged.add(run);
            }
        }
        runs.clear();
        runs.addAll(merged);
    }
}

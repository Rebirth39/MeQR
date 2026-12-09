package com.lucasli.meqr;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.Spanned;
import android.text.TextWatcher;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;
import android.text.style.UnderlineSpan;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.BaseInputConnection;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Selection-level rich-text toolbar for one name/bio {@link EditText}.
 *
 * <p>The field is the source of truth: styles are applied as real Android spans so
 * the user sees the final weight, slant, underline, colour and relative size while
 * typing. {@link #getRichText()} converts those spans back into the shared runs
 * model for persistence.</p>
 *
 * <p>With no selection, style changes become the "pending" style at the caret and
 * apply to the next inserted characters; with a selection they apply immediately.
 * The toolbar always reflects the selection (all-bold selection highlights B).</p>
 */
final class RichTextEditor {

    /** Called after the user changed text or styling. */
    interface Listener {
        void onRichTextChanged(RichTextEditor editor, RichText value);
    }

    /** Eight App-side colours from the spec; the first is also the neutral ink. */
    static final String[] COLORS = {
            "#191919", "#EE1166", "#F57C00", "#FDD835",
            "#43A047", "#1E88E5", "#8E24AA", "#FFFFFF"
    };

    private final EditText field;
    private final boolean defaultBold;
    private final Listener listener;
    private final I18n i18n;
    private final LinearLayout toolbar;
    private final TextView boldButton;
    private final TextView italicButton;
    private final TextView underlineButton;
    private final TextView sizeValue;
    private final TextView sizeDown;
    private final TextView sizeUp;
    private final List<View> swatches = new ArrayList<>();
    private View autoColorSwatch;

    private boolean suppress;
    private int insertedStart = -1;
    private int insertedCount;

    private boolean pendingBold;
    private boolean pendingItalic;
    private boolean pendingUnderline;
    private String pendingColor = RichText.AUTO_COLOR;
    private float pendingScale = 1f;

    RichTextEditor(Context context, EditText field, RichText initial, boolean defaultBold,
                   Listener listener) {
        if (field == null) throw new NullPointerException("field");
        this.field = field;
        this.defaultBold = defaultBold;
        this.listener = listener;
        this.i18n = new I18n(context);
        this.pendingBold = defaultBold;

        toolbar = new LinearLayout(context);
        toolbar.setOrientation(LinearLayout.VERTICAL);
        toolbar.setPadding(0, 0, 0, dp(context, 2));

        LinearLayout styleRow = new LinearLayout(context);
        styleRow.setOrientation(LinearLayout.HORIZONTAL);
        styleRow.setGravity(Gravity.CENTER_VERTICAL);

        boldButton = toolButton(context, "B", Typeface.DEFAULT_BOLD, 0);
        italicButton = toolButton(context, "I", Typeface.DEFAULT, Typeface.ITALIC);
        underlineButton = toolButton(context, "U", Typeface.DEFAULT, 0);
        boldButton.setContentDescription(i18n.t("richTextBold"));
        italicButton.setContentDescription(i18n.t("richTextItalic"));
        underlineButton.setContentDescription(i18n.t("richTextUnderline"));
        underlineButton.setPaintFlags(underlineButton.getPaintFlags() | android.graphics.Paint.UNDERLINE_TEXT_FLAG);
        boldButton.setOnClickListener(view -> toggleBold());
        italicButton.setOnClickListener(view -> toggleItalic());
        underlineButton.setOnClickListener(view -> toggleUnderline());
        styleRow.addView(boldButton, new LinearLayout.LayoutParams(dp(context, 40), dp(context, 38)));
        styleRow.addView(italicButton, new LinearLayout.LayoutParams(dp(context, 40), dp(context, 38)));
        styleRow.addView(underlineButton, new LinearLayout.LayoutParams(dp(context, 40), dp(context, 38)));

        toolbar.addView(styleRow);
        styleRow = new LinearLayout(context);
        styleRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView sizeLabel = Ui.text(context, i18n.t("richTextFontSize"), Ui.MUTED, 12);
        LinearLayout.LayoutParams sizeLabelParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        sizeLabelParams.setMargins(dp(context, 10), 0, dp(context, 2), 0);
        styleRow.addView(sizeLabel, sizeLabelParams);

        sizeDown = toolButton(context, "−", Typeface.DEFAULT_BOLD, 0);
        sizeUp = toolButton(context, "＋", Typeface.DEFAULT_BOLD, 0);
        sizeDown.setContentDescription(i18n.t("richTextFontSizeDecrease"));
        sizeUp.setContentDescription(i18n.t("richTextFontSizeIncrease"));
        sizeDown.setOnClickListener(view -> adjustSize(-RichText.SCALE_STEP));
        sizeUp.setOnClickListener(view -> adjustSize(RichText.SCALE_STEP));
        styleRow.addView(sizeDown, new LinearLayout.LayoutParams(dp(context, 36), dp(context, 38)));
        sizeValue = Ui.boldText(context, "1.0×", Ui.TEXT, 12);
        sizeValue.setGravity(Gravity.CENTER);
        sizeValue.setSingleLine(true);
        styleRow.addView(sizeValue, new LinearLayout.LayoutParams(dp(context, 46), dp(context, 38)));
        styleRow.addView(sizeUp, new LinearLayout.LayoutParams(dp(context, 36), dp(context, 38)));

        toolbar.addView(styleRow);

        // 色块一行，320dp 窄屏放不下的设备允许横向滑动
        android.widget.HorizontalScrollView colorScroll = new android.widget.HorizontalScrollView(context);
        colorScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout colorRow = new LinearLayout(context);
        colorRow.setGravity(Gravity.CENTER_VERTICAL);
        colorScroll.addView(colorRow);
        toolbar.addView(colorScroll);
        for (int index=-1; index<COLORS.length; index++) {
            final String color=index<0 ? RichText.AUTO_COLOR : COLORS[index];
            TextView swatch=Ui.boldText(context, "", Ui.TEXT, 17);
            swatch.setGravity(Gravity.CENTER);
            swatch.setClickable(true);
            swatch.setFocusable(true);
            swatch.setOnClickListener(view -> applyColor(color));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(context,30),dp(context,30));
            params.setMargins(0, dp(context,4), dp(context,8), dp(context,4));
            colorRow.addView(swatch, params);
            if(index<0) autoColorSwatch=swatch;
            else swatches.add(swatch);
        }

        if (field instanceof RichEditText) {
            ((RichEditText) field).setSelectionChangedListener(() -> {
                if (suppress) return;
                syncPendingFromCursor();
                updateToolbar();
            });
        }
        field.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence value, int start, int count, int after) { }

            @Override public void onTextChanged(CharSequence value, int start, int before, int count) {
                if (suppress) return;
                insertedStart = start;
                insertedCount = count;
            }

            @Override public void afterTextChanged(Editable value) {
                if (suppress) return;
                boolean composing = BaseInputConnection.getComposingSpanStart(value) >= 0;
                if (!composing && insertedCount > 0 && insertedStart >= 0) {
                    applyPendingToRange(insertedStart, insertedStart + insertedCount);
                }
                insertedStart = -1;
                insertedCount = 0;
                if (composing) return;
                syncPendingFromCursor();
                updateToolbar();
                // Deletions report count == 0 but still change the persisted runs.
                notifyChanged();
            }
        });

        setRichText(initial == null ? RichText.plain("", defaultBold) : initial);
    }

    View toolbar() {
        return toolbar;
    }

    EditText field() {
        return field;
    }

    /** Replaces the editor content without notifying the listener. */
    void setRichText(RichText value) {
        suppress = true;
        try {
            RichText safe = value == null ? RichText.plain("", defaultBold) : value;
            field.setText(safe.toSpannable(), TextView.BufferType.SPANNABLE);
            field.setSelection(field.length());
            syncPendingFromCursor();
            updateToolbar();
        } finally {
            suppress = false;
        }
    }

    RichText getRichText() {
        return RichText.fromSpannable(field.getText());
    }

    void toggleBold() {

        int start = field.getSelectionStart();
        int end = field.getSelectionEnd();
        if (start < 0 || end < 0) return;
        int from = Math.min(start, end);
        int to = Math.max(start, end);
        if (from == to) {
            pendingBold = !pendingBold;
            refreshOnly();
            return;
        }
        boolean all = allStyled(from, to, Typeface.BOLD);
        setBoldRange(from, to, !all);
        syncPendingFromCursor();
        updateToolbar();
        notifyChanged();
    }

    void toggleItalic() {

        int start = field.getSelectionStart();
        int end = field.getSelectionEnd();
        if (start < 0 || end < 0) return;
        int from = Math.min(start, end);
        int to = Math.max(start, end);
        if (from == to) {
            pendingItalic = !pendingItalic;
            refreshOnly();
            return;
        }
        boolean all = allStyled(from, to, Typeface.ITALIC);
        setItalicRange(from, to, !all);
        syncPendingFromCursor();
        updateToolbar();
        notifyChanged();
    }

    void toggleUnderline() {

        int start = field.getSelectionStart();
        int end = field.getSelectionEnd();
        if (start < 0 || end < 0) return;
        int from = Math.min(start, end);
        int to = Math.max(start, end);
        if (from == to) {
            pendingUnderline = !pendingUnderline;
            refreshOnly();
            return;
        }
        boolean all = allUnderlined(from, to);
        setUnderlineRange(from, to, !all);
        syncPendingFromCursor();
        updateToolbar();
        notifyChanged();
    }

    void applyColor(String color) {

        String normalized = RichText.normalizeColor(color);
        int start = field.getSelectionStart();
        int end = field.getSelectionEnd();
        if (start < 0 || end < 0) return;
        int from = Math.min(start, end);
        int to = Math.max(start, end);
        if (from == to) {
            pendingColor = normalized;
            refreshOnly();
            return;
        }
        setColorRange(from, to, normalized);
        syncPendingFromCursor();
        updateToolbar();
        notifyChanged();
    }

    /** Applies a size delta to the selection (per character) or to the caret style. */
    void adjustSize(float delta) {

        int start = field.getSelectionStart();
        int end = field.getSelectionEnd();
        if (start < 0 || end < 0) return;
        int from = Math.min(start, end);
        int to = Math.max(start, end);
        if (from == to) {
            pendingScale = RichText.stepScale(RichText.clampScale(pendingScale + delta));
            refreshOnly();
            return;
        }
        List<int[]> ranges = new ArrayList<>();
        List<Float> targets = new ArrayList<>();
        int runStart = from;
        float currentTarget = targetScale(scaleAt(from), delta);
        for (int index = from + 1; index <= to; index++) {
            float target = index == to ? Float.NaN : targetScale(scaleAt(index), delta);
            if (index == to || Math.abs(target - currentTarget) > 0.001f) {
                ranges.add(new int[]{runStart, index});
                targets.add(currentTarget);
                runStart = index;
                currentTarget = target;
            }
        }
        removeSizeRange(from, to);
        Editable text = field.getText();
        for (int index = 0; index < ranges.size(); index++) {
            int[] range = ranges.get(index);
            float target = targets.get(index);
            if (Math.abs(target - 1f) > 0.001f && range[1] > range[0]) {
                text.setSpan(new RelativeSizeSpan(target), range[0], range[1],
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
        }
        syncPendingFromCursor();
        updateToolbar();
        notifyChanged();
    }

    private void applyPendingToRange(int start, int end) {
        if (start < 0 || end > field.length() || start >= end) return;
        setBoldRange(start, end, pendingBold);
        setItalicRange(start, end, pendingItalic);
        setUnderlineRange(start, end, pendingUnderline);
        setColorRange(start, end, pendingColor);
        removeSizeRange(start, end);
        float scale = Float.isNaN(pendingScale) ? 1f : pendingScale;
        if (Math.abs(scale - 1f) > 0.001f) {
            field.getText().setSpan(new RelativeSizeSpan(scale), start, end,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
    }

    private void refreshOnly() {
        updateToolbar();
        notifyChanged();
    }

    private void notifyChanged() {
        if (listener != null && !suppress) listener.onRichTextChanged(this, getRichText());
    }

    private void syncPendingFromCursor() {
        int start = field.getSelectionStart();
        int end = field.getSelectionEnd();
        if (start < 0 || end < 0) return;
        int from = Math.min(start, end);
        int to = Math.max(start, end);
        if (field.length() == 0) {
            pendingBold = defaultBold;
            pendingItalic = false;
            pendingUnderline = false;
            pendingColor = RichText.AUTO_COLOR;
            pendingScale = 1f;
            return;
        }
        if (from == to) {
            StyleState state = styleAtCursor();
            pendingBold = state.b;
            pendingItalic = state.i;
            pendingUnderline = state.u;
            pendingColor = state.color;
            pendingScale = state.scale;
            return;
        }
        pendingBold = allStyled(from, to, Typeface.BOLD);
        pendingItalic = allStyled(from, to, Typeface.ITALIC);
        pendingUnderline = allUnderlined(from, to);
        String color = uniformColor(from, to);
        pendingColor = color == null ? RichText.AUTO_COLOR : color;
        float scale = uniformScale(from, to);
        // 混合字号时保留选区最后一个字符的字号作为待应用值；保存 NaN 会让
        // 替换输入走 removeSizeRange 后不再设置字号，文字回落到 1.0。
        pendingScale = Float.isNaN(scale) ? scaleAt(Math.max(from, to - 1)) : scale;
    }

    private StyleState styleAtCursor() {
        StyleState state = new StyleState();
        state.b = defaultBold;
        int length = field.length();
        if (length == 0) return state;
        int cursor = field.getSelectionStart();
        int index = cursor < length ? cursor : length - 1;
        state.b = hasStyle(index, Typeface.BOLD);
        state.i = hasStyle(index, Typeface.ITALIC);
        state.u = field.getText().getSpans(index, index + 1, UnderlineSpan.class).length > 0;
        state.color = colorAt(index);
        state.scale = scaleAt(index);
        return state;
    }

    private boolean hasStyle(int index, int style) {
        StyleSpan[] spans = field.getText().getSpans(index, index + 1, StyleSpan.class);
        for (StyleSpan span : spans) {
            if ((span.getStyle() & style) != 0) return true;
        }
        return false;
    }

    private String colorAt(int index) {
        ForegroundColorSpan[] spans = field.getText().getSpans(index, index + 1, ForegroundColorSpan.class);
        if (spans.length == 0) return RichText.AUTO_COLOR;
        return RichText.formatColor(spans[spans.length - 1].getForegroundColor());
    }

    private float scaleAt(int index) {
        RelativeSizeSpan[] spans = field.getText().getSpans(index, index + 1, RelativeSizeSpan.class);
        float scale = 1f;
        for (RelativeSizeSpan span : spans) scale *= span.getSizeChange();
        return RichText.clampScale(scale);
    }

    private boolean allStyled(int start, int end, int style) {
        for (int index = start; index < end; index++) {
            if (!hasStyle(index, style)) return false;
        }
        return true;
    }

    private boolean allUnderlined(int start, int end) {
        for (int index = start; index < end; index++) {
            if (field.getText().getSpans(index, index + 1, UnderlineSpan.class).length == 0) {
                return false;
            }
        }
        return true;
    }

    private String uniformColor(int start, int end) {
        String value = null;
        for (int index = start; index < end; index++) {
            String color = colorAt(index);
            if (color.isEmpty()) return null;
            if (value == null) value = color;
            else if (!value.equals(color)) return null;
        }
        return value;
    }

    private float uniformScale(int start, int end) {
        float value = Float.NaN;
        for (int index = start; index < end; index++) {
            float scale = scaleAt(index);
            if (Float.isNaN(value)) value = scale;
            else if (Math.abs(value - scale) > 0.001f) return Float.NaN;
        }
        return value;
    }

    private void setBoldRange(int start, int end, boolean enabled) {
        removeStyleRange(start, end, Typeface.BOLD);
        if (enabled) {
            field.getText().setSpan(new StyleSpan(Typeface.BOLD), start, end,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
    }

    private void setItalicRange(int start, int end, boolean enabled) {
        removeStyleRange(start, end, Typeface.ITALIC);
        if (enabled) {
            field.getText().setSpan(new StyleSpan(Typeface.ITALIC), start, end,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
    }

    private void setUnderlineRange(int start, int end, boolean enabled) {
        Editable text = field.getText();
        for (UnderlineSpan span : text.getSpans(start, end, UnderlineSpan.class)) {
            int spanStart = text.getSpanStart(span);
            int spanEnd = text.getSpanEnd(span);
            text.removeSpan(span);
            if (spanStart < start) {
                text.setSpan(new UnderlineSpan(), spanStart, start, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            if (spanEnd > end) {
                text.setSpan(new UnderlineSpan(), end, spanEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
        }
        if (enabled) {
            text.setSpan(new UnderlineSpan(), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
    }

    private void setColorRange(int start, int end, String color) {
        Editable text = field.getText();
        for (ForegroundColorSpan span : text.getSpans(start, end, ForegroundColorSpan.class)) {
            int spanStart = text.getSpanStart(span);
            int spanEnd = text.getSpanEnd(span);
            int value = span.getForegroundColor();
            text.removeSpan(span);
            if (spanStart < start) {
                text.setSpan(new ForegroundColorSpan(value), spanStart, start,
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            if (spanEnd > end) {
                text.setSpan(new ForegroundColorSpan(value), end, spanEnd,
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
        }
        int parsed = parseColor(color);
        if (parsed != Color.TRANSPARENT) {
            text.setSpan(new ForegroundColorSpan(parsed), start, end,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
    }

    private void removeSizeRange(int start, int end) {
        Editable text = field.getText();
        for (RelativeSizeSpan span : text.getSpans(start, end, RelativeSizeSpan.class)) {
            int spanStart = text.getSpanStart(span);
            int spanEnd = text.getSpanEnd(span);
            float value = span.getSizeChange();
            text.removeSpan(span);
            if (spanStart < start) {
                text.setSpan(new RelativeSizeSpan(value), spanStart, start,
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            if (spanEnd > end) {
                text.setSpan(new RelativeSizeSpan(value), end, spanEnd,
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
        }
    }

    private void removeStyleRange(int start, int end, int style) {
        Editable text = field.getText();
        for (StyleSpan span : text.getSpans(start, end, StyleSpan.class)) {
            if ((span.getStyle() & style) == 0) continue;
            int spanStart = text.getSpanStart(span);
            int spanEnd = text.getSpanEnd(span);
            int original = span.getStyle();
            int remaining = original & ~style;
            text.removeSpan(span);
            // Keep the original style outside the affected range, and keep only
            // the other style bits inside it. Re-adding only `remaining` outside
            // would silently un-bold the neighbouring characters.
            if (spanStart < start) {
                text.setSpan(new StyleSpan(original), spanStart, start,
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            if (spanEnd > end) {
                text.setSpan(new StyleSpan(original), end, spanEnd,
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            int insideStart = Math.max(spanStart, start);
            int insideEnd = Math.min(spanEnd, end);
            if (remaining != 0 && insideEnd > insideStart) {
                text.setSpan(new StyleSpan(remaining), insideStart, insideEnd,
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
        }
    }

    private void updateToolbar() {
        styleToggle(boldButton, pendingBold);
        styleToggle(italicButton, pendingItalic);
        styleToggle(underlineButton, pendingUnderline);
        sizeValue.setText(Float.isNaN(pendingScale)
                ? "—" : String.format(Locale.US, "%.1f×", pendingScale));

        int start = field.getSelectionStart();
        int end = field.getSelectionEnd();
        float min = pendingScale;
        float max = pendingScale;
        if (start >= 0 && end >= 0 && start != end) {
            int from = Math.min(start, end);
            int to = Math.max(start, end);
            min = Float.MAX_VALUE;
            max = -Float.MAX_VALUE;
            for (int index = from; index < to; index++) {
                float value = scaleAt(index);
                min = Math.min(min, value);
                max = Math.max(max, value);
            }
        }
        boolean canGrow = Float.isNaN(max) || max < RichText.MAX_SCALE - 0.001f;
        boolean canShrink = Float.isNaN(min) || min > RichText.MIN_SCALE + 0.001f;
        styleEnabled(sizeUp, canGrow);
        styleEnabled(sizeDown, canShrink);

        String normalized = RichText.normalizeColor(pendingColor);
        if (autoColorSwatch != null) {
            GradientDrawable drawable = new GradientDrawable();
            drawable.setShape(GradientDrawable.OVAL);
            drawable.setColor(Ui.SURFACE_2);
            drawable.setStroke(dp(field.getContext(), normalized.isEmpty() ? 3 : 1),
                    normalized.isEmpty() ? Ui.TEAL : Ui.BORDER);
            autoColorSwatch.setBackground(drawable);
            autoColorSwatch.setContentDescription(i18n.t("richTextColorDefault"));
            ((TextView)autoColorSwatch).setText("A");
        }
        for (int index = 0; index < swatches.size(); index++) {
            View swatch = swatches.get(index);
            boolean selected = RichText.normalizeColor(COLORS[index]).equals(normalized)
                    && !normalized.isEmpty();
            GradientDrawable drawable = new GradientDrawable();
            drawable.setShape(GradientDrawable.OVAL);
            drawable.setColor(parseColor(COLORS[index]));
            if (selected) {
                drawable.setStroke(dp(field.getContext(), 3), Ui.TEAL);
            } else {
                drawable.setStroke(dp(field.getContext(), 1), Ui.BORDER);
            }
            swatch.setBackground(drawable);
            swatch.setContentDescription(i18n.t("richTextColor") + " " + COLORS[index]);
            ((TextView) swatch).setText("");
        }
    }

    private void styleToggle(TextView button, boolean on) {
        button.setSelected(on);
        button.setTextColor(on ? Color.BLACK : Ui.MUTED);
        button.setBackground(Ui.rounded(on ? Ui.TEAL : Ui.SURFACE_2, dp(button.getContext(), 9),
                on ? Ui.TEAL : Ui.BORDER, dp(button.getContext(), 1)));
        button.setAlpha(1f);
    }

    private void styleEnabled(TextView button, boolean enabled) {
        button.setEnabled(enabled);
        button.setAlpha(enabled ? 1f : 0.35f);
    }

    private TextView toolButton(Context context, String label, Typeface typeface, int style) {
        TextView button = new TextView(context);
        button.setText(label);
        button.setTextSize(17);
        button.setTextColor(Ui.TEXT);
        button.setTypeface(typeface, style);
        button.setGravity(Gravity.CENTER);
        button.setClickable(true);
        button.setFocusable(true);
        button.setFocusableInTouchMode(false);
        button.setPadding(0, 0, 0, 0);
        return button;
    }

    private float targetScale(float current, float delta) {
        return RichText.stepScale(RichText.clampScale(current + delta));
    }

    private static int parseColor(String value) {
        if (value == null || value.trim().isEmpty()) return Color.TRANSPARENT;
        try {
            return Color.parseColor(value.trim());
        } catch (IllegalArgumentException ignored) {
            return Color.TRANSPARENT;
        }
    }

    private static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    private static final class StyleState {
        boolean b;
        boolean i;
        boolean u;
        String color = RichText.AUTO_COLOR;
        float scale = 1f;
    }
}

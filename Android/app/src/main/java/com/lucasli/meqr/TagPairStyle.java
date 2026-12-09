package com.lucasli.meqr;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.widget.TextView;

final class TagPairStyle {
    private static final int WHITE_BACKGROUND_SEPARATOR = 0xFF707070;

    static int[] backgroundColors(TagPair pair) {
        int[] colors = pair.colors();
        return pair.isCB() ? OrdinaryTagStyle.outlineColors(colors) : colors;
    }

    private static int[] textColors(TagPair pair) {
        return new int[]{memberInk(pair.left, pair.isCB()), pair.isCB() ? WHITE_BACKGROUND_SEPARATOR : Color.WHITE,
                memberInk(pair.right, pair.isCB())};
    }

    private static int memberInk(TagPair.Member member, boolean whiteBackground) {
        if (whiteBackground) return OrdinaryTagStyle.darkened(member.color(), 4.5, member.isCN());
        return member.isCN() ? new TagTextContrast(new int[]{member.color()}).foreground : Color.WHITE;
    }

    static void apply(TextView view, TagPair pair, String language) {
        String left = pair.leftName(language), right = pair.rightName(language);
        SpannableString label = new SpannableString(left + "&" + right);
        int[] colors = textColors(pair);
        label.setSpan(new ForegroundColorSpan(colors[0]), 0, left.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        label.setSpan(new ForegroundColorSpan(colors[1]), left.length(), left.length() + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        label.setSpan(new ForegroundColorSpan(colors[2]), left.length() + 1, label.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        view.setText(label);
        view.setTextColor(Color.WHITE);
        view.setShadowLayer(pair.isCB() ? 0 : view.getResources().getDisplayMetrics().density, 0, 0, 0x73000000);
        view.setContentDescription(pair.display(language) + " " + pair.kind);
    }

    static void draw(Canvas canvas, TagPair pair, String language, RectF bounds, Paint source, float density) {
        TagSegmentDrawable background = new TagSegmentDrawable(backgroundColors(pair), bounds.height() / 2, pair.isCB() ? 2 * density : 0);
        int save = canvas.save();
        canvas.translate(bounds.left, bounds.top);
        background.setBounds(0, 0, Math.round(bounds.width()), Math.round(bounds.height()));
        background.draw(canvas);
        Paint paint = new Paint(source);
        paint.setStyle(Paint.Style.FILL);
        paint.setTextAlign(Paint.Align.LEFT);
        if (!pair.isCB()) paint.setShadowLayer(density, 0, 0, 0x73000000);
        String[] parts = {pair.leftName(language), "&", pair.rightName(language)};
        int[] colors = textColors(pair);
        float width = paint.measureText(String.join("", parts));
        float scale = Math.min(1, Math.max(1, bounds.width() - 12 * density) / Math.max(1, width));
        canvas.translate((bounds.width() - width * scale) / 2, 0);
        canvas.scale(scale, 1);
        Paint.FontMetrics metrics = paint.getFontMetrics();
        float baseline = bounds.height() / 2 - (metrics.ascent + metrics.descent) / 2;
        float x = 0;
        for (int index = 0; index < parts.length; index++) {
            paint.setColor(colors[index]);
            canvas.drawText(parts[index], x, baseline, paint);
            x += paint.measureText(parts[index]);
        }
        canvas.restoreToCount(save);
    }
}

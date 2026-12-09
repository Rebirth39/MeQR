package com.lucasli.meqr;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

// 86dp slot thumbnail: the sticker centered on the card's background color,
// mirroring its live rotation, scale and shadow.
final class CardDecorationPreview extends View {
    private final int slot;
    private final int backgroundColor;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF bounds = new RectF();
    private final RectF imageRect = new RectF();
    private Bitmap image;
    private float rotation;
    private float scale = 1f;

    CardDecorationPreview(Context context, int slot, String backgroundColor) {
        super(context);
        this.slot = slot;
        int parsed;
        try {
            parsed = Color.parseColor(backgroundColor);
        } catch (Exception invalid) {
            parsed = Color.WHITE;
        }
        this.backgroundColor = parsed;
    }

    void setImage(String path) {
        Bitmap decoded = path == null || path.isEmpty() ? null : BitmapFactory.decodeFile(path);
        if (decoded != null && image != null && image != decoded) image.recycle();
        image = decoded;
        invalidate();
    }

    void setState(float rotation, float scale) {
        this.rotation = rotation;
        this.scale = scale;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float density = getResources().getDisplayMetrics().density;
        float size = Math.min(getWidth(), getHeight());
        bounds.set(0, 0, size, size);
        Paint paint = this.paint;
        // Card color tinted over a neutral surface so the window stays visible
        // even when the card itself is white.
        paint.setColor(Ui.SURFACE_2);
        canvas.drawRoundRect(bounds, 16 * density, 16 * density, paint);
        paint.setColor(Color.argb(115, Color.red(backgroundColor), Color.green(backgroundColor), Color.blue(backgroundColor)));
        canvas.drawRoundRect(bounds, 16 * density, 16 * density, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(density);
        paint.setColor(Ui.BORDER);
        canvas.drawRoundRect(bounds, 16 * density, 16 * density, paint);
        paint.setStyle(Paint.Style.FILL);

        float center = size / 2f;
        if (image != null) {
            float side = 46 * density * scale;
            float factor = Math.min(side / image.getWidth(), side / image.getHeight());
            float halfWidth = image.getWidth() * factor / 2f;
            float halfHeight = image.getHeight() * factor / 2f;
            canvas.save();
            canvas.rotate(rotation, center, center);
            paint.setShadowLayer(4 * density, 0, 2 * density, 0x38000000);
            imageRect.set(center - halfWidth, center - halfHeight, center + halfWidth, center + halfHeight);
            canvas.drawBitmap(image, null, imageRect, paint);
            paint.clearShadowLayer();
            canvas.restore();
        } else {
            paint.setColor(Ui.MUTED);
            paint.setTextSize(20 * density);
            paint.setTextAlign(Paint.Align.CENTER);
            Paint.FontMetrics metrics = paint.getFontMetrics();
            canvas.drawText("＋", center, center - (metrics.ascent + metrics.descent) / 2f, paint);
        }

        String[] arrows = {"↖", "↗", "↘"};
        paint.setTextSize(9 * density);
        paint.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        paint.setTextAlign(Paint.Align.LEFT);
        paint.setColor(Ui.MUTED);
        canvas.drawText(arrows[Math.min(slot, 2)], 5 * density, 11 * density, paint);
        if (image != null) {
            paint.setTextAlign(Paint.Align.RIGHT);
            paint.setTextSize(9 * density);
            paint.setColor(Ui.TEXT);
            canvas.drawText(Math.round(rotation) + "°", size - 5 * density, size - 5 * density, paint);
            paint.setTextAlign(Paint.Align.LEFT);
        }
    }
}

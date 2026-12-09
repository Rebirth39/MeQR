package com.lucasli.meqr;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

// Passive sticker layer for the home card. Draws decorations over the bare card
// bitmap with fit-center mapping; parents must disable child clipping so stickers
// may overhang the card edge without shrinking the card (matches iOS).
final class CardDecorationLayer extends View {
    private final MeQrProfile profile;
    private final int cardWidth;
    private final int cardHeight;
    private final Bitmap[] images = new Bitmap[3];
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF scratch = new RectF();
    private float mapScale = 1f, mapX = 0f, mapY = 0f;

    CardDecorationLayer(Context context, MeQrProfile profile, int cardWidth, int cardHeight) {
        super(context);
        this.profile = profile;
        this.cardWidth = cardWidth;
        this.cardHeight = cardHeight;
        for (CardDecoration decoration : profile.cardDecorations) {
            if (decoration.slot >= 0 && decoration.slot < 3) {
                images[decoration.slot] = BitmapFactory.decodeFile(decoration.imagePath);
            }
        }
        setClickable(false);
        setFocusable(false);
        setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    @Override
    protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        mapScale = Math.min(width / (float) cardWidth, height / (float) cardHeight);
        mapX = (width - cardWidth * mapScale) / 2f;
        mapY = (height - cardHeight * mapScale) / 2f;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        for (CardDecoration decoration : profile.cardDecorations) {
            Bitmap image = decoration.slot >= 0 && decoration.slot < 3 ? images[decoration.slot] : null;
            if (image == null) continue;
            float side = CardRenderer.decorationSize(profile, decoration, cardWidth);
            float[] center = CardRenderer.decorationCenter(profile, decoration, cardWidth, cardHeight);
            float factor = Math.min(side / image.getWidth(), side / image.getHeight());
            float centerX = center[0] * mapScale + mapX;
            float centerY = center[1] * mapScale + mapY;
            float halfWidth = image.getWidth() * factor * mapScale / 2f;
            float halfHeight = image.getHeight() * factor * mapScale / 2f;
            canvas.save();
            canvas.rotate(decoration.rotation, centerX, centerY);
            paint.setShadowLayer(cardWidth * 0.012f * mapScale, 0, cardWidth * 0.008f * mapScale, 0x42000000);
            scratch.set(centerX - halfWidth, centerY - halfHeight, centerX + halfWidth, centerY + halfHeight);
            canvas.drawBitmap(image, null, scratch, paint);
            paint.clearShadowLayer();
            canvas.restore();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        for (int i = 0; i < images.length; i++) {
            if (images[i] != null) {
                images[i].recycle();
                images[i] = null;
            }
        }
    }
}

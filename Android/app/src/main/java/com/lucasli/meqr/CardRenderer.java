package com.lucasli.meqr;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.text.StaticLayout;
import android.text.TextPaint;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

final class CardRenderer {
    private static final float BACK_TAG_SCALE = 1.25f;

    private CardRenderer() {
    }

    static Bitmap render(MeQrProfile profile, I18n i18n, int width) {
        return render(profile, i18n, width, 0);
    }

    static Bitmap render(MeQrProfile profile, I18n i18n, int width, int selectedIndex) {
        profile.syncLegacyFields();
        int index = Math.max(0, Math.min(selectedIndex, profile.qrItems.size() - 1));
        Bitmap card = "rhodes".equals(profile.template)
                ? renderRhodes(profile, i18n, width, index, null)
                : renderStandard(profile, i18n, width, index, null);
        return decorate(profile, card);
    }

    // Home display: the card without baked decorations. The caller overlays
    // CardDecorationLayer so sticker overhang never shrinks the card content
    // (the decorated bitmap used to reserve worst-case margins for that).
    static Bitmap renderBare(MeQrProfile profile, I18n i18n, int width, int selectedIndex) {
        profile.syncLegacyFields();
        int index = Math.max(0, Math.min(selectedIndex, profile.qrItems.size() - 1));
        return "rhodes".equals(profile.template)
                ? renderRhodes(profile, i18n, width, index, null)
                : renderStandard(profile, i18n, width, index, null);
    }

    // Edit-mode render: decorations are left to the interactive overlay, and the
    // real content zones (header / QR / platform selector / tags) are captured from
    // the same layout pass so they always match what was drawn.
    static final class EditRender {
        final Bitmap bitmap;
        final RectF[] zones;

        EditRender(Bitmap bitmap, RectF[] zones) {
            this.bitmap = bitmap;
            this.zones = zones;
        }
    }

    static EditRender renderForEdit(MeQrProfile profile, I18n i18n, int width, int selectedIndex) {
        profile.syncLegacyFields();
        int index = Math.max(0, Math.min(selectedIndex, profile.qrItems.size() - 1));
        RectF[] zones = new RectF[4];
        Bitmap card = "rhodes".equals(profile.template)
                ? renderRhodes(profile, i18n, width, index, zones)
                : renderStandard(profile, i18n, width, index, zones);
        // 不做 inset 扩展：装饰由悬浮层按裸卡坐标绘制（与主界面 CardDecorationLayer
        // 同一几何），卡面不会因为预留边距而缩小，贴纸也不受位图边界裁切。
        return new EditRender(card, zones);
    }

    // Alpha mask of a decoration image rasterized onto its square frame at 64x64,
    // so zone overlap is measured against the sticker's visible area, not the frame.
    static final class DecorationMask {
        static final int GRID = 64;
        final float[] weights = new float[GRID * GRID];
        float total;

        static DecorationMask from(Bitmap image) {
            DecorationMask mask = new DecorationMask();
            if (image == null) return mask;
            Bitmap grid = Bitmap.createBitmap(GRID, GRID, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(grid);
            float factor = Math.min(GRID / (float) image.getWidth(), GRID / (float) image.getHeight());
            float w = image.getWidth() * factor;
            float h = image.getHeight() * factor;
            canvas.drawBitmap(image, null,
                    new RectF((GRID - w) / 2f, (GRID - h) / 2f, (GRID + w) / 2f, (GRID + h) / 2f),
                    new Paint(Paint.FILTER_BITMAP_FLAG));
            int[] pixels = new int[GRID * GRID];
            grid.getPixels(pixels, 0, GRID, 0, 0, GRID, GRID);
            grid.recycle();
            for (int i = 0; i < pixels.length; i++) {
                float alpha = (pixels[i] >>> 24) / 255f;
                mask.weights[i] = alpha;
                mask.total += alpha;
            }
            return mask;
        }
    }

    // Share of the decoration's visible (non-transparent) area that lands inside
    // safe zones, 0..1. Rotation is ignored, same as the frame-based variant.
    static float zoneOverlap(float centerX, float centerY, float side, DecorationMask mask, RectF[] zones) {
        if (mask == null || mask.total <= 0) return zoneOverlap(centerX, centerY, side, zones);
        if (side <= 0 || zones == null) return 0;
        float left = centerX - side / 2f;
        float top = centerY - side / 2f;
        int grid = DecorationMask.GRID;
        float inside = 0;
        for (int gy = 0; gy < grid; gy++) {
            float y = top + (gy + 0.5f) / grid * side;
            for (int gx = 0; gx < grid; gx++) {
                float weight = mask.weights[gy * grid + gx];
                if (weight <= 0) continue;
                float x = left + (gx + 0.5f) / grid * side;
                for (RectF zone : zones) {
                    if (zone != null && !zone.isEmpty() && zone.contains(x, y)) {
                        inside += weight;
                        break;
                    }
                }
            }
        }
        return Math.min(1f, Math.max(0f, inside / mask.total));
    }

    // Share of the decoration's square frame that lands inside safe zones, 0..1.
    static float zoneOverlap(float centerX, float centerY, float side, RectF[] zones) {
        if (side <= 0 || zones == null) return 0;
        RectF rect = new RectF(centerX - side / 2, centerY - side / 2, centerX + side / 2, centerY + side / 2);
        float overlap = 0;
        RectF intersection = new RectF();
        for (RectF zone : zones) {
            if (zone == null || zone.isEmpty()) continue;
            if (intersection.setIntersect(rect, zone)) overlap += intersection.width() * intersection.height();
        }
        return Math.min(1f, Math.max(0f, overlap / (side * side)));
    }

    static float decorationSize(MeQrProfile profile, CardDecoration value, int width) {
        return width * 0.22f * value.scale;
    }

    // Decoration center in undecorated card-bitmap coordinates (no vertical inset).
    static float[] decorationCenter(MeQrProfile profile, CardDecoration value, int width, int cardHeight) {
        float[] anchor = defaultAnchor(value.slot);
        float x = value.hasPosition() ? value.x : anchor[0];
        float y = value.hasPosition() ? value.y : anchor[1];
        return new float[]{x * width, y * cardHeight};
    }

    private static float[] defaultAnchor(int slot) {
        switch (slot) {
            case 0: return new float[]{0.08f, 0.04f};
            case 1: return new float[]{0.85f, 0.02f};
            default: return new float[]{0.88f, 0.92f};
        }
    }

    static Bitmap renderBack(MeQrProfile profile, I18n i18n, int width) {
        return renderBack(profile, i18n, width, true);
    }

    // Home display: the back without baked decorations. The caller overlays
    // CardDecorationLayer on both faces (matches the front and iOS), so sticker
    // overhang never gets clipped by the baked bitmap.
    static Bitmap renderBackBare(MeQrProfile profile, I18n i18n, int width) {
        return renderBack(profile, i18n, width, false);
    }

    private static Bitmap renderBack(MeQrProfile profile, I18n i18n, int width, boolean bakeDecorations) {
        profile.syncLegacyFields();
        float density = width / 360f;
        BackLayout layout = new BackLayout(profile, width, density);
        int height = renderedHeight(profile, width, layout);
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        float radius = ("rhodes".equals(profile.template) ? 14f : profile.cornerRadius) * density;
        RectF bounds = new RectF(0, 0, width, height);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        int textColor = layout.textColor;
        int backgroundColor = parseColor(profile.backgroundColor, Color.WHITE);
        int accentColor = parseColor(profile.qrColor, Color.BLACK);
        float padding = layout.padding;

        canvas.save();
        canvas.clipPath(roundedClip(bounds, radius));
        paint.setAlpha(255);
        if ("rhodes".equals(profile.template)) {
            // 与正面一致的表面：开了毛玻璃就画磨砂（模糊图+白色叠加），否则白底。
            if (profile.cardGlassEnabled) {
                drawFrostedGlass(canvas, profile, bounds, paint);
            } else {
                paint.setColor(applyAlpha(Color.WHITE, Math.max(0.72f, profile.cardOpacity)));
                canvas.drawRect(bounds, paint);
            }
        } else {
            paint.setColor(applyAlpha(backgroundColor, Math.max(profile.cardOpacity, 0.72f)));
            canvas.drawRect(bounds, paint);
        }

        if ("rhodes".equals(profile.template)) {
            float strip = 20f * density;
            paint.setColor(adjustAlpha(accentColor, 0.86f));
            canvas.drawRect(0, 0, width * 0.42f, strip, paint);
            paint.setColor(adjustAlpha(textColor, 0.86f));
            canvas.drawRect(width * 0.42f, 0, width * 0.78f, strip, paint);
            paint.setColor(adjustAlpha(backgroundColor, 0.94f));
            canvas.drawRect(width * 0.78f, 0, width, strip, paint);
        }

        float top = layout.identityTop;
        RectF avatar = new RectF(padding, top, padding + layout.avatarSize, top + layout.avatarSize);
        drawAvatar(canvas, profile, avatar, textColor, paint, density);
        float textLeft = avatar.right + 14f * density;
        drawText(canvas, displayName(profile, i18n), textPaint(textColor, 23f * density, true), textLeft, top + 4f * density, width - textLeft - padding, 1);
        drawText(canvas, "MEQR · PROFILE", textPaint(adjustAlpha(textColor, 0.58f), 10f * density, true), textLeft, top + 39f * density, width - textLeft - padding, 1);

        drawTagChips(canvas, profile, padding, layout.tagTop, layout.contentWidth, textColor, paint, density,
                BACK_TAG_SCALE, i18n.resolvedLanguage());
        if (layout.intro != null) {
            float panelBottom = Math.min(layout.contentBottom, height - 18f * density);
            RectF introPanel = new RectF(padding, layout.panelTop, width - padding, panelBottom);
            float panelRadius = 14f * density;
            paint.setColor(adjustAlpha(Color.WHITE, 0.38f));
            canvas.drawRoundRect(introPanel, panelRadius, panelRadius, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1f * density);
            paint.setColor(adjustAlpha(textColor, 0.12f));
            canvas.drawRoundRect(introPanel, panelRadius, panelRadius, paint);
            paint.setStyle(Paint.Style.FILL);

            float textLeftInPanel = introPanel.left + layout.panelPadding;
            float labelBaseline = introPanel.top + layout.panelPadding - layout.labelPaint.ascent();
            canvas.drawText(i18n.t("bio"), textLeftInPanel, labelBaseline, layout.labelPaint);
            canvas.save();
            canvas.clipRect(textLeftInPanel, layout.introTop,
                    introPanel.right - layout.panelPadding, introPanel.bottom - layout.panelPadding);
            canvas.translate(textLeftInPanel, layout.introTop);
            layout.intro.draw(canvas);
            canvas.restore();
        }

        canvas.restore();
        drawBorder(canvas, bounds, radius, profile.borderColor, density, paint);
        return bakeDecorations ? decorate(profile, bitmap) : bitmap;
    }

    // Minimal per-side margins so decorations only grow the canvas by what they
    // actually overflow. A sticker fully inside the card must not shrink the card.
    static int[] decorationInsets(MeQrProfile profile, int width) {
        if (profile.cardDecorations.isEmpty()) return new int[]{0, 0};
        int height = renderedHeight(profile, width);
        float margin = width * 0.02f; // room for the drop shadow
        float top = 0, bottom = 0;
        for (CardDecoration value : profile.cardDecorations) {
            float size = decorationSize(profile, value, width);
            float[] center = decorationCenter(profile, value, width, height);
            double radians = Math.toRadians(value.rotation);
            float extentY = (float) (size / 2f * (Math.abs(Math.sin(radians)) + Math.abs(Math.cos(radians))));
            top = Math.max(top, extentY - center[1] + margin);
            bottom = Math.max(bottom, center[1] + extentY - height + margin);
        }
        return new int[]{top > 0 ? (int) Math.ceil(top) : 0, bottom > 0 ? (int) Math.ceil(bottom) : 0};
    }

    private static Bitmap decorate(MeQrProfile profile, Bitmap card) {
        int width = card.getWidth();
        int[] insets = decorationInsets(profile, width);
        if (insets[0] == 0 && insets[1] == 0) return card;
        Bitmap decorated = Bitmap.createBitmap(width, card.getHeight() + insets[0] + insets[1], Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(decorated);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        canvas.drawBitmap(card, 0, insets[0], paint);
        for (CardDecoration value : profile.cardDecorations) {
            Bitmap image = BitmapFactory.decodeFile(value.imagePath);
            if (image == null) continue;
            float size = decorationSize(profile, value, width);
            float[] center = decorationCenter(profile, value, width, card.getHeight());
            float centerX = center[0], centerY = center[1] + insets[0];
            float factor = Math.min(size / image.getWidth(), size / image.getHeight());
            float imageWidth = image.getWidth() * factor, imageHeight = image.getHeight() * factor;
            canvas.save();
            canvas.rotate(value.rotation, centerX, centerY);
            paint.setShadowLayer(width * 0.012f, 0, width * 0.008f, 0x42000000);
            canvas.drawBitmap(image, null, new RectF(centerX - imageWidth / 2, centerY - imageHeight / 2,
                    centerX + imageWidth / 2, centerY + imageHeight / 2), paint);
            paint.clearShadowLayer();
            canvas.restore();
            image.recycle();
        }
        card.recycle();
        return decorated;
    }

    private static Bitmap renderStandard(MeQrProfile profile, I18n i18n, int width, int index, RectF[] zones) {
        int height = renderedHeight(profile, width);
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        float density = width / 360f;
        RectF bounds = new RectF(0, 0, width, height);
        float radius = profile.cornerRadius * density;
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        Path clip = roundedClip(bounds, radius);
        canvas.save();
        canvas.clipPath(clip);
        drawCardBackground(canvas, profile, bounds, paint);

        int textColor = parseColor(profile.textColor, Color.rgb(17, 17, 17));
        float padding = 22f * density;
        float avatarSize = 72f * density;
        float top = 24f * density;
        drawAvatar(canvas, profile, new RectF(padding, top, padding + avatarSize, top + avatarSize), textColor, paint, density);

        TextPaint title = textPaint(textColor, 24f * density, true);
        TextPaint subtitle = textPaint(adjustAlpha(textColor, 0.70f), 13f * density, false);
        float textLeft = padding + avatarSize + 14f * density;
        drawText(canvas, displayName(profile, i18n), title, textLeft, top + 3f * density, width - textLeft - padding, 1);
        drawText(canvas, profile.subtitle, subtitle, textLeft, top + 37f * density, width - textLeft - padding, 2);

        MeQrItem item = profile.qrItems.get(index);
        float qrSize = 240f * density;
        float qrLeft = (width - qrSize) / 2f;
        float qrTop = 122f * density;
        drawQr(canvas, item.qrContent, profile.qrColor, qrLeft, qrTop, qrSize, paint, density);

        float chipTop = 378f * density;
        drawPlatformChips(canvas, profile, i18n, index, padding, chipTop, width - padding * 2f, textColor, paint, density);
        drawTagChips(canvas, profile, padding, 422f * density, width - padding * 2f, textColor, paint, density, 1f, i18n.resolvedLanguage());
        canvas.restore();
        drawBorder(canvas, bounds, radius, profile.borderColor, density, paint);
        if (zones != null) {
            zones[0] = new RectF(padding, top, width - padding, top + avatarSize);
            zones[1] = new RectF(qrLeft - 9f * density, qrTop - 9f * density,
                    qrLeft + qrSize + 9f * density, qrTop + qrSize + 9f * density);
            zones[2] = union(standardChipRects(profile, i18n, padding, chipTop, width - padding * 2f, density));
            float tagTop = 422f * density;
            zones[3] = new RectF(padding, tagTop, width - padding,
                    tagTop + tagChipsHeight(profile, width - padding * 2f, density, 1f));
        }
        return bitmap;
    }

    private static Bitmap renderRhodes(MeQrProfile profile, I18n i18n, int width, int index, RectF[] zones) {
        int height = renderedHeight(profile, width);
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        float density = width / 360f;
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        RectF bounds = new RectF(0, 0, width, height);
        float radius = 14f * density;
        canvas.save();
        canvas.clipPath(roundedClip(bounds, radius));
        if (profile.cardGlassEnabled) {
            drawFrostedGlass(canvas, profile, bounds, paint);
        } else {
            paint.setColor(applyAlpha(Color.WHITE, Math.max(0.72f, profile.cardOpacity)));
            canvas.drawRect(bounds, paint);
        }

        int textColor = parseColor(profile.textColor, Color.rgb(17, 17, 17));
        int qrColor = parseColor(profile.qrColor, Color.BLACK);
        int background = parseColor(profile.backgroundColor, Color.WHITE);
        float strip = 24f * density;
        float third = width / 3f;
        paint.setColor(adjustAlpha(qrColor, 0.82f));
        canvas.drawRect(0, 0, third, strip, paint);
        paint.setColor(adjustAlpha(textColor, 0.82f));
        canvas.drawRect(third, 0, third * 2, strip, paint);
        paint.setColor(adjustAlpha(background, 0.92f));
        canvas.drawRect(third * 2, 0, width, strip, paint);

        float railWidth = 50f * density;
        drawRhodesRail(canvas, new RectF(0, strip, railWidth, height), textColor, density, false);

        float contentLeft = railWidth + 12f * density;
        float contentRight = width - 12f * density;
        RectF hero = new RectF(contentLeft, strip + 12f * density, contentRight, strip + 148f * density);
        String bannerPath = profile.bannerPath == null || profile.bannerPath.trim().isEmpty()
                ? profile.backgroundPath
                : profile.bannerPath;
        Bitmap backgroundBitmap = decode(bannerPath);
        if (backgroundBitmap != null) {
            canvas.save();
            canvas.clipPath(roundedClip(hero, 8f * density));
            paint.setAlpha(255);
            drawCenterCrop(canvas, backgroundBitmap, hero, paint);
            paint.setShader(new LinearGradient(
                    hero.left, hero.top, hero.left, hero.bottom,
                    new int[]{Color.TRANSPARENT, Color.TRANSPARENT, Color.argb(133, 0, 0, 0)},
                    new float[]{0f, 0.48f, 1f}, Shader.TileMode.CLAMP));
            paint.setAlpha(255);
            canvas.drawRect(hero, paint);
            paint.setShader(null);
            canvas.restore();
        } else {
            paint.setColor(background);
            canvas.drawRoundRect(hero, 8f * density, 8f * density, paint);
            paint.setColor(adjustAlpha(qrColor, 0.18f));
            canvas.drawCircle(hero.right - 35f * density, hero.top + 32f * density, 70f * density, paint);
        }
        RectF avatar = new RectF(contentLeft + 10f * density, hero.bottom - 58f * density, contentLeft + 56f * density, hero.bottom - 12f * density);
        paint.setAlpha(255);
        drawAvatar(canvas, profile, avatar, Color.WHITE, paint, density);
        TextPaint title = textPaint(Color.WHITE, 20f * density, true);
        drawText(canvas, displayName(profile, i18n), title, avatar.right + 9f * density, hero.bottom - 51f * density, contentRight - avatar.right - 15f * density, 1);
        TextPaint pass = textPaint(Color.argb(210, 255, 255, 255), 9.5f * density, true);
        String passLabel = profile.passSubtitle == null || profile.passSubtitle.trim().isEmpty()
                ? i18n.t("passLabel")
                : profile.passSubtitle.trim();
        drawText(canvas, passLabel, pass, avatar.right + 9f * density, hero.bottom - 25f * density, contentRight - avatar.right - 15f * density, 1);

        MeQrItem item = profile.qrItems.get(index);
        float qrTop = hero.bottom + 14f * density;
        float qrSize = 164f * density;
        drawQr(canvas, item.qrContent, profile.qrColor, contentLeft + 8f * density, qrTop + 8f * density, qrSize - 16f * density, paint, density);
        float infoLeft = contentLeft + qrSize + 10f * density;
        TextPaint label = textPaint(adjustAlpha(textColor, 0.65f), 11f * density, true);
        drawText(canvas, "PLATFORM", label, infoLeft, qrTop + 4f * density, contentRight - infoLeft, 1);
        drawPlatformList(canvas, profile, i18n, index, infoLeft, qrTop + 28f * density, contentRight - infoLeft, textColor, paint, density);
        drawTagChips(canvas, profile, contentLeft, qrTop + qrSize + 16f * density, contentRight - contentLeft, textColor, paint, density, 1f, i18n.resolvedLanguage());
        canvas.restore();
        drawBorder(canvas, bounds, radius, profile.borderColor, density, paint);
        if (zones != null) {
            zones[0] = new RectF(hero);
            zones[1] = new RectF(contentLeft - 1f * density, qrTop - 1f * density,
                    contentLeft + qrSize + 1f * density, qrTop + qrSize + 1f * density);
            List<RectF> rows = listRectsAt(infoLeft, qrTop + 28f * density, contentRight - infoLeft, density,
                    Math.min(profile.qrItems.size(), 5));
            zones[2] = union(rows.subList(0, Math.min(profile.qrItems.size(), rows.size())));
            float tagTop = qrTop + qrSize + 16f * density;
            zones[3] = new RectF(contentLeft, tagTop, contentRight,
                    tagTop + tagChipsHeight(profile, contentRight - contentLeft, density, 1f));
        }
        return bitmap;
    }

    private static RectF union(List<RectF> rects) {
        if (rects == null || rects.isEmpty()) return new RectF();
        RectF result = new RectF(rects.get(0));
        for (int i = 1; i < rects.size(); i++) result.union(rects.get(i));
        return result;
    }

    private static void drawCardBackground(Canvas canvas, MeQrProfile profile, RectF bounds, Paint paint) {
        paint.setColor(applyAlpha(parseColor(profile.backgroundColor, Color.WHITE), profile.cardOpacity));
        canvas.drawRect(bounds, paint);
        Bitmap background = decode(profile.backgroundPath);
        if (background != null) {
            paint.setAlpha(Math.round(255 * profile.cardOpacity));
            drawCenterCrop(canvas, background, bounds, paint);
            paint.setAlpha(255);
        }
    }

    private static void drawFrostedGlass(Canvas canvas, MeQrProfile profile, RectF bounds, Paint paint) {
        float opacity = Math.max(0.2f, Math.min(1f, profile.cardOpacity));
        paint.setColor(applyAlpha(parseColor(profile.backgroundColor, Color.WHITE), opacity));
        canvas.drawRect(bounds, paint);
        String sourcePath = profile.bannerPath == null || profile.bannerPath.trim().isEmpty()
                ? profile.backgroundPath
                : profile.bannerPath;
        float strength = profile.resolvedCardGlassStrength();
        Bitmap source = strength > 0 ? decode(sourcePath) : null;
        if (source != null && strength > 0) {
            Bitmap blurred = boxBlur(downsample(source, 256), Math.max(1, Math.round(strength * 16)));
            if (blurred != null) {
                paint.setAlpha(Math.round(255 * opacity));
                drawCenterCrop(canvas, blurred, bounds, paint);
                paint.setAlpha(255);
            }
        }
        paint.setColor(applyAlpha(Color.WHITE, 0.55f * opacity));
        canvas.drawRect(bounds, paint);
    }

    private static Bitmap downsample(Bitmap source, int maxDimension) {
        int width = source.getWidth();
        int height = source.getHeight();
        float scale = Math.min(1f, (float) maxDimension / Math.max(width, height));
        if (scale >= 1f) {
            return source;
        }
        int targetWidth = Math.max(1, Math.round(width * scale));
        int targetHeight = Math.max(1, Math.round(height * scale));
        return Bitmap.createScaledBitmap(source, targetWidth, targetHeight, true);
    }

    private static Bitmap boxBlur(Bitmap source, int radius) {
        int width = source.getWidth();
        int height = source.getHeight();
        int[] pixels = new int[width * height];
        source.getPixels(pixels, 0, width, 0, 0, width, height);
        int[] blurred = separableBoxBlur(pixels, width, height, radius);
        if (blurred == null) {
            return null;
        }
        return Bitmap.createBitmap(blurred, width, height, Bitmap.Config.ARGB_8888);
    }

    // Separable box blur (running-sum per channel, horizontal then vertical).
    private static int[] separableBoxBlur(int[] src, int width, int height, int radius) {
        if (radius < 1) {
            return src;
        }
        int[] horizontal = new int[src.length];
        int window = radius * 2 + 1;
        for (int y = 0; y < height; y++) {
            int rowStart = y * width;
            long r = 0, g = 0, b = 0, a = 0;
            for (int i = -radius; i <= radius; i++) {
                int p = src[rowStart + clamp(i, 0, width - 1)];
                r += (p >> 16) & 0xff;
                g += (p >> 8) & 0xff;
                b += p & 0xff;
                a += (p >>> 24) & 0xff;
            }
            for (int x = 0; x < width; x++) {
                horizontal[rowStart + x] = pack(
                        (int) (r / window), (int) (g / window),
                        (int) (b / window), (int) (a / window));
                int add = clamp(x + radius + 1, 0, width - 1);
                int remove = clamp(x - radius, 0, width - 1);
                int pa = src[rowStart + add];
                int pr = src[rowStart + remove];
                r += ((pa >> 16) & 0xff) - ((pr >> 16) & 0xff);
                g += ((pa >> 8) & 0xff) - ((pr >> 8) & 0xff);
                b += (pa & 0xff) - (pr & 0xff);
                a += ((pa >>> 24) & 0xff) - ((pr >>> 24) & 0xff);
            }
        }
        int[] vertical = new int[src.length];
        for (int x = 0; x < width; x++) {
            long r = 0, g = 0, b = 0, a = 0;
            for (int i = -radius; i <= radius; i++) {
                int p = horizontal[clamp(i, 0, height - 1) * width + x];
                r += (p >> 16) & 0xff;
                g += (p >> 8) & 0xff;
                b += p & 0xff;
                a += (p >>> 24) & 0xff;
            }
            for (int y = 0; y < height; y++) {
                vertical[y * width + x] = pack(
                        (int) (r / window), (int) (g / window),
                        (int) (b / window), (int) (a / window));
                int add = clamp(y + radius + 1, 0, height - 1);
                int remove = clamp(y - radius, 0, height - 1);
                int pa = horizontal[add * width + x];
                int pr = horizontal[remove * width + x];
                r += ((pa >> 16) & 0xff) - ((pr >> 16) & 0xff);
                g += ((pa >> 8) & 0xff) - ((pr >> 8) & 0xff);
                b += (pa & 0xff) - (pr & 0xff);
                a += ((pa >>> 24) & 0xff) - ((pr >>> 24) & 0xff);
            }
        }
        return vertical;
    }

    private static int clamp(int value, int min, int max) {
        return value < min ? min : (value > max ? max : value);
    }

    private static int pack(int r, int g, int b, int a) {
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static void drawQr(Canvas canvas, String content, String color, float left, float top, float size, Paint paint, float density) {
        paint.setColor(Color.WHITE);
        canvas.drawRoundRect(new RectF(left - 9f * density, top - 9f * density, left + size + 9f * density, top + size + 9f * density), 14f * density, 14f * density, paint);
        Bitmap qr = QrCodeGenerator.tryGenerate(content, parseColor(color, Color.BLACK), Math.round(size));
        if (qr != null) {
            canvas.drawBitmap(qr, left, top, paint);
        } else {
            // 内容为空或超长时画占位灰叉，编辑器清空内容预览不再崩溃。
            paint.setColor(Color.rgb(210, 214, 220));
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2f * density);
            float inset = size * 0.28f;
            canvas.drawLine(left + inset, top + inset, left + size - inset, top + size - inset, paint);
            canvas.drawLine(left + size - inset, top + inset, left + inset, top + size - inset, paint);
            paint.setStyle(Paint.Style.FILL);
        }
    }

    // Tappable hit regions (in bitmap coordinates) for the front-side platform
    // buttons, so the home card can switch QR on tap instead of flipping.
    static List<RectF> platformHitRects(MeQrProfile profile, I18n i18n, int width) {
        profile.syncLegacyFields();
        float density = width / 360f;
        if ("rhodes".equals(profile.template)) {
            return rhodesPlatformRects(density, Math.min(profile.qrItems.size(), 5));
        }
        return standardChipRects(profile, i18n, 22f * density, 378f * density, width - 44f * density, density);
    }

    private static List<RectF> standardChipRects(MeQrProfile profile, I18n i18n, float left, float top, float maxWidth, float density) {
        List<RectF> rects = new ArrayList<>();
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setTextSize(11f * density);
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        float x = left;
        float y = top;
        for (int i = 0; i < profile.qrItems.size(); i++) {
            String label = profile.qrItems.get(i).platformDisplayName(i18n);
            float width = Math.min(maxWidth, paint.measureText(label) + 22f * density);
            if (x + width > left + maxWidth) {
                x = left;
                y += 30f * density;
            }
            rects.add(new RectF(x, y, x + width, y + 24f * density));
            x += width + 7f * density;
        }
        return rects;
    }

    private static List<RectF> rhodesPlatformRects(float density, int count) {
        // Mirrors renderRhodes(): rail(50) + gap(12) + qr(164) + gap(10) = infoLeft 236,
        // contentRight 348, list top 214 (qrTop 186 + 28),最多 5 行。
        float infoLeft = 236f * density;
        float listWidth = 348f * density - infoLeft;
        float top = 214f * density;
        return listRectsAt(infoLeft, top, listWidth, density, count);
    }

    private static List<RectF> listRectsAt(float left, float top, float width, float density, int count) {
        List<RectF> rects = new ArrayList<>();
        // 平台按钮按数量自适应放大（向 iOS 的大胶囊看齐）：行距在 QR 侧栏高度
        // （164-28=136）内均分，最多 38；只有 1~3 个平台时按钮明显更大。
        float pitch = Math.min(38f * density, 136f * density / Math.max(1, count));
        float gap = Math.max(5f * density, pitch * 0.21f);
        float height = pitch - gap;
        for (int i = 0; i < count; i++) {
            float y = top + i * pitch;
            rects.add(new RectF(left, y, left + width, y + height));
        }
        return rects;
    }

    private static void drawPlatformChips(Canvas canvas, MeQrProfile profile, I18n i18n, int selected, float left, float top, float maxWidth, int textColor, Paint paint, float density) {
        List<RectF> rects = standardChipRects(profile, i18n, left, top, maxWidth, density);
        paint.setTextSize(11f * density);
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        for (int i = 0; i < profile.qrItems.size(); i++) {
            RectF rect = rects.get(i);
            String label = profile.qrItems.get(i).platformDisplayName(i18n);
            paint.setColor(i == selected ? parseColor(profile.qrColor, Color.BLACK) : adjustAlpha(textColor, 0.12f));
            canvas.drawRoundRect(rect, 12f * density, 12f * density, paint);
            paint.setColor(i == selected ? contrastColor(parseColor(profile.qrColor, Color.BLACK)) : textColor);
            paint.setTextAlign(Paint.Align.CENTER);
            Paint.FontMetrics metrics = paint.getFontMetrics();
            canvas.drawText(label, rect.centerX(), rect.top + 12f * density - (metrics.ascent + metrics.descent) / 2f, paint);
        }
        paint.setTextAlign(Paint.Align.LEFT);
    }

    private static void drawPlatformList(Canvas canvas, MeQrProfile profile, I18n i18n, int selected, float left, float top, float width, int textColor, Paint paint, float density) {
        int count = Math.min(profile.qrItems.size(), 5);
        List<RectF> rects = listRectsAt(left, top, width, density, count);
        for (int i = 0; i < count; i++) {
            RectF rect = rects.get(i);
            paint.setColor(i == selected ? parseColor(profile.qrColor, Color.BLACK) : adjustAlpha(textColor, 0.10f));
            canvas.drawRoundRect(rect, rect.height() / 2f, rect.height() / 2f, paint);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTypeface(Typeface.DEFAULT_BOLD);
            paint.setTextSize(Math.min(13f * density, 9.5f * rect.height() / 22f));
            paint.setColor(i == selected ? contrastColor(parseColor(profile.qrColor, Color.BLACK)) : textColor);
            Paint.FontMetrics metrics = paint.getFontMetrics();
            canvas.drawText(profile.qrItems.get(i).platformDisplayName(i18n), rect.centerX(), rect.centerY() - (metrics.ascent + metrics.descent) / 2f, paint);
        }
        paint.setTextAlign(Paint.Align.LEFT);
    }

    private static void drawTagChips(Canvas canvas, MeQrProfile profile, float left, float top, float maxWidth, int textColor, Paint paint, float density, float sizeScale, String language) {
        float x = left;
        float y = top;
        for (int i = 0; i < profile.tags.size(); i++) {
            String tag = profile.tags.get(i);
            paint.setTextSize(10f * density * sizeScale);
            paint.setTypeface(TagTextWeight.typeface(profile.tagTextWeight(tag)));
            float chipHeight = 21f * density * sizeScale;
            float width = Math.min(maxWidth, paint.measureText(tag) + 20f * density * sizeScale);
            if (x + width > left + maxWidth) {
                x = left;
                y += (chipHeight + 6f * density);
            }
            String override = profile.tagColorOverrides.get(tag);
            int[] colors = profile.tagColors(tag, override);
            RectF chipBounds = new RectF(x, y, x + width, y + chipHeight);
            TagPair pair = profile.tagPair(tag);
            if (pair != null) {
                TagPairStyle.draw(canvas, pair, language, chipBounds, paint, density);
                x += width + 6f * density;
                continue;
            }
            if (OrdinaryTagStyle.isWhite(profile, tag)) {
                int save = canvas.save();
                canvas.translate(chipBounds.left, chipBounds.top);
                TagSegmentDrawable background = new TagSegmentDrawable(OrdinaryTagStyle.outlineColors(colors),
                        chipHeight / 2, 2 * density);
                background.setBounds(0, 0, Math.round(width), Math.round(chipHeight));
                background.draw(canvas);
                canvas.restoreToCount(save);
                paint.setTextAlign(Paint.Align.CENTER);
                paint.setColor(OrdinaryTagStyle.textColor(profile, tag, colors));
                Paint.FontMetrics metrics = paint.getFontMetrics();
                canvas.drawText(tag, x + width / 2, y + chipHeight / 2 - (metrics.ascent + metrics.descent) / 2, paint);
                x += width + 6f * density;
                continue;
            }
            Path chipPath = new Path();
            chipPath.addRoundRect(chipBounds, 11f * density, 11f * density, Path.Direction.CW);
            canvas.save();
            canvas.clipPath(chipPath);
            float segmentWidth = width / colors.length;
            for (int colorIndex = 0; colorIndex < colors.length; colorIndex++) {
                paint.setColor(adjustAlpha(colors[colorIndex], 0.90f));
                float segmentLeft = x + colorIndex * segmentWidth;
                canvas.drawRect(segmentLeft, y, segmentLeft + segmentWidth + 1f, y + chipHeight, paint);
            }
            canvas.restore();
            paint.setTextAlign(Paint.Align.CENTER);
            Paint.FontMetrics metrics = paint.getFontMetrics();
            new TagTextContrast(colors).draw(canvas, tag, x + width / 2f, y + chipHeight / 2f - (metrics.ascent + metrics.descent) / 2f, paint, density);
            x += width + 6f * density;
        }
        paint.setTextAlign(Paint.Align.LEFT);
    }

    private static final class BackLayout {
        final float padding;
        final float contentWidth;
        final float identityTop;
        final float avatarSize;
        final float tagTop;
        final float panelTop;
        final float panelPadding;
        final float introTop;
        final float contentBottom;
        final int textColor;
        final TextPaint labelPaint;
        final StaticLayout intro;

        BackLayout(MeQrProfile profile, int width, float density) {
            boolean rhodes = "rhodes".equals(profile.template);
            padding = 22f * density;
            contentWidth = width - padding * 2f;
            identityTop = (rhodes ? 34f : 24f) * density;
            avatarSize = 64f * density;
            float sectionGap = 14f * density;
            float identityBottom = identityTop + avatarSize;
            tagTop = identityBottom + sectionGap;
            float tagsHeight = tagChipsHeight(profile, contentWidth, density, BACK_TAG_SCALE);
            float precedingBottom = tagsHeight > 0f ? tagTop + tagsHeight : identityBottom;
            panelTop = precedingBottom + sectionGap;
            panelPadding = 14f * density;
            textColor = parseColor(profile.textColor, Color.rgb(17, 17, 17));
            labelPaint = textPaint(adjustAlpha(textColor, 0.94f), 11f * density, true);
            introTop = panelTop + panelPadding + labelPaint.getFontSpacing() + 8f * density;

            String subtitle = profile.subtitle == null ? "" : profile.subtitle.trim();
            if (subtitle.isEmpty()) {
                intro = null;
                contentBottom = precedingBottom;
                return;
            }

            // 背面介绍最多只能长到正面/基准高度：超长时纯文本缩字号或省略、富文本裁切，
            // 避免长介绍把整张卡（含正面）撑高。
            float baseHeight = width * (rhodes ? 1.28f : 1.32f);
            float frontTop = (rhodes ? 366f : 422f) * density;
            float frontWidth = (rhodes ? 286f : 316f) * density;
            float frontBottom = frontTop + tagChipsHeight(profile, frontWidth, density, 1f) + 12f * density;
            float maxContentBottom = Math.max(baseHeight, frontBottom) - 18f * density;
            int maxIntroHeight = Math.max(1, (int) (maxContentBottom - introTop - panelPadding));

            int introWidth = Math.max(1, (int) (contentWidth - panelPadding * 2f));
            int introColor = adjustAlpha(textColor, 0.82f);
            if (profile.hasRichSubtitle()) {
                CharSequence richSubtitle = profile.richSubtitle().trimmed().toSpannable();
                intro = StaticLayout.Builder.obtain(richSubtitle, 0, richSubtitle.length(),
                                textPaint(introColor, 15f * density, false), introWidth)
                        .setIncludePad(false)
                        .build();
            } else {
                intro = BioTextLayout.create(subtitle, introWidth, maxIntroHeight, density, introColor);
            }
            contentBottom = introTop + Math.min(intro.getHeight(), maxIntroHeight) + panelPadding;
        }
    }

    private static int renderedHeight(MeQrProfile profile, int width) {
        return renderedHeight(profile, width, new BackLayout(profile, width, width / 360f));
    }

    private static int renderedHeight(MeQrProfile profile, int width, BackLayout backLayout) {
        float density = width / 360f;
        boolean rhodes = "rhodes".equals(profile.template);
        float baseHeight = width * (rhodes ? 1.28f : 1.32f);
        float frontTop = (rhodes ? 366f : 422f) * density;
        float frontWidth = (rhodes ? 286f : 316f) * density;
        float frontBottom = frontTop + tagChipsHeight(profile, frontWidth, density, 1f) + 12f * density;
        float backBottom = backLayout.contentBottom + 18f * density;
        return Math.max(Math.round(frontBottom), (int) Math.ceil(Math.max(baseHeight, backBottom)));
    }

    private static float tagChipsHeight(MeQrProfile profile, float maxWidth, float density, float sizeScale) {
        if (profile.tags.isEmpty()) return 0f;
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        float chipHeight = 21f * density * sizeScale;
        float x = 0f;
        int rows = 1;
        for (String tag : profile.tags) {
            paint.setTextSize(10f * density * sizeScale);
            paint.setTypeface(TagTextWeight.typeface(profile.tagTextWeight(tag)));
            float chipWidth = Math.min(maxWidth, paint.measureText(tag) + 20f * density * sizeScale);
            if (x > 0f && x + chipWidth > maxWidth) {
                rows++;
                x = 0f;
            }
            x += chipWidth + 6f * density;
        }
        return rows * chipHeight + Math.max(0, rows - 1) * 6f * density;
    }

    private static void drawAvatar(Canvas canvas, MeQrProfile profile, RectF bounds, int textColor, Paint paint, float density) {
        Bitmap avatar = decode(profile.avatarPath);
        Path clip = new Path();
        clip.addOval(bounds, Path.Direction.CW);
        canvas.save();
        canvas.clipPath(clip);
        if (avatar != null) {
            paint.setAlpha(255);
            drawCenterCrop(canvas, avatar, bounds, paint);
        } else {
            paint.setColor(adjustAlpha(textColor, 0.14f));
            canvas.drawOval(bounds, paint);
            paint.setColor(textColor);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTypeface(Typeface.DEFAULT_BOLD);
            paint.setTextSize(28f * density);
            String name = profile.name == null ? "" : profile.name.trim();
            String initial = name.isEmpty() ? "M" : name.substring(0, 1);
            Paint.FontMetrics metrics = paint.getFontMetrics();
            canvas.drawText(initial, bounds.centerX(), bounds.centerY() - (metrics.ascent + metrics.descent) / 2f, paint);
        }
        canvas.restore();
        paint.setTextAlign(Paint.Align.LEFT);
    }

    static void drawRhodesRail(Canvas canvas, RectF bounds, int textColor, float density, boolean exchange) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(adjustAlpha(textColor, 0.86f));
        canvas.save();
        canvas.clipRect(bounds);
        canvas.drawRect(bounds, paint);
        float titleHeight = (exchange ? 64f : 72f) * density;
        float barcodeHeight = (exchange ? 86f : 92f) * density;
        float groupHeight = titleHeight + barcodeHeight + 66f * density;
        float top = bounds.top + (bounds.height() - groupHeight) / 2f;
        float center = bounds.centerX();
        paint.setColor(Color.argb(224, 255, 255, 255));
        paint.setTypeface(Typeface.create("sans-serif-black", Typeface.NORMAL));
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize((exchange ? 16f : 18f) * density);
        Paint.FontMetrics metrics = paint.getFontMetrics();
        float titleCenter = top + titleHeight / 2f;
        canvas.save();
        canvas.rotate(-90, center, titleCenter);
        canvas.drawText("MEQR", center, titleCenter - (metrics.ascent + metrics.descent) / 2f, paint);
        canvas.restore();
        float barcodeTop = top + titleHeight + 10f * density;
        float x = center - 26f * density;
        for (int i = 0; i < 12; i++) {
            float width = (i % 4 == 0 ? 4f : 2f) * density;
            paint.setColor(Color.argb(i % 3 == 0 ? 235 : 158, 255, 255, 255));
            canvas.drawRect(x, barcodeTop, x + width, barcodeTop + barcodeHeight, paint);
            x += width + 2f * density;
        }
        paint.setColor(Color.argb(224, 255, 255, 255));
        paint.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        paint.setFakeBoldText(true);
        paint.setStyle(Paint.Style.FILL_AND_STROKE);
        paint.setStrokeWidth(0.5f * density);
        paint.setTextSize(18f * density);
        metrics = paint.getFontMetrics();
        float dateCenter = barcodeTop + barcodeHeight + 33f * density;
        String[] date = new SimpleDateFormat("MM\ndd", Locale.US).format(new Date()).split("\n");
        float baseline = dateCenter - (metrics.ascent + metrics.descent) / 2f;
        canvas.drawText(date[0], center, baseline - 10f * density, paint);
        canvas.drawText(date[1], center, baseline + 10f * density, paint);
        canvas.restore();
    }

    private static String displayName(MeQrProfile profile, I18n i18n) {
        return profile.name == null || profile.name.trim().isEmpty() ? i18n.t("appName") : profile.name.trim();
    }

    static int parseColor(String hex, int fallback) {
        try {
            return Color.parseColor(hex == null || hex.trim().isEmpty() ? "#000000" : hex.trim());
        } catch (IllegalArgumentException exception) {
            return fallback;
        }
    }

    private static Bitmap decode(String path) {
        return path == null || path.isEmpty() || !new File(path).exists() ? null : BitmapFactory.decodeFile(path);
    }

    private static void drawCenterCrop(Canvas canvas, Bitmap bitmap, RectF destination, Paint paint) {
        float scale = Math.max(destination.width() / bitmap.getWidth(), destination.height() / bitmap.getHeight());
        float sourceWidth = destination.width() / scale;
        float sourceHeight = destination.height() / scale;
        float left = (bitmap.getWidth() - sourceWidth) / 2f;
        float top = (bitmap.getHeight() - sourceHeight) / 2f;
        Rect source = new Rect(Math.round(left), Math.round(top), Math.round(left + sourceWidth), Math.round(top + sourceHeight));
        canvas.drawBitmap(bitmap, source, destination, paint);
    }

    private static TextPaint textPaint(int color, float size, boolean bold) {
        TextPaint paint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(color);
        paint.setTextSize(size);
        paint.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        return paint;
    }

    private static void drawText(Canvas canvas, CharSequence text, TextPaint paint, float left, float top, float width, int maxLines) {
        if (text == null || text.toString().trim().isEmpty() || width <= 0) {
            return;
        }
        // 富文本的粗细由各 run 决定，避免标题默认粗体覆盖普通 run。
        if (text instanceof android.text.Spanned) paint.setTypeface(Typeface.DEFAULT);
        StaticLayout layout = StaticLayout.Builder.obtain(text, 0, text.length(), paint, Math.round(width))
                .setMaxLines(maxLines)
                .setEllipsize(android.text.TextUtils.TruncateAt.END)
                .build();
        canvas.save();
        canvas.translate(left, top);
        layout.draw(canvas);
        canvas.restore();
    }

    private static Path roundedClip(RectF bounds, float radius) {
        Path path = new Path();
        path.addRoundRect(bounds, radius, radius, Path.Direction.CW);
        return path;
    }

    private static void drawBorder(Canvas canvas, RectF bounds, float radius, String color, float density, Paint paint) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2f * density);
        paint.setColor(parseColor(color, Color.BLACK));
        float inset = paint.getStrokeWidth() / 2f;
        canvas.drawRoundRect(new RectF(inset, inset, bounds.right - inset, bounds.bottom - inset), radius, radius, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private static int adjustAlpha(int color, float alpha) {
        return Color.argb(Math.round(Color.alpha(color) * alpha), Color.red(color), Color.green(color), Color.blue(color));
    }

    private static int applyAlpha(int color, float alpha) {
        return Color.argb(Math.round(255 * Math.max(0f, Math.min(1f, alpha))), Color.red(color), Color.green(color), Color.blue(color));
    }

    private static int contrastColor(int color) {
        double luminance = (0.299 * Color.red(color) + 0.587 * Color.green(color) + 0.114 * Color.blue(color)) / 255.0;
        return luminance > 0.58 ? Color.BLACK : Color.WHITE;
    }
}

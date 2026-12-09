package com.lucasli.meqr;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.TextView;

// Inline on-card editor: drag with one finger, pinch to scale, twist to rotate.
// Decorations with more than 30% of their visible (non-transparent) area inside
// the safe zones bounce back with an orange warning. Positions commit on release.
final class CardDecorationOverlay extends FrameLayout {
    private static final float OVERLAP_LIMIT = 0.30f;

    interface Callbacks {
        void onCommit();
        void onDone();
    }

    private final DrawView drawView;

    CardDecorationOverlay(Activity activity, I18n i18n, MeQrProfile profile,
                          Bitmap card, RectF[] zones, Callbacks callbacks) {
        super(activity);
        drawView = new DrawView(activity, i18n, profile, card, zones, callbacks);
        addView(drawView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        android.widget.Button done = Ui.button(activity, i18n.t("done"));
        done.setTextColor(Color.WHITE);
        done.setTextSize(13);
        int pad = Ui.dp(activity, 8);
        done.setBackground(Ui.rounded(Ui.TEAL_DEEP, Ui.dp(activity, 16)));
        FrameLayout.LayoutParams doneParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        doneParams.gravity = Gravity.TOP | Gravity.END;
        doneParams.setMargins(pad, pad, pad, pad);
        addView(done, doneParams);
        done.setOnClickListener(v -> callbacks.onDone());

        TextView status = new TextView(activity);
        status.setTextSize(11);
        status.setTextColor(Color.WHITE);
        status.setGravity(Gravity.CENTER);
        status.setPadding(Ui.dp(activity, 10), Ui.dp(activity, 5), Ui.dp(activity, 10), Ui.dp(activity, 5));
        status.setBackground(Ui.rounded(Color.argb(150, 20, 24, 30), Ui.dp(activity, 14)));
        FrameLayout.LayoutParams statusParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        statusParams.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        statusParams.setMargins(pad, pad, pad, pad);
        addView(status, statusParams);
        drawView.statusBar = status;
        drawView.updateStatus(null);
    }

    private static final class DrawView extends View {
        private final I18n i18n;
        private final MeQrProfile profile;
        private final Bitmap card;
        private final RectF[] zones;
        private final Callbacks callbacks;
        private final int halo;
        TextView statusBar;

        private final Bitmap[] images = new Bitmap[3];
        private final CardRenderer.DecorationMask[] masks = new CardRenderer.DecorationMask[3];
        private final float[] liveX = new float[3];
        private final float[] liveY = new float[3];
        private final float[] liveScale = new float[3];
        private final float[] liveRotation = new float[3];
        private final boolean[] present = new boolean[3];

        private float mapScale = 1f, mapX = 0f, mapY = 0f;
        private int activeSlot = -1;
        private int activePointer = -1;
        private float lastTouchX, lastTouchY;
        private float startX, startY, startScale, startRotation;
        private boolean pinching;
        private float pinchDistance, pinchAngle;
        private int selectedSlot = -1;
        private float overlap;
        private boolean rejected;
        private android.animation.ValueAnimator bounce;

        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Paint zonePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF scratch = new RectF();

        DrawView(Context context, I18n i18n, MeQrProfile profile, Bitmap card, RectF[] zones, Callbacks callbacks) {
            super(context);
            this.i18n = i18n;
            this.profile = profile;
            this.card = card;
            this.zones = zones;
            this.callbacks = callbacks;
            halo = Ui.dp(context, 30);
            for (CardDecoration decoration : profile.cardDecorations) {
                Bitmap image = BitmapFactory.decodeFile(decoration.imagePath);
                if (image == null) continue;
                int slot = decoration.slot;
                images[slot] = image;
                masks[slot] = CardRenderer.DecorationMask.from(image);
                present[slot] = true;
                float[] center = CardRenderer.decorationCenter(profile, decoration, card.getWidth(), cardHeight());
                liveX[slot] = center[0];
                liveY[slot] = center[1];
                liveScale[slot] = decoration.scale;
                liveRotation[slot] = decoration.rotation;
            }
            setContentDescription(i18n.t("cardDecorationOnCard"));
        }

        @Override
        protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
            mapScale = Math.min(width / (float) card.getWidth(), height / (float) card.getHeight());
            mapX = (width - card.getWidth() * mapScale) / 2f;
            mapY = (height - card.getHeight() * mapScale) / 2f;
        }

        private int cardHeight() {
            return card.getHeight();
        }

        private float baseSide(int slot) {
            return card.getWidth() * 0.22f;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            String[] labels = {i18n.t("cardZoneHeader"), i18n.t("cardZoneQr"), i18n.t("cardZonePlatform"), i18n.t("cardZoneTag")};
            float density = getResources().getDisplayMetrics().density;
            if (zones != null) {
                for (int i = 0; i < zones.length && i < labels.length; i++) {
                    RectF zone = zones[i];
                    if (zone == null || zone.isEmpty()) continue;
                    scratch.set(zone.left * mapScale + mapX, zone.top * mapScale + mapY,
                            zone.right * mapScale + mapX, zone.bottom * mapScale + mapY);
                    zonePaint.setStyle(Paint.Style.FILL);
                    zonePaint.setColor(Color.argb(40, 255, 140, 0));
                    canvas.drawRoundRect(scratch, 6 * density, 6 * density, zonePaint);
                    zonePaint.setStyle(Paint.Style.STROKE);
                    zonePaint.setStrokeWidth(density);
                    zonePaint.setColor(Color.argb(190, 255, 140, 0));
                    canvas.drawRoundRect(scratch, 6 * density, 6 * density, zonePaint);
                    zonePaint.setStyle(Paint.Style.FILL);
                    textPaint.setTextSize(8 * density);
                    textPaint.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
                    textPaint.setColor(Color.argb(230, 255, 140, 0));
                    canvas.drawText(labels[i], scratch.left + 3 * density, scratch.top + 10 * density, textPaint);
                }
            }
            for (int slot = 0; slot < 3; slot++) {
                if (!present[slot]) continue;
                Bitmap image = images[slot];
                float side = baseSide(slot) * liveScale[slot];
                float factor = Math.min(side / image.getWidth(), side / image.getHeight());
                float centerX = liveX[slot] * mapScale + mapX;
                float centerY = liveY[slot] * mapScale + mapY;
                float halfWidth = image.getWidth() * factor * mapScale / 2f;
                float halfHeight = image.getHeight() * factor * mapScale / 2f;
                canvas.save();
                canvas.rotate(liveRotation[slot], centerX, centerY);
                paint.setShadowLayer(5 * density, 0, 3 * density, 0x38000000);
                scratch.set(centerX - halfWidth, centerY - halfHeight, centerX + halfWidth, centerY + halfHeight);
                canvas.drawBitmap(image, null, scratch, paint);
                paint.clearShadowLayer();
                canvas.restore();
                if (slot == selectedSlot) {
                    float half = Math.max(halfWidth, halfHeight) + 6 * density;
                    zonePaint.setStyle(Paint.Style.STROKE);
                    zonePaint.setStrokeWidth(1.5f * density);
                    zonePaint.setColor(Ui.TEAL);
                    scratch.set(centerX - half, centerY - half, centerX + half, centerY + half);
                    canvas.drawRoundRect(scratch, 8 * density, 8 * density, zonePaint);
                }
            }
        }

        private int hitSlot(float viewX, float viewY) {
            for (int slot = 2; slot >= 0; slot--) {
                if (!present[slot]) continue;
                float half = baseSide(slot) * liveScale[slot] * mapScale / 2f + halo;
                float centerX = liveX[slot] * mapScale + mapX;
                float centerY = liveY[slot] * mapScale + mapY;
                if (Math.abs(viewX - centerX) <= half && Math.abs(viewY - centerY) <= half) return slot;
            }
            return -1;
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    if (bounce != null) bounce.cancel();
                    activeSlot = hitSlot(event.getX(), event.getY());
                    activePointer = event.getPointerId(0);
                    lastTouchX = event.getX();
                    lastTouchY = event.getY();
                    if (activeSlot >= 0) {
                        selectedSlot = activeSlot;
                        startX = liveX[activeSlot];
                        startY = liveY[activeSlot];
                        startScale = liveScale[activeSlot];
                        startRotation = liveRotation[activeSlot];
                        pinching = false;
                        rejected = false;
                        updateStatus(null);
                        invalidate();
                    }
                    return true;
                case MotionEvent.ACTION_POINTER_DOWN:
                    if (activeSlot >= 0 && event.getPointerCount() == 2) {
                        pinching = true;
                        pinchDistance = distance(event);
                        pinchAngle = angle(event);
                        startScale = liveScale[activeSlot];
                        startRotation = liveRotation[activeSlot];
                        startX = liveX[activeSlot];
                        startY = liveY[activeSlot];
                    }
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (activeSlot < 0) return true;
                    if (pinching && event.getPointerCount() >= 2) {
                        float scale = startScale * distance(event) / Math.max(1f, pinchDistance);
                        liveScale[activeSlot] = Math.max(0.6f, Math.min(1.25f, scale));
                        float rotation = startRotation + (float) Math.toDegrees(angle(event) - pinchAngle);
                        liveRotation[activeSlot] = Math.max(-180, Math.min(180, rotation));
                    } else {
                        int pointerIndex = event.findPointerIndex(activePointer);
                        if (pointerIndex < 0) return true;
                        float x = event.getX(pointerIndex);
                        float y = event.getY(pointerIndex);
                        liveX[activeSlot] = clampLive(liveX[activeSlot] + (x - lastTouchX) / mapScale, card.getWidth());
                        liveY[activeSlot] = clampLive(liveY[activeSlot] + (y - lastTouchY) / mapScale, cardHeight());
                        lastTouchX = x;
                        lastTouchY = y;
                    }
                    overlap = currentOverlap();
                    updateStatus(null);
                    invalidate();
                    return true;
                case MotionEvent.ACTION_POINTER_UP:
                    if (event.getPointerCount() == 2) {
                        pinching = false;
                        int remaining = event.getActionIndex() == 0 ? 1 : 0;
                        activePointer = event.getPointerId(remaining);
                        lastTouchX = event.getX(remaining);
                        lastTouchY = event.getY(remaining);
                        startX = liveX[activeSlot];
                        startY = liveY[activeSlot];
                        startScale = liveScale[activeSlot];
                        startRotation = liveRotation[activeSlot];
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                    if (activeSlot >= 0) finishGesture();
                    activeSlot = -1;
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    if (activeSlot >= 0) {
                        bounceBack(activeSlot);
                        activeSlot = -1;
                    }
                    return true;
                default:
                    return true;
            }
        }

        private static float clampLive(float value, float span) {
            return Math.max(-0.05f * span, Math.min(1.05f * span, value));
        }

        private float currentOverlap() {
            if (activeSlot < 0) return overlap;
            return CardRenderer.zoneOverlap(liveX[activeSlot], liveY[activeSlot],
                    baseSide(activeSlot) * liveScale[activeSlot], masks[activeSlot], zones);
        }

        private void finishGesture() {
            int slot = activeSlot;
            float ratio = currentOverlap();
            overlap = ratio;
            if (ratio > OVERLAP_LIMIT) {
                bounceBack(slot);
                return;
            }
            CardDecoration decoration = profile.decoration(slot);
            if (decoration != null) {
                decoration.setPosition(liveX[slot] / card.getWidth(), liveY[slot] / cardHeight());
                decoration.scale = liveScale[slot];
                decoration.rotation = liveRotation[slot];
                callbacks.onCommit();
            }
            performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);
            updateStatus(null);
            invalidate();
        }

        private void bounceBack(int slot) {
            float fromX = liveX[slot], fromY = liveY[slot];
            float fromScale = liveScale[slot], fromRotation = liveRotation[slot];
            rejected = true;
            performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
            updateStatus(i18n.t("cardDecorationDropRejected"));
            bounce = android.animation.ValueAnimator.ofFloat(0f, 1f);
            bounce.setDuration(180);
            bounce.setInterpolator(new DecelerateInterpolator());
            bounce.addUpdateListener(animation -> {
                float progress = (Float) animation.getAnimatedValue();
                liveX[slot] = fromX + (startX - fromX) * progress;
                liveY[slot] = fromY + (startY - fromY) * progress;
                liveScale[slot] = fromScale + (startScale - fromScale) * progress;
                liveRotation[slot] = fromRotation + (startRotation - fromRotation) * progress;
                invalidate();
            });
            bounce.start();
        }

        void updateStatus(String warning) {
            if (statusBar == null) return;
            if (warning != null) {
                statusBar.setText("⚠ " + warning);
                statusBar.setTextColor(Color.rgb(255, 160, 60));
                return;
            }
            if (selectedSlot >= 0 && present[selectedSlot]) {
                int percent = Math.round(overlap * 100);
                statusBar.setText(i18n.t("cardDecoration") + " " + (selectedSlot + 1)
                        + " · " + i18n.t("cardDecorationOverlap") + " " + percent + "%"
                        + " · " + i18n.t("cardDecorationOverlapLimit"));
                statusBar.setTextColor(percent <= 30 ? Color.rgb(140, 230, 160) : Color.rgb(255, 160, 60));
            } else {
                statusBar.setText(i18n.t("cardDecorationDragHint"));
                statusBar.setTextColor(Color.WHITE);
            }
        }

        private static float distance(MotionEvent event) {
            float dx = event.getX(0) - event.getX(1);
            float dy = event.getY(0) - event.getY(1);
            return (float) Math.sqrt(dx * dx + dy * dy);
        }

        private static float angle(MotionEvent event) {
            return (float) Math.atan2(event.getY(1) - event.getY(0), event.getX(1) - event.getX(0));
        }
    }
}

package com.lucasli.meqr;

import android.content.Context;
import android.graphics.*;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import java.util.ArrayList;
import java.util.List;

/**
 * Standalone fit-center preview and gesture layer. Canvas dimensions must equal the export
 * dimensions (e.g. 1080x1440), even if the supplied foreground bitmap is downsampled.
 * Foreground must exclude decorations; for image mode it must also have a transparent
 * background so the locally transformed background remains visible beneath the card.
 * Bitmaps passed by the caller remain caller-owned. Decoded decorations share a cache.
 * Overlay this on an equally sized/padded FIT_CENTER ImageView, or use it as the preview.
 * No state/persistence objects are mutated. Only ACTION_UP publishes detached snapshots.
 *
 * <p>Interaction mirrors the iOS 1.9.0 generator: orange safety-zone indicators, tap
 * zones to edit, a 2-second sticker selection window with an expanded hot area, and
 * direction-locked vertical scaling while the sticker is selected. Gestures only mutate
 * local copies so dragging never rebuilds the preview mid-gesture.</p>
 */
public final class ShareCardPreviewOverlay extends View {
    public static final int ZONE_AVATAR = ShareCardRenderer.ZONE_AVATAR;
    public static final int ZONE_NAME = ShareCardRenderer.ZONE_NAME;
    public static final int ZONE_BIO = ShareCardRenderer.ZONE_BIO;
    public static final int ZONE_TAGS = ShareCardRenderer.ZONE_TAGS;
    public static final int ZONE_QR = ShareCardRenderer.ZONE_QR;
    public static final int ZONE_COUNT = ShareCardRenderer.ZONE_COUNT;

    private static final float MIN_VISIBLE_RATIO = 0.30f;
    private static final long SELECTION_MS = 2000L;
    private static final int ORANGE = 0xFFFF8C00;

    public interface Callbacks {
        void onDecorationGestureBegin(ShareCardState.DecorationLayout layout, float visibleRatio);
        void onDecorationGestureEnd(List<ShareCardState.DecorationLayout> layouts,
                                    ShareCardState.DecorationLayout changed, float visibleRatio);
        void onDecorationVisibilityChanged(int slot, ShareCardState.DecorationLayout layout,
                                           boolean unsafe);
        void onDecorationReset(ShareCardState.DecorationLayout layout);
        void onBackgroundGestureEnd(float scale, float offsetX, float offsetY);
        void onZoneTap(int zone);
        void onBackgroundTap();
    }

    // 缓存不主动 recycle：仍在显示的 Overlay 可能持有被淘汰的图片。
    private static final android.util.LruCache<String, Bitmap> IMAGE_CACHE =
            new android.util.LruCache<String, Bitmap>(8 * 1024 * 1024) {
                @Override protected int sizeOf(String key, Bitmap value) { return value.getByteCount(); }
            };
    private String backgroundColor = "#FFFFFF";
    void setBackgroundColorHex(String color) { backgroundColor = color; }
    private volatile boolean released;
    private final int canvasWidth, canvasHeight;
    private final Bitmap foreground, background;
    private final Callbacks callbacks;
    private final List<ShareCardState.DecorationLayout> live = new ArrayList<>();
    private final List<Bitmap> images = new ArrayList<>();
    private final RectF[] zones = new RectF[ZONE_COUNT];
    private final String[] zoneLabels = new String[ZONE_COUNT];
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint zonePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint zoneTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Handler selectionHandler = new Handler(Looper.getMainLooper());
    private float mapScale = 1, mapX, mapY;
    private float bgScale, bgX, bgY;
    private int target = -1, pointerA = -1, pointerB = -1;
    private boolean dragging, changed, gestureStarted, gestureActive;
    private float lastX, lastY, lastDistance, lastAngle, downX, downY;
    private List<ShareCardState.DecorationLayout> before;
    private float beforeScale, beforeX, beforeY;
    private int selectedTarget = -1;
    private Runnable selectionExpiry;
    private long lastTapTime;
    private int lastTapTarget = -1;
    private int unsafeTarget = -1;
    private boolean unsafeState;

    public ShareCardPreviewOverlay(Context context, int canvasWidth, int canvasHeight,
            Bitmap foreground, Bitmap background, List<ShareCardState.DecorationLayout> layouts,
            ShareCardState.BackgroundTransform transform, RectF[] normalizedZones,
            String[] labels, Callbacks callbacks) {
        super(context);
        if (canvasWidth <= 0 || canvasHeight <= 0 || callbacks == null)
            throw new IllegalArgumentException("Canvas dimensions and callbacks required");
        this.canvasWidth = canvasWidth; this.canvasHeight = canvasHeight;
        this.foreground = foreground; this.background = background; this.callbacks = callbacks;
        if (normalizedZones != null) {
            for (int i = 0; i < ZONE_COUNT && i < normalizedZones.length; i++) {
                RectF zone = normalizedZones[i];
                if (zone != null && !zone.isEmpty() && zone.width() > 0 && zone.height() > 0) {
                    zones[i] = new RectF(zone);
                }
            }
        }
        if (labels != null) {
            for (int i = 0; i < ZONE_COUNT && i < labels.length; i++) {
                zoneLabels[i] = labels[i] == null ? "" : labels[i];
            }
        }
        if (layouts != null) for (ShareCardState.DecorationLayout value : layouts) {
            if (value == null) continue;
            live.add(copy(value));
            images.add(null);
        }
        bgScale = transform == null ? 1 : transform.getScale();
        bgX = transform == null ? 0 : transform.getOffsetX();
        bgY = transform == null ? 0 : transform.getOffsetY();
        clampBackground();
        // 串行后台采样解码，避免在构造 View 时阻塞主线程。
        final List<ShareCardState.DecorationLayout> pending = snapshot();
        // 预览每次刷新都会重建 Overlay：先同步查一遍缓存，命中就直接显示，
        // 否则贴纸要等后台解码，拖动滑杆时会一闪一闪。
        final List<Integer> misses = new ArrayList<>();
        for (int i = 0; i < pending.size(); i++) {
            if (pending.get(i).isHidden()) continue;
            String path = pending.get(i).getImagePath();
            int target = Math.max(1, Math.round(canvasWidth * .55f));
            String key = path + "|" + target;
            synchronized (IMAGE_CACHE) {
                Bitmap cached = IMAGE_CACHE.get(key);
                if (cached != null) images.set(i, cached);
                else misses.add(i);
            }
        }
        if (!misses.isEmpty()) new Thread(() -> {
            for (int m = 0; m < misses.size() && !released; m++) {
                final int slot = misses.get(m);
                Bitmap decoded = null;
                try {
                    String path = pending.get(slot).getImagePath();
                    int target = Math.max(1, Math.round(canvasWidth * .55f));
                    String key = path + "|" + target;
                    synchronized (IMAGE_CACHE) {
                        decoded = IMAGE_CACHE.get(key);
                        if (decoded == null) {
                            decoded = ShareCardRenderer.decode(path, target);
                            if (decoded != null) IMAGE_CACHE.put(key, decoded);
                        }
                    }
                } catch (RuntimeException | OutOfMemoryError ignored) {
                    // 单个贴纸失败不影响已有预览。
                }
                final Bitmap image = decoded;
                post(() -> {
                    if (released || slot >= images.size()) return;
                    images.set(slot, image);
                    invalidate();
                });
            }
        }, "share-card-stickers").start();
        setContentDescription("扩列图预览：点头像/文字编辑，拖动、缩放和旋转 QQ 人");
    }

    private static ShareCardState.DecorationLayout copy(ShareCardState.DecorationLayout v) {
        return new ShareCardState.DecorationLayout(v.getSlot(), v.getImagePath(), v.getX(),
                v.getY(), v.getScale(), v.getRotation(), v.isHidden());
    }
    private List<ShareCardState.DecorationLayout> snapshot() {
        List<ShareCardState.DecorationLayout> result = new ArrayList<>();
        for (ShareCardState.DecorationLayout v : live) result.add(copy(v));
        return result;
    }
    private void updateMapping() {
        mapScale = Math.min((getWidth()-getPaddingLeft()-getPaddingRight())/(float)canvasWidth,
                (getHeight()-getPaddingTop()-getPaddingBottom())/(float)canvasHeight);
        mapX = getPaddingLeft()+(getWidth()-getPaddingLeft()-getPaddingRight()-canvasWidth*mapScale)/2;
        mapY = getPaddingTop()+(getHeight()-getPaddingTop()-getPaddingBottom()-canvasHeight*mapScale)/2;
    }
    @Override protected void onDraw(Canvas c) {
        super.onDraw(c); updateMapping();
        if (mapScale <= 0) return;
        int save = c.save(); c.translate(mapX,mapY); c.scale(mapScale,mapScale);
        c.clipRect(0,0,canvasWidth,canvasHeight);
        if (background != null) {
            ShareCardRenderer.drawBackgroundBase(c,backgroundColor,canvasWidth,canvasHeight);
            float factor = coverScale()*bgScale;
            float w = background.getWidth()*factor, h = background.getHeight()*factor;
            float x = canvasWidth/2f+bgX*canvasWidth, y = canvasHeight/2f+bgY*canvasHeight;
            c.drawBitmap(background,null,new RectF(x-w/2,y-h/2,x+w/2,y+h/2),paint);
        }
        if (foreground != null) c.drawBitmap(foreground,null,new RectF(0,0,canvasWidth,canvasHeight),paint);
        drawZones(c);
        float density = getResources().getDisplayMetrics().density;
        for (int i=0;i<live.size();i++) {
            ShareCardState.DecorationLayout v=live.get(i); Bitmap image=images.get(i);
            if (v.isHidden() || image==null) continue;
            float w=canvasWidth*.22f*v.getScale(), h=w*image.getHeight()/image.getWidth();
            float cx=v.getX()*canvasWidth, cy=v.getY()*canvasHeight;
            int s=c.save(); c.translate(cx,cy); c.rotate(v.getRotation());
            c.drawBitmap(image,null,new RectF(-w/2,-h/2,w/2,h/2),paint);
            if (i==selectedTarget || (gestureActive && i==target)) {
                float inset = 6f*density/mapScale;
                float stroke = 1.5f*density/mapScale;
                float radius = 6f*density/mapScale;
                zonePaint.setStyle(Paint.Style.STROKE);
                zonePaint.setStrokeWidth(stroke);
                zonePaint.setColor(0xBFFF8C00);
                RectF frame=new RectF(-w/2-inset,-h/2-inset,w/2+inset,h/2+inset);
                c.drawRoundRect(frame,radius,radius,zonePaint);
            }
            c.restoreToCount(s);
        }
        c.restoreToCount(save);
    }

    /** 内容安全区 indicator：与主卡片装饰编辑器同款的橙色分区框。 */
    private void drawZones(Canvas c) {
        float density = getResources().getDisplayMetrics().density;
        float inv = 1f / Math.max(0.0001f, mapScale);
        float radius = 6f * density * inv;
        float stroke = density * inv;
        float textSize = 8f * density * inv;
        for (int i = 0; i < ZONE_COUNT; i++) {
            RectF zone = zones[i];
            if (zone == null) continue;
            RectF rect = new RectF(zone.left*canvasWidth, zone.top*canvasHeight,
                    zone.right*canvasWidth, zone.bottom*canvasHeight);
            if (rect.width() <= 0 || rect.height() <= 0) continue;
            zonePaint.setStyle(Paint.Style.FILL);
            zonePaint.setColor(Color.argb(40, 255, 140, 0));
            c.drawRoundRect(rect, radius, radius, zonePaint);
            zonePaint.setStyle(Paint.Style.STROKE);
            zonePaint.setStrokeWidth(stroke);
            zonePaint.setColor(Color.argb(190, 255, 140, 0));
            c.drawRoundRect(rect, radius, radius, zonePaint);
            zonePaint.setStyle(Paint.Style.FILL);
            String label = zoneLabels[i];
            if (label == null || label.isEmpty()) continue;
            zoneTextPaint.setTextSize(textSize);
            zoneTextPaint.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            zoneTextPaint.setColor(Color.argb(230, 255, 140, 0));
            float tx = rect.left + 3f * density * inv;
            float ty = rect.top + 10f * density * inv;
            c.drawText(label, tx, Math.max(ty, textSize), zoneTextPaint);
        }
    }

    private int hit(float x,float y) {
        float density = getResources().getDisplayMetrics().density;
        for(int i=live.size()-1;i>=0;i--) {
            ShareCardState.DecorationLayout v=live.get(i); Bitmap image=images.get(i);
            if(v.isHidden() || image==null)continue;
            float dx=x-v.getX()*canvasWidth, dy=y-v.getY()*canvasHeight;
            double a=Math.toRadians(-v.getRotation());
            float rx=(float)(dx*Math.cos(a)-dy*Math.sin(a));
            float ry=(float)(dx*Math.sin(a)+dy*Math.cos(a));
            float w=canvasWidth*.22f*v.getScale(), h=w*image.getHeight()/image.getWidth();
            // 选中后的热区外扩约 60pt（屏幕密度换算到画布坐标）。
            float halo = (i==selectedTarget ? 60f : 12f) * density / mapScale;
            if(Math.abs(rx)<=w/2+halo && Math.abs(ry)<=h/2+halo) return i;
        }
        return -1;
    }
    private float coverScale() {
        return background==null?1:Math.max(canvasWidth/(float)background.getWidth(),canvasHeight/(float)background.getHeight());
    }
    private void clampBackground() {
        bgScale=clamp(bgScale,1,3);
        if(background==null){bgX=bgY=0;return;}
        float s=coverScale()*bgScale;
        float maxX=Math.max(0,(background.getWidth()*s-canvasWidth)/2/canvasWidth);
        float maxY=Math.max(0,(background.getHeight()*s-canvasHeight)/2/canvasHeight);
        bgX=clamp(bgX,-maxX,maxX); bgY=clamp(bgY,-maxY,maxY);
    }
    private static float clamp(float n,float min,float max) {return Math.max(min,Math.min(max,n));}
    private static float degrees(float n) {
        n=(n+180)%360; if(n<0)n+=360; return n-180;
    }

    /** Tap zones are checked in canvas coordinates using the renderer's real rectangles. */
    private int zoneAt(float x,float y) {
        for (int i = 0; i < ZONE_COUNT; i++) {
            RectF zone = zones[i];
            if (zone == null) continue;
            if (x >= zone.left*canvasWidth && x <= zone.right*canvasWidth
                    && y >= zone.top*canvasHeight && y <= zone.bottom*canvasHeight) return i;
        }
        return -1;
    }

    /** 手势开始：记下父层需要的上一位置，并刷新 2 秒缩放窗口。 */
    private void startDecorationGesture(int index) {
        if (index < 0 || index >= live.size()) return;
        gestureStarted = true;
        gestureActive = true;
        lastTapTarget = -1;
        lastTapTime = 0;
        if (selectedTarget == index) refreshSelection();
        ShareCardState.DecorationLayout layout = live.get(index);
        unsafeTarget = index;
        unsafeState = visibleRatio(layout, images.get(index)) < MIN_VISIBLE_RATIO;
        if (callbacks != null) callbacks.onDecorationGestureBegin(copy(layout),
                visibleRatio(layout, images.get(index)));
    }

    private void checkVisibility(int index) {
        if (index < 0 || index >= live.size()) return;
        float ratio = visibleRatio(live.get(index), images.get(index));
        boolean nowUnsafe = ratio < MIN_VISIBLE_RATIO;
        if (index != unsafeTarget) {
            unsafeTarget = index;
            unsafeState = nowUnsafe;
            if (callbacks != null) callbacks.onDecorationVisibilityChanged(
                    live.get(index).getSlot(), copy(live.get(index)), nowUnsafe);
        } else if (nowUnsafe != unsafeState) {
            unsafeState = nowUnsafe;
            if (callbacks != null) callbacks.onDecorationVisibilityChanged(
                    live.get(index).getSlot(), copy(live.get(index)), nowUnsafe);
        }
    }

    /** 只限制中心最多越界一个贴纸尺寸，允许贴边和部分移出画布。 */
    private void bound(ShareCardState.DecorationLayout value, int index) {
        Bitmap image = index >= 0 && index < images.size() ? images.get(index) : null;
        if (image == null) return;
        double angle = Math.toRadians(value.getRotation());
        float width = canvasWidth * .22f * value.getScale();
        float height = width * image.getHeight() / Math.max(1, image.getWidth());
        float boxW = (float) (Math.abs(Math.cos(angle)) * width + Math.abs(Math.sin(angle)) * height);
        float boxH = (float) (Math.abs(Math.sin(angle)) * width + Math.abs(Math.cos(angle)) * height);
        float marginX = boxW / canvasWidth;
        float marginY = boxH / canvasHeight;
        value.setX(clamp(value.getX(), -marginX, 1f + marginX));
        value.setY(clamp(value.getY(), -marginY, 1f + marginY));
    }

    /** Double-tap reset: back to the default lower row, upright and 100%. */
    private ShareCardState.DecorationLayout resetLayout(int index) {
        if (index < 0 || index >= live.size()) return null;
        ShareCardState.DecorationLayout value = live.get(index);
        int slot = value.getSlot();
        value.setX(0.18f + (slot % 3) * 0.12f);
        value.setY(0.82f);
        value.setScale(1f);
        value.setRotation(0f);
        bound(value, index);
        invalidate();
        return copy(value);
    }

    /** Visible fraction of the rotated sticker rectangle inside the canvas. */
    private float visibleRatio(ShareCardState.DecorationLayout layout, Bitmap image) {
        if (image == null || image.getWidth() <= 0) return 1f;
        float width = canvasWidth * .22f * layout.getScale();
        float height = width * image.getHeight() / (float) image.getWidth();
        if (width <= 0 || height <= 0) return 1f;
        double angle = Math.toRadians(layout.getRotation());
        float cx = layout.getX() * canvasWidth, cy = layout.getY() * canvasHeight;
        float cos = (float) Math.cos(angle), sin = (float) Math.sin(angle);
        List<PointF> polygon = new ArrayList<>(8);
        polygon.add(new PointF(cx + (-width/2)*cos - (-height/2)*sin, cy + (-width/2)*sin + (-height/2)*cos));
        polygon.add(new PointF(cx + ( width/2)*cos - (-height/2)*sin, cy + ( width/2)*sin + (-height/2)*cos));
        polygon.add(new PointF(cx + ( width/2)*cos - ( height/2)*sin, cy + ( width/2)*sin + ( height/2)*cos));
        polygon.add(new PointF(cx + (-width/2)*cos - ( height/2)*sin, cy + (-width/2)*sin + ( height/2)*cos));
        for (int edge = 0; edge < 4; edge++) {
            List<PointF> input = polygon;
            polygon = new ArrayList<>(input.size() + 2);
            if (input.isEmpty()) return 0f;
            PointF previous = input.get(input.size() - 1);
            for (PointF point : input) {
                float a = edgeDistance(previous, edge), b = edgeDistance(point, edge);
                if ((a >= 0) != (b >= 0)) {
                    float t = a / (a - b);
                    polygon.add(new PointF(previous.x + (point.x - previous.x) * t,
                            previous.y + (point.y - previous.y) * t));
                }
                if (b >= 0) polygon.add(point);
                previous = point;
            }
        }
        if (polygon.size() < 3) return 0f;
        float area = 0;
        for (int index = 0; index < polygon.size(); index++) {
            PointF point = polygon.get(index);
            PointF next = polygon.get((index + 1) % polygon.size());
            area += point.x * next.y - next.x * point.y;
        }
        return Math.min(1f, Math.abs(area) / (2f * width * height));
    }

    private float edgeDistance(PointF point, int edge) {
        switch (edge) {
            case 0: return point.x;
            case 1: return canvasWidth - point.x;
            case 2: return point.y;
            default: return canvasHeight - point.y;
        }
    }

    /** Baseline uses pointer IDs, never assumes pointer array ordering stays unchanged. */
    private boolean baseline(MotionEvent e, boolean apply) {
        int a=e.findPointerIndex(pointerA), b=e.findPointerIndex(pointerB);
        if(a<0)return false;
        float x=e.getX(a),y=e.getY(a),distance=0,angle=0;
        if(b>=0) {
            x=(x+e.getX(b))/2; y=(y+e.getY(b))/2;
            float dx=e.getX(b)-e.getX(a),dy=e.getY(b)-e.getY(a);
            distance=(float)Math.hypot(dx,dy);angle=(float)Math.toDegrees(Math.atan2(dy,dx));
        }
        if(apply) {
            // Both display and commit use these SAME normalized export-canvas values.
            float dx=x-lastX,dy=y-lastY;
            float ratio=b>=0 && lastDistance>1?distance/lastDistance:1;
            float rotationDelta=b>=0?degrees(angle-lastAngle):0;
            boolean movedNow = Math.abs(dx) > 0.35f || Math.abs(dy) > 0.35f
                    || Math.abs(ratio - 1f) > 0.0001f || Math.abs(rotationDelta) > 0.01f;
            if(target>=0) {
                ShareCardState.DecorationLayout v=live.get(target);
                if(movedNow && !gestureStarted) startDecorationGesture(target);
                // 选中后竖直方向拖动 = 地图式缩放（方向锁，300pt 一倍）。
                boolean verticalLock = selectedTarget == target && b < 0
                        && Math.abs(dy) > Math.abs(dx);
                if (verticalLock) {
                    float density = getResources().getDisplayMetrics().density;
                    v.setScale(v.getScale() * (float) Math.pow(2, -dy / (300f * density)));
                } else {
                    v.setX(v.getX() + dx / mapScale / canvasWidth);
                    v.setY(v.getY() + dy / mapScale / canvasHeight);
                }
                if (b >= 0) {
                    v.setScale(v.getScale() * ratio);
                    v.setRotation(degrees(v.getRotation() + rotationDelta));
                }
                bound(v, target);
                if (movedNow) checkVisibility(target);
                changed |= movedNow;
                invalidate();
            } else if (background!=null) {
                float old=bgScale; bgScale=clamp(bgScale*ratio,1,3);
                float zoom=bgScale/old;
                // Keep the image point under the pinch centroid anchored during zoom.
                float px=(x-mapX)/mapScale/canvasWidth-.5f;
                float py=(y-mapY)/mapScale/canvasHeight-.5f;
                bgX=px-(px-bgX-dx/mapScale/canvasWidth)*zoom;
                bgY=py-(py-bgY-dy/mapScale/canvasHeight)*zoom;
                clampBackground();
                changed |= movedNow;
                invalidate();
            }
        }
        lastX=x;lastY=y;lastDistance=distance;lastAngle=angle;return true;
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        switch(e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                updateMapping();if(mapScale<=0)return false;
                float x=(e.getX()-mapX)/mapScale,y=(e.getY()-mapY)/mapScale;
                if(x<0||x>canvasWidth||y<0||y>canvasHeight)return false;
                target=hit(x,y);
                // 点到另一张未选中的贴纸时结束旧的 2 秒缩放窗口；拖动本身不选中。
                if(target>=0 && target!=selectedTarget) clearSelection();
                before=snapshot(); beforeScale=bgScale;beforeX=bgX;beforeY=bgY;
                pointerA=e.getPointerId(0);pointerB=-1;dragging=true;changed=false;
                gestureStarted=false;gestureActive=false;
                downX=e.getX();downY=e.getY();
                baseline(e,false);
                if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            case MotionEvent.ACTION_POINTER_DOWN:
                if(!dragging)return false;
                if(pointerB<0){
                    pointerB=e.getPointerId(e.getActionIndex());
                    baseline(e,false);
                    changed=true; // 多指按下本身就是缩放/旋转意图。
                }return true;
            case MotionEvent.ACTION_MOVE:
                if(!dragging)return false;
                baseline(e,true);
                return true;
            case MotionEvent.ACTION_POINTER_UP:
                if(!dragging)return false;
                int lifted=e.getPointerId(e.getActionIndex());
                if(lifted==pointerA || lifted==pointerB) {
                    pointerA=pointerB=-1;
                    for(int i=0;i<e.getPointerCount();i++)if(i!=e.getActionIndex()) {
                        if(pointerA<0)pointerA=e.getPointerId(i);else if(pointerB<0)pointerB=e.getPointerId(i);
                    }
                    baseline(e,false);
                }return true;
            case MotionEvent.ACTION_UP:
                if(!dragging)return false;
                baseline(e,true);
                boolean decoration=target>=0,commit=changed;
                float ratio=1;
                ShareCardState.DecorationLayout changedLayout=null;
                List<ShareCardState.DecorationLayout> published=null;
                if(decoration && target<live.size()) {
                    ratio=visibleRatio(live.get(target), images.get(target));
                    changedLayout=copy(live.get(target));
                    published=snapshot();
                }
                float tapX=(downX-mapX)/mapScale,tapY=(downY-mapY)/mapScale;
                boolean wasBackgroundTap=target<0;
                int backgroundTarget=target;
                int tappedSticker=target;
                List<ShareCardState.DecorationLayout> beforeTap=before;
                endTouch();
                if(commit){
                    if(decoration && changedLayout!=null) callbacks.onDecorationGestureEnd(
                            published, changedLayout, ratio);
                    else if(backgroundTarget<0 && background!=null)
                        callbacks.onBackgroundGestureEnd(bgScale,bgX,bgY);
                    invalidate();
                } else {
                    // 轻点未移动：回滚手势期间的微小抖动，再处理点选/分区。
                    if (beforeTap != null) {
                        live.clear();live.addAll(beforeTap);
                    }
                    bgScale=beforeScale;bgX=beforeX;bgY=beforeY;
                    performClick();
                    if(decoration) {
                        long now=SystemClock.uptimeMillis();
                        if(tappedSticker==lastTapTarget
                                && now-lastTapTime<=ViewConfiguration.getDoubleTapTimeout()) {
                            lastTapTarget=-1;
                            lastTapTime=0;
                            ShareCardState.DecorationLayout reset=resetLayout(tappedSticker);
                            clearSelection();
                            if(reset!=null) callbacks.onDecorationReset(reset);
                        } else {
                            selectedTarget=tappedSticker;
                            refreshSelection();
                            lastTapTarget=tappedSticker;
                            lastTapTime=now;
                        }
                    } else if(wasBackgroundTap) {
                        lastTapTarget=-1;
                        int zone=zoneAt(tapX,tapY);
                        if(zone>=0){clearSelection();callbacks.onZoneTap(zone);}
                        else {clearSelection();callbacks.onBackgroundTap();}
                    }
                    invalidate();
                }
                return true;
            case MotionEvent.ACTION_CANCEL:
                if(!dragging)return false;
                live.clear();live.addAll(before);bgScale=beforeScale;bgX=beforeX;bgY=beforeY;
                endTouch();invalidate();return true;
            default:return dragging;
        }
    }
    private void endTouch() {
        dragging=false;pointerA=pointerB=-1;target=-1;before=null;
        gestureStarted=false;gestureActive=false;unsafeTarget=-1;
        if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(false);
    }
    @Override public boolean performClick(){super.performClick();return true;}

    /** 点选贴纸，进入/刷新 2 秒缩放窗口。 */
    private void refreshSelection() {
        if (selectedTarget < 0) return;
        if (selectionExpiry != null) selectionHandler.removeCallbacks(selectionExpiry);
        final int slot = selectedTarget;
        selectionExpiry = () -> {
            if (selectedTarget != slot) return;
            // 手势进行中不打断方向锁缩放；手势结束后再从完整 2 秒开始计时。
            if (gestureActive && dragging) {
                refreshSelection();
                return;
            }
            selectedTarget = -1;
            selectionExpiry = null;
            invalidate();
        };
        selectionHandler.postDelayed(selectionExpiry, SELECTION_MS);
    }

    private void clearSelection() {
        if (selectionExpiry != null) selectionHandler.removeCallbacks(selectionExpiry);
        selectionExpiry = null;
        selectedTarget = -1;
        invalidate();
    }

    /** Call when this preview is permanently disposed; caller-owned bitmaps are untouched. */
    public void release() {
        released = true;
        if (selectionExpiry != null) selectionHandler.removeCallbacks(selectionExpiry);
        selectionExpiry = null;
        selectionHandler.removeCallbacksAndMessages(null);
        if(dragging){live.clear();live.addAll(before);bgScale=beforeScale;bgX=beforeX;bgY=beforeY;endTouch();}
        images.clear();live.clear();invalidate();
    }
}

package com.lucasli.meqr;

import android.graphics.*;
import android.text.Layout;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.style.ForegroundColorSpan;
import android.text.style.MetricAffectingSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;
import android.text.style.UnderlineSpan;
import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;

/** Canvas-only export engine. All dimensions are output pixels; call off the UI thread.
 * The caller owns the returned bitmap. No profile/config fields are mutated.
 */
public final class ShareCardRenderer {
    private ShareCardRenderer() {}

    /** Safety-zone indexes shared with the interactive preview/reporting layer. */
    public static final int ZONE_AVATAR = 0;
    public static final int ZONE_NAME = 1;
    public static final int ZONE_BIO = 2;
    public static final int ZONE_TAGS = 3;
    public static final int ZONE_QR = 4;
    public static final int ZONE_COUNT = 5;

    public enum Aspect {
        PORTRAIT_34(1080,1440), LANDSCAPE_43(1440,1080), SQUARE(1080,1080),
        PORTRAIT_916(1080,1920), LANDSCAPE_169(1920,1080);
        public final int width, height;
        Aspect(int w, int h) { width=w; height=h; }
    }
    public enum Surface { WHITE, GLASS }
    public enum Background { GRADIENT, CARD_IMAGE, CUSTOM_IMAGE }
    public static final class BackgroundTransform {
        public float scale=1, offsetX=0, offsetY=0; // offsets are fractions of canvas size
    }
    public static final class DecorationLayout {
        public int slot;
        public String imagePath=""; // empty uses the matching profile decoration
        public float x=.5f, y=.5f, scale=1, rotation=0; // normalized center, degrees
        public boolean hidden;
        public DecorationLayout(int slot) { this.slot=slot; }
    }
    public static final class ShareCardConfig {
        public Aspect aspect=Aspect.PORTRAIT_916;
        public Surface surface=Surface.WHITE;
        public float glassOpacity=.6f;
        public boolean showTags=true, showPlatformName=true;
        public Background background=Background.GRADIENT;
        public String customImagePath="";
        /** Share-card-only avatar override; empty falls back to the profile avatar. */
        public String avatarPath="";
        public BackgroundTransform transform=new BackgroundTransform();
        public final List<DecorationLayout> decorations=new ArrayList<>();
        /** Optional localized platform label. Null uses a Chinese/default platform label. */
        public String platformName;
        /** Preview split-rendering: skip the background layer entirely (the interactive
         * preview overlay draws it live). Export always leaves this false. */
        public boolean omitBackground;
        /** Multiplier on the aspect's native output size, for low-resolution previews. */
        public float outputScale=1f;
    }
    private static final float[] DENSITIES={1,.9f,.8f,.7f,.6f,.5f,.4f,.3f,.2f,.1f,.05f};

    public static Bitmap render(MeQrProfile profile, MeQrItem qrItem, ShareCardConfig config) {
        return render(profile, qrItem, config, null);
    }

    /**
     * Renders the card and (optionally) reports the five content safety zones in the
     * same pixel coordinate space as the returned bitmap. The caller owns the array
     * entries; unset zones are {@code null}.
     */
    public static Bitmap render(MeQrProfile profile, MeQrItem qrItem, ShareCardConfig config,
                                RectF[] zones) {
        try { return renderInternal(profile,qrItem,config,zones); }
        catch (OutOfMemoryError error) {
            throw new IllegalStateException("内存不足，无法生成扩列图",error);
        }
    }

    /** 只测量内容高度，不创建位图；按导出原始尺寸预检，成功返回 null，失败返回具体原因。 */
    public static String preflightCapacity(MeQrProfile profile, MeQrItem qrItem, ShareCardConfig config) {
        if (profile==null || qrItem==null || config==null || config.aspect==null)
            throw new IllegalArgumentException("profile, qrItem, config and aspect are required");
        try {
            new ContentLayout(profile, qrItem, config, true);
            return null;
        } catch (IllegalArgumentException error) {
            return error.getMessage();
        }
    }

    private static String capacityReason(Block block, float available, float qrHeight, float insideHeight) {
        if (qrHeight > insideHeight) return "Content exceeds share card capacity: 二维码平台名称过长，请缩短平台名称";
        float tagsHeight = Math.max(0, block.introTop - block.identityHeight - block.gap);
        float introHeight = block.height - block.introTop;
        if (block.identityHeight > available) return "Content exceeds share card capacity: 名字过长，请缩短名字";
        if (tagsHeight > introHeight) return "Content exceeds share card capacity: 标签太多或标签过长，请减少标签";
        return "Content exceeds share card capacity: 简介过长，请缩短简介或减少标签";
    }

    private static final class ContentLayout {
        int w,h; boolean wide; float u,padding,qrSide,qrHeight,contentWidth,bottomSafety,available;
        RectF panel,inside; String label; StaticLayout platform; Block block;
        ContentLayout(MeQrProfile profile, MeQrItem qrItem, ShareCardConfig config) {
            this(profile, qrItem, config, false);
        }
        ContentLayout(MeQrProfile profile, MeQrItem qrItem, ShareCardConfig config, boolean nativeSize) {
            w=Math.max(1,Math.round(config.aspect.width*(nativeSize?1f:finiteClamp(config.outputScale,.01f,1f,1f))));
            h=Math.max(1,Math.round(config.aspect.height*(nativeSize?1f:finiteClamp(config.outputScale,.01f,1f,1f))));
            wide=w>h;
            u=Math.min(w,h)*(config.aspect==Aspect.PORTRAIT_916?1.12f:1);
            panel=wide?new RectF(w*.055f,h*.09f,w*.945f,h*.91f)
                    :new RectF(u*.065f,h*.045f,w-u*.065f,h*.935f);
            padding=u*(wide?.065f:.055f);
            inside=new RectF(panel); inside.inset(padding,padding);
            qrSide=u*(wide?.34f:config.aspect==Aspect.SQUARE?.29f:config.aspect==Aspect.PORTRAIT_916?.42f:.37f);
            label=config.showPlatformName?platformLabel(qrItem,config):"";
            platform=layout(label, text(Color.rgb(40,40,40),u*.024f,true),qrSide,0,Layout.Alignment.ALIGN_CENTER);
            qrHeight=qrSide+(label.isEmpty()?0:u*.015f+platform.getHeight());
            contentWidth=wide?inside.width()-qrSide-u*.065f:inside.width();
            // 竖版排版在选择密度档位前预留底部留白。
            bottomSafety=config.aspect==Aspect.PORTRAIT_916?u*.055f:0;
            available=inside.height()-(wide?0:qrHeight+u*.05f)-bottomSafety;
            block=null;
            for (float d:DENSITIES) {
                block=new Block(profile,config,contentWidth,u,d);
                if (block.height<=available) break;
            }
            // 最低密度仍容纳不下时，返回具体原因，避免静默丢弃文字。
            if (block.height>available || qrHeight>inside.height())
                throw new IllegalArgumentException(capacityReason(block, available, qrHeight, inside.height()));
        }
    }

    private static Bitmap renderInternal(MeQrProfile profile, MeQrItem qrItem, ShareCardConfig config,
                                         RectF[] zones) {
        if (profile==null || qrItem==null || config==null || config.aspect==null)
            throw new IllegalArgumentException("profile, qrItem, config and aspect are required");
        if (config.outputScale < 1f) {
            String reason = preflightCapacity(profile, qrItem, config);
            if (reason != null) throw new IllegalArgumentException(reason);
        }
        ContentLayout measured = new ContentLayout(profile, qrItem, config);
        int w=measured.w,h=measured.h;
        boolean wide=measured.wide;
        float u=measured.u,available=measured.available,qrSide=measured.qrSide,qrHeight=measured.qrHeight;
        RectF panel=measured.panel,inside=measured.inside;
        String label=measured.label;
        StaticLayout platform=measured.platform;
        Block block=measured.block;
        Bitmap background=null, result=null;
        try {
            background=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
            drawBackground(new Canvas(background),profile,config,w,h,config.omitBackground);
            result=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
            Canvas canvas=new Canvas(result);
            Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
            canvas.drawBitmap(background,0,0,paint);
            Path clip=rounded(panel,u*.04f);
            int ink=Color.rgb(25,25,25);
            int introInk=0xff454545;
            int platformInk=ink;
            if (config.surface==Surface.GLASS) {
                Bitmap blurred=null;
                if (config.omitBackground) {
                    // The interactive preview leaves the photo background to its overlay,
                    // but the frosted material still needs that backdrop so the preview
                    // matches the exported glass instead of degrading to a flat tint.
                    Bitmap material=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
                    try {
                        drawBackground(new Canvas(material),profile,config,w,h,false);
                        blurred=blur(material);
                    } finally { material.recycle(); }
                } else blurred=blur(background);
                // iOS composes glass from two independent layers: the frosted material
                // fades in from 30% to 100% across the slider, and a colour veil is
                // layered on top at up to 60%. Mapping the slider straight to one opaque
                // veil (the old behaviour) kept the blurred layer at 100% even at 25%,
                // so the low end never became transparent.
                float opacity=finiteClamp(config.glassOpacity,.25f,.95f,.6f);
                float materialAlpha=.3f+.7f*opacity;
                float veilAlpha=.6f*opacity;
                boolean dark=false;
                try {
                    // Judge the panel as it will look after the colour veil, not the raw
                    // photo: a strong veil can legitimately turn a dark photo into a light
                    // panel that still needs dark ink.
                    float backdrop=panelLuminance(blurred,panel,w,h,wide);
                    dark=backdrop*(1-veilAlpha)+veilAlpha<.52f;
                    int save=canvas.save(); canvas.clipPath(clip);
                    // Full-canvas coordinates preserve exact alignment with the background.
                    paint.setAlpha(Math.round(255*materialAlpha));
                    canvas.drawBitmap(blurred,null,new RectF(0,0,w,h),paint);
                    canvas.restoreToCount(save);
                } finally { blurred.recycle(); }
                // Dark glass uses a dark veil; a white veil under white text washes it out.
                paint.setAlpha(255);
                paint.setColor(dark?Color.argb(Math.round(255*veilAlpha),0,0,0)
                        :Color.argb(Math.round(255*veilAlpha),255,255,255));
                if(dark) {
                    ink=0xfff7f7f7;          // near-white name
                    introInk=0xffffffff;      // opaque white body
                    platformInk=0xffffffff;   // opaque white platform label
                }
            } else {
                paint.setAlpha(255);
                paint.setColor(Color.WHITE);
            }
            canvas.drawRoundRect(panel,u*.04f,u*.04f,paint);
            // The glass/blur/veil layers end here. Their Paint carries a translucent
            // veil color, so content must use a dedicated opaque Paint; reusing the
            // veil Paint silently alpha-blends the avatar and every later bitmap.
            Paint contentPaint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
            block.name.getPaint().setColor(ink);
            block.intro.getPaint().setColor(introInk);
            platform.getPaint().setColor(platformInk);
            background.recycle(); background=null;
            // Portrait slack is shared with a lighter top weight, leaving more breathing room below.
            float top=wide?inside.centerY()-block.height/2:inside.top+Math.max(0,available-block.height)*.42f;
            block.draw(canvas,profile,inside.left,top,contentPaint,w*.004f);
            float qx=wide?inside.right-qrSide:inside.centerX()-qrSide/2;
            float qy=wide?inside.centerY()-qrHeight/2:inside.bottom-qrHeight;
            if (zones != null) captureZones(zones, block, inside, top, qx, qy, qrSide, measured.contentWidth);
            contentPaint.setColor(Color.WHITE);
            canvas.drawRoundRect(new RectF(qx,qy,qx+qrSide,qy+qrSide),qrSide*.07f,qrSide*.07f,contentPaint);
            int qrPixels=Math.max(1,Math.round(qrSide*.85f));
            Bitmap qr=QrCodeGenerator.tryGenerate(qrItem.qrContent,Color.BLACK,qrPixels);
            if (qr!=null) {
                try {
                    contentPaint.setFilterBitmap(false);
                    canvas.drawBitmap(qr,null,new RectF(qx+qrSide*.075f,qy+qrSide*.075f,qx+qrSide*.925f,qy+qrSide*.925f),contentPaint);
                } finally { qr.recycle(); contentPaint.setFilterBitmap(true); }
            } else {
                // 内容为空或超长时在白底上画占位灰叉，导出不再直接崩溃。
                contentPaint.setColor(0xffd2d6dc);
                contentPaint.setStyle(Paint.Style.STROKE);
                contentPaint.setStrokeWidth(Math.max(1f,qrSide*.02f));
                float inset=qrSide*.28f;
                canvas.drawLine(qx+inset,qy+inset,qx+qrSide-inset,qy+qrSide-inset,contentPaint);
                canvas.drawLine(qx+qrSide-inset,qy+inset,qx+inset,qy+qrSide-inset,contentPaint);
                contentPaint.setStyle(Paint.Style.FILL);
            }
            drawLayout(canvas,platform,qx,qy+qrSide+u*.015f);
            String watermarkText="喜劳转扩 MeQR · meqrcode.cn";
            StaticLayout watermark=layout(watermarkText,text(0xff4a4a4a,Math.min(w,h)*.018f,false),w,0,Layout.Alignment.ALIGN_CENTER);
            float wmWidth=watermark.getPaint().measureText(watermarkText);
            float wmPadX=u*.016f,wmPadY=u*.006f,wmTop=h-h*.018f-watermark.getHeight();
            paint.setStyle(Paint.Style.FILL);paint.setShader(null);paint.setColor(0x8cffffff);
            RectF wmPlate=new RectF((w-wmWidth)/2-wmPadX,wmTop-wmPadY,
                    (w+wmWidth)/2+wmPadX,wmTop+watermark.getHeight()+wmPadY);
            canvas.drawRoundRect(wmPlate,wmPlate.height()/2,wmPlate.height()/2,paint);
            drawLayout(canvas,watermark,0,wmTop);
            // Decoration bitmaps get their own opaque Paint too; the watermark plate is
            // translucent and must not tint the decoration layer.
            Paint decorationPaint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
            drawDecorations(canvas,profile,config,w,h,decorationPaint);
            Bitmap owned=result; result=null; return owned;
        } catch (OutOfMemoryError error) {
            throw new IllegalStateException("内存不足，无法生成扩列图",error);
        } finally {
            if (background!=null) background.recycle();
            if (result!=null) result.recycle();
        }
    }

    /** Fills the five editing/safety zones in output-bitmap coordinates. */
    private static void captureZones(RectF[] zones, Block block, RectF inside, float top,
                                     float qx, float qy, float qrSide, float contentWidth) {
        java.util.Arrays.fill(zones, null);
        if (zones.length > ZONE_AVATAR) {
            zones[ZONE_AVATAR] = new RectF(inside.left,
                    top + (block.identityHeight - block.avatar) / 2f,
                    inside.left + block.avatar,
                    top + (block.identityHeight + block.avatar) / 2f);
        }
        float nameX = inside.left + block.avatar + block.u * .028f;
        float nameY = top + (block.identityHeight - block.name.getHeight()) / 2f;
        if (zones.length > ZONE_NAME) {
            zones[ZONE_NAME] = new RectF(nameX, nameY,
                    Math.max(nameX + 1f, inside.left + contentWidth),
                    nameY + Math.max(1f, block.name.getHeight()));
        }
        if (zones.length > ZONE_BIO) {
            float bioTop = top + block.introTop;
            float bioHeight = Math.max(block.intro.getHeight(), block.u * .029f * 1.4f);
            zones[ZONE_BIO] = new RectF(inside.left, bioTop, inside.right, bioTop + bioHeight);
        }
        if (zones.length > ZONE_TAGS && !block.pills.isEmpty()) {
            RectF tags = null;
            for (Pill pill : block.pills) {
                RectF rect = new RectF(pill.rect);
                rect.offset(inside.left, top);
                if (tags == null) tags = rect;
                else tags.union(rect);
            }
            zones[ZONE_TAGS] = tags;
        }
        if (zones.length > ZONE_QR) zones[ZONE_QR] = new RectF(qx, qy, qx + qrSide, qy + qrSide);
    }

    private static final class Pill {
        String tag; StaticLayout text; RectF rect; int[] colors;
        Pill(String t, StaticLayout l, RectF r,int[] c) { tag=t;text=l;rect=r;colors=c; }
    }
    private static final class Block {
        final List<Pill> pills=new ArrayList<>();
        final StaticLayout name,intro;
        final String avatarPath;
        final float avatar,gap,identityHeight,tagTop,introTop,height,u,d;
        Block(MeQrProfile p,ShareCardConfig cfg,float width,float unit,float density) {
            u=unit; d=density; avatar=u*.14f*d; gap=u*.035f*d;
            avatarPath=clean(cfg.avatarPath);
            boolean richName=p.hasRichName()&&!p.richName().plainText().isEmpty();
            if(clean(p.name).isEmpty()) {
                name=layout("MeQR",text(0xff191919,u*.052f*d,true),width-avatar-u*.028f,0);
            } else if(richName) {
                name=richLayout(p.richName(),text(0xff191919,u*.052f*d,false),width-avatar-u*.028f,0,Layout.Alignment.ALIGN_NORMAL);
            } else {
                name=layout(p.name,text(0xff191919,u*.052f*d,true),width-avatar-u*.028f,0);
            }
            identityHeight=Math.max(avatar,name.getHeight());
            tagTop=identityHeight+gap;
            float x=0,y=0,rowHeight=0;
            if (cfg.showTags) for (String tag:p.tags) {
                TextPaint tp=text(Color.BLACK,u*.027f*d,false);
                tp.setTypeface(TagTextWeight.typeface(p.tagTextWeight(tag)));
                float pad=u*.019f*d;
                StaticLayout probe=layout(clean(tag),tp,width-2*pad,0);
                float natural=0;
                for(int line=0;line<probe.getLineCount();line++) natural=Math.max(natural,probe.getLineWidth(line));
                float pw=Math.min(width,(float)Math.ceil(natural)+2*pad);
                StaticLayout tl=layout(clean(tag),tp,pw-2*pad,0,Layout.Alignment.ALIGN_CENTER);
                float ph=tl.getHeight()+u*.022f*d;
                if(x>0 && x+pw>width) { x=0; y+=rowHeight+u*.014f*d; rowHeight=0; }
                pills.add(new Pill(tag,tl,new RectF(x,tagTop+y,x+pw,tagTop+y+ph),p.tagColors(tag)));
                x+=pw+u*.012f*d; rowHeight=Math.max(rowHeight,ph);
            }
            float afterTags=pills.isEmpty()?identityHeight:tagTop+y+rowHeight;
            introTop=afterTags+(clean(p.subtitle).isEmpty()?0:gap);
            if(p.hasRichSubtitle()) {
                intro=richLayout(p.richSubtitle(),text(0xff454545,u*.029f*d,false),width,u*.008f*d,Layout.Alignment.ALIGN_NORMAL);
            } else {
                intro=layout(clean(p.subtitle),text(0xff454545,u*.029f*d,false),width,u*.008f*d);
            }
            height=introTop+(clean(p.subtitle).isEmpty()?0:intro.getHeight());
        }
        void draw(Canvas c,MeQrProfile p,float left,float top,Paint paint,float ringWidth) {
            drawAvatar(c,avatarPath,p,new RectF(left,top+(identityHeight-avatar)/2,left+avatar,top+(identityHeight+avatar)/2),paint,ringWidth);
            drawLayout(c,name,left+avatar+u*.028f,top+(identityHeight-name.getHeight())/2);
            for(Pill pill:pills) {
                RectF r=new RectF(pill.rect);r.offset(left,top);
                float stroke=1.3f*Math.min(u/1080f,1.12f);
                paint.setStyle(Paint.Style.FILL); paint.setColor(0xfffffef9);
                c.drawRoundRect(r,r.height()/2,r.height()/2,paint);
                RectF edge=new RectF(r); edge.inset(stroke/2,stroke/2);
                paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(stroke);
                paint.setColor(pill.colors[0]);
                if(pill.colors.length>1) paint.setShader(new LinearGradient(r.left,r.top,r.right,r.bottom,
                        pill.colors,null,Shader.TileMode.CLAMP));
                c.drawRoundRect(edge,edge.height()/2,edge.height()/2,paint);
                paint.setShader(null);paint.setStyle(Paint.Style.FILL);
                TagReference reference=p.referenceFor(pill.tag);
                String override=p.tagColorOverrides.get(pill.tag);
                int solid=reference==null?CardTagColorPalette.solidColorFor(pill.tag):reference.solid;
                RemoteTagCatalog.Entry entry=reference==null?RemoteTagCatalog.entryFor(pill.tag)
                        :RemoteTagCatalog.entryByID(reference.catalogID);
                if(entry!=null && entry.solidColor!=null)solid=entry.solidColor;
                if(CardTagColorPalette.parseColors(override).length>0)solid=pill.colors[0];
                pill.text.getPaint().setColor(solid);
                drawLayout(c,pill.text,r.left+(r.width()-pill.text.getWidth())/2,
                        r.top+(r.height()-pill.text.getHeight())/2);
            }
            drawLayout(c,intro,left,top+introTop);
        }
    }

    private static void drawBackground(Canvas c,MeQrProfile p,ShareCardConfig cfg,int w,int h,boolean omit) {
        Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        if (omit) return; // 分层预览由 Overlay 绘制背景。
        drawBackgroundBase(c,p.backgroundColor,w,h);
        String path=cfg.background==Background.CARD_IMAGE?p.backgroundPath:cfg.background==Background.CUSTOM_IMAGE?cfg.customImagePath:null;
        Bitmap image=decode(path,Math.max(w,h));
        if(image==null)return;
        try {
            BackgroundTransform t=cfg.transform;
            float zoom=t==null?1:finiteClamp(t.scale,1,3,1);
            float s=Math.max((float)w/image.getWidth(),(float)h/image.getHeight())*zoom;
            float iw=image.getWidth()*s, ih=image.getHeight()*s;
            float dx=t==null?0:finiteClamp(t.offsetX,-(iw-w)/2/w,(iw-w)/2/w,0)*w;
            float dy=t==null?0:finiteClamp(t.offsetY,-(ih-h)/2/h,(ih-h)/2/h,0)*h;
            c.drawBitmap(image,null,new RectF((w-iw)/2+dx,(h-ih)/2+dy,(w+iw)/2+dx,(h+ih)/2+dy),paint);
        } finally { image.recycle(); }
    }
    // 预览与导出共用透明图片下方的渐变底色。
    static void drawBackgroundBase(Canvas c,String backgroundColor,int w,int h) {
        Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        int base=color(backgroundColor,Color.WHITE);
        paint.setShader(new LinearGradient(0,0,w,h,mix(base,Color.WHITE,.06f),mix(base,Color.BLACK,.14f),Shader.TileMode.CLAMP));
        c.drawRect(0,0,w,h,paint);paint.setShader(null);
    }
    private static void drawAvatar(Canvas c,String avatarPath,MeQrProfile p,RectF r,Paint paint,float ringWidth) {
        String path=clean(avatarPath).isEmpty()?p.avatarPath:avatarPath;
        Bitmap image=decode(path,Math.max(1,Math.round(r.width())));
        // The avatar is foreground content: force full opacity even if a caller hands
        // over a Paint that was used for a translucent layer.
        paint.setAlpha(255);paint.setShader(null);
        int save=c.save();Path clipPath=new Path();clipPath.addOval(r,Path.Direction.CW);c.clipPath(clipPath);
        try {
            if(image!=null) {
                float s=Math.max(r.width()/image.getWidth(),r.height()/image.getHeight());
                float w=image.getWidth()*s,h=image.getHeight()*s;
                c.drawBitmap(image,null,new RectF(r.centerX()-w/2,r.centerY()-h/2,r.centerX()+w/2,r.centerY()+h/2),paint);
            } else {
                paint.setColor(0xffe9e9ec);c.drawOval(r,paint);
                String n=clean(p.name);String initial=n.isEmpty()?"M":n.substring(0,n.offsetByCodePoints(0,1));
                StaticLayout l=layout(initial,text(0xff555555,r.height()*.45f,true),r.width(),0,Layout.Alignment.ALIGN_CENTER);
                drawLayout(c,l,r.left,r.centerY()-l.getHeight()/2f);
            }
        } finally { c.restoreToCount(save);if(image!=null)image.recycle(); }
        // Hairline white ring keeps the avatar separated from busy photo backgrounds.
        RectF ring=new RectF(r);ring.inset(ringWidth/2,ringWidth/2);
        paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(ringWidth);
        paint.setShader(null);paint.setColor(0xffffffff);c.drawOval(ring,paint);
        paint.setStyle(Paint.Style.FILL);
    }
    private static void drawDecorations(Canvas c,MeQrProfile p,ShareCardConfig cfg,int w,int h,Paint paint) {
        for(DecorationLayout l:cfg.decorations) {
            if(l==null||l.hidden)continue;
            CardDecoration source=p.decoration(l.slot);
            String path=clean(l.imagePath).isEmpty()?(source==null?"":source.imagePath):l.imagePath;
            float side=w*.22f*finiteClamp(l.scale,.3f,2.5f,1);
            Bitmap image=decode(path,Math.round(side));
            if(image==null && clean(path).isEmpty())continue;
            int save=c.save();
            try {
                c.translate(finiteClamp(l.x,-2f,3f,.5f)*w,finiteClamp(l.y,-2f,3f,.5f)*h);
                c.rotate(finiteClamp(l.rotation,-36000,36000,0));
                if (image==null) {
                    // 与预览一致：缺失贴纸保留位置、缩放和旋转，并显示橙色虚线框。
                    float pw=side*.18f/.22f, ph=pw*.8f;
                    Paint missing=new Paint(Paint.ANTI_ALIAS_FLAG);
                    missing.setColor(0xffff8c3c); missing.setStyle(Paint.Style.STROKE);
                    missing.setStrokeWidth(Math.max(2f,w*.003f));
                    missing.setPathEffect(new DashPathEffect(new float[]{w*.012f,w*.008f},0));
                    c.drawRect(-pw/2,-ph/2,pw/2,ph/2,missing);
                    c.drawLine(-pw/2,-ph/2,pw/2,ph/2,missing);
                    c.drawLine(-pw/2,ph/2,pw/2,-ph/2,missing);
                    continue;
                }
                float height=side*image.getHeight()/image.getWidth();
                c.drawBitmap(image,null,new RectF(-side/2,-height/2,side/2,height/2),paint);
            } finally {c.restoreToCount(save);if(image!=null)image.recycle();}
        }
    }
    /** Gaussian-like blur matching the iOS material layer: CIGaussianBlur radius is
     * 1.8% of the canvas width, not a fixed fraction of the short side. Three box
     * passes per axis give a close Gaussian while keeping export time flat. */
    private static Bitmap blur(Bitmap source) {
        // 限制模糊工作图的长边，降低像素数组的峰值内存。
        int factor=Math.max(1,(int)Math.ceil(Math.max(source.getWidth(),source.getHeight())/480f));
        int w=Math.max(1,Math.round(source.getWidth()/(float)factor));
        int h=Math.max(1,Math.round(source.getHeight()/(float)factor));
        Bitmap small=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        new Canvas(small).drawBitmap(source,null,new Rect(0,0,w,h),new Paint(Paint.FILTER_BITMAP_FLAG));
        try {
            int[] a=new int[w*h],b=new int[w*h];
            small.getPixels(a,0,w,0,0,w,h);
            float sigma=source.getWidth()*.018f/factor;
            int radius=clamp(Math.round((float)Math.sqrt(sigma*sigma+.25f)-.5f),1,48);
            for(int pass=0;pass<3;pass++) {box(a,b,w,h,radius,true);box(b,a,w,h,radius,false);}
            small.setPixels(a,0,w,0,0,w,h);Bitmap result=small;small=null;return result;
        } finally {if(small!=null)small.recycle();}
    }
    /** Mean luminance of the text column after blur, sampled on a small 5x5 grid. */
    private static float panelLuminance(Bitmap blurred,RectF panel,int canvasW,int canvasH,boolean wide) {
        float left=panel.left+panel.width()*(wide?.10f:.12f);
        float right=panel.left+panel.width()*(wide?.58f:.88f);
        float top=panel.top+panel.height()*.12f;
        float bottom=panel.top+panel.height()*(wide?.88f:.66f);
        int bw=blurred.getWidth(),bh=blurred.getHeight();
        float sum=0;
        for(int row=0;row<5;row++)for(int col=0;col<5;col++) {
            float x=left+(right-left)*(col+.5f)/5f;
            float y=top+(bottom-top)*(row+.5f)/5f;
            int px=blurred.getPixel(clamp(Math.round(x*bw/canvasW),0,bw-1),
                    clamp(Math.round(y*bh/canvasH),0,bh-1));
            sum+=(.299f*Color.red(px)+.587f*Color.green(px)+.114f*Color.blue(px))/255f;
        }
        return sum/25f;
    }
    private static void box(int[] src,int[] dst,int w,int h,int radius,boolean horizontal) {
        int lines=horizontal?h:w, length=horizontal?w:h, step=horizontal?1:w,window=radius*2+1;
        for(int line=0;line<lines;line++) {
            int start=horizontal?line*w:line;long r=0,g=0,b=0,a=0;
            for(int i=-radius;i<=radius;i++) {int v=src[start+clamp(i,0,length-1)*step];a+=v>>>24;r+=(v>>16)&255;g+=(v>>8)&255;b+=v&255;}
            for(int i=0;i<length;i++) {
                dst[start+i*step]=((int)(a/window)<<24)|((int)(r/window)<<16)|((int)(g/window)<<8)|(int)(b/window);
                int add=src[start+clamp(i+radius+1,0,length-1)*step],remove=src[start+clamp(i-radius,0,length-1)*step];
                a+=(add>>>24)-(remove>>>24);r+=((add>>16)&255)-((remove>>16)&255);g+=((add>>8)&255)-((remove>>8)&255);b+=(add&255)-(remove&255);
            }
        }
    }
    static Bitmap decode(String path,int target) {
        if(clean(path).isEmpty())return null;
        BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;BitmapFactory.decodeFile(path,o);
        if(o.outWidth<=0||o.outHeight<=0)return null;
        o.inSampleSize=1;while(Math.max(o.outWidth,o.outHeight)/o.inSampleSize>Math.max(1,Math.min(target,3071))) o.inSampleSize*=2;
        o.inJustDecodeBounds=false;
        try { return BitmapFactory.decodeFile(path,o); } catch (OutOfMemoryError error) { throw new IllegalStateException("内存不足，无法解码图片",error); }
    }
    private static StaticLayout layout(String s,TextPaint p,float width,float spacing) {return layout((CharSequence)clean(s),p,width,spacing,Layout.Alignment.ALIGN_NORMAL);}
    private static StaticLayout layout(String s,TextPaint p,float width,float spacing,Layout.Alignment alignment) {
        return layout((CharSequence)clean(s),p,width,spacing,alignment);
    }
    private static StaticLayout layout(CharSequence s,TextPaint p,float width,float spacing,Layout.Alignment alignment) {
        if(s==null)s="";
        return StaticLayout.Builder.obtain(s,0,s.length(),p,Math.max(1,(int)Math.ceil(width)))
                .setAlignment(alignment).setIncludePad(false).setLineSpacing(spacing,1).build();
    }

    /** Builds the styled layout for one name/bio run sequence. Wrapping is still
     * done per character by StaticLayout, so every wrapped line keeps the style of
     * the run its characters belong to. */
    private static StaticLayout richLayout(RichText rich,TextPaint paint,float width,float spacing,Layout.Alignment alignment) {
        return layout(richSequence(rich),paint,width,spacing,alignment);
    }

    static CharSequence richSequence(RichText rich) {
        SpannableStringBuilder builder=new SpannableStringBuilder();
        if(rich==null)return builder;
        for(RichText.Run run:rich.getRuns()) {
            int start=builder.length();
            builder.append(run.t==null?"":run.t);
            int end=builder.length();
            if(end<=start)continue;
            if(run.b)builder.setSpan(new StyleSpan(Typeface.BOLD),start,end,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            // The spec asks for skew-based italics: the font may not have a real
            // italic face, and a skew keeps the same advance widths and weight.
            if(run.i)builder.setSpan(new SkewSpan(-.25f),start,end,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            if(run.u)builder.setSpan(new UnderlineSpan(),start,end,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            if(run.c!=null&&!run.c.trim().isEmpty()) {
                Integer parsed=parseColorOrNull(run.c);
                if(parsed!=null)builder.setSpan(new ForegroundColorSpan(parsed),start,end,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            if(Math.abs(run.s-1f)>.001f)builder.setSpan(new RelativeSizeSpan(
                    finiteClamp(run.s,RichText.MIN_SCALE,RichText.MAX_SCALE,1f)),start,end,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return builder;
    }

    private static final class SkewSpan extends MetricAffectingSpan {
        private final float skew;
        SkewSpan(float skew) {this.skew=skew;}
        @Override public void updateMeasureState(TextPaint paint) {paint.setTextSkewX(skew);}
        @Override public void updateDrawState(TextPaint paint) {paint.setTextSkewX(skew);}
    }
    private static void drawLayout(Canvas c,StaticLayout l,float x,float y) {
        if(l.getText().length()==0)return;
        int save=c.save();c.translate(x,y);l.draw(c);c.restoreToCount(save);
    }
    private static TextPaint text(int color,float size,boolean bold) {TextPaint p=new TextPaint(Paint.ANTI_ALIAS_FLAG);p.setColor(color);p.setTextSize(size);p.setTypeface(bold?Typeface.DEFAULT_BOLD:Typeface.DEFAULT);return p;}
    private static Path rounded(RectF r,float radius) {Path p=new Path();p.addRoundRect(r,radius,radius,Path.Direction.CW);return p;}
    private static String clean(String s) {return s==null?"":s.trim();}
    private static int color(String s,int fallback) {try{return Color.parseColor(s);}catch(Exception e){return fallback;}}
    private static Integer parseColorOrNull(String s) {try{return Color.parseColor(s.trim());}catch(Exception e){return null;}}
    private static int mix(int a,int b,float f) {return Color.rgb(Math.round(Color.red(a)*(1-f)+Color.red(b)*f),Math.round(Color.green(a)*(1-f)+Color.green(b)*f),Math.round(Color.blue(a)*(1-f)+Color.blue(b)*f));}
    private static int clamp(int v,int lo,int hi) {return Math.max(lo,Math.min(hi,v));}
    private static float finiteClamp(float v,float lo,float hi,float fallback) {return Float.isFinite(v)?Math.max(lo,Math.min(hi,v)):fallback;}
    private static String platformLabel(MeQrItem item,ShareCardConfig cfg) {
        if(cfg.platformName!=null)return cfg.platformName;
        if(!clean(item.customPlatformName).trim().isEmpty()&&"custom".equals(item.platform))return item.customPlatformName.trim();
        String id=clean(item.platform);
        switch(id) {
            case "wechat":return "微信";case "qq":return "QQ";case "xiaohongshu":return "小红书";
            case "bilibili":return "哔哩哔哩";case "weibo":return "微博";case "douyin":return "抖音";
            case "custom":return "自定义";case "github":return "GitHub";case "line":return "LINE";
            default:return id.isEmpty()?"MeQR":Character.toUpperCase(id.charAt(0))+id.substring(1);
        }
    }

    /** Optional instrumentation entry point for a temporary smoke-test APK. */
    public static final class SmokeTest extends android.app.Instrumentation {
        private android.os.Bundle arguments;
        @Override public void onCreate(android.os.Bundle arguments) { this.arguments=arguments; super.onCreate(arguments); start(); }
        @Override public void onStart() {
            android.os.Bundle result=new android.os.Bundle();
            try {
                File output=new File(getTargetContext().getFilesDir(),"sharecard-test");
                String background=arguments==null?null:arguments.getString("background");
                String avatar=arguments==null?null:arguments.getString("avatar");
                String prefix=arguments==null?null:arguments.getString("prefix");
                main(new String[]{output.getAbsolutePath(),background,avatar,prefix});
                result.putString("output",output.getAbsolutePath());
                finish(android.app.Activity.RESULT_OK,result);
            } catch(Exception | AssertionError failure) {
                result.putString("failure",android.util.Log.getStackTraceString(failure));
                finish(android.app.Activity.RESULT_CANCELED,result);
            }
        }
    }

    /** Reproduces the photo-background regression at 25% and 75% glass opacity. */
    private static void referenceExports(File dir,String backgroundPath,String avatarPath,String prefix) throws Exception {
        MeQrProfile p=new MeQrProfile();p.name="秋白/1011000110";p.backgroundColor="#1B4C7E";
        p.subtitle="09.2.10 | 高三文科生 | 日弧 | 手赞\n生理性别不认同 | 心理性别待探索\n"
                +"写点oc相关中短篇小说或者诗\n有一定的音游浓度，不混圈\n微量著同，但只看原著\n"
                +"世界计划主吃吸一吸cp向，Ln团魂";
        java.util.Collections.addAll(p.tags,"oc","世界文学","Mili","光遇","VOCALOID","Leo/need","星乃一歌","日野森志步");
        p.avatarPath=clean(avatarPath);
        MeQrItem item=new MeQrItem();item.platform="qq";item.qrContent="https://meqrcode.cn";
        for(float opacity:new float[]{.25f,.75f}) {
            ShareCardConfig cfg=new ShareCardConfig();
            cfg.aspect=Aspect.LANDSCAPE_43;cfg.surface=Surface.GLASS;cfg.glassOpacity=opacity;
            cfg.background=Background.CUSTOM_IMAGE;cfg.customImagePath=backgroundPath;
            Bitmap bitmap=render(p,item,cfg);
            try {verifyAndSave(bitmap,item,new File(dir,prefix+"-op"+Math.round(opacity*100)+".png"));}
            finally {bitmap.recycle();}
        }
    }
    private static void verifyAndSave(Bitmap bitmap,MeQrItem item,File out) throws Exception {
        if(bitmap.getWidth()!=Aspect.LANDSCAPE_43.width||bitmap.getHeight()!=Aspect.LANDSCAPE_43.height)
            throw new AssertionError("Wrong canvas size");
        int[] pixels=new int[bitmap.getWidth()*bitmap.getHeight()];
        bitmap.getPixels(pixels,0,bitmap.getWidth(),0,0,bitmap.getWidth(),bitmap.getHeight());
        com.google.zxing.BinaryBitmap binary=new com.google.zxing.BinaryBitmap(new com.google.zxing.common.HybridBinarizer(
                new com.google.zxing.RGBLuminanceSource(bitmap.getWidth(),bitmap.getHeight(),pixels)));
        String decoded=new com.google.zxing.qrcode.QRCodeReader().decode(binary).getText();
        if(!item.qrContent.equals(decoded))throw new AssertionError("QR round trip failed");
        try(FileOutputStream stream=new FileOutputStream(out)) {
            if(!bitmap.compress(Bitmap.CompressFormat.PNG,100,stream))throw new java.io.IOException("PNG failed");
        }
    }

    /** Android-runtime smoke test (instrumentation caller), optional output directory.
     * Host android.jar contains stubs and cannot execute Canvas. Pull device output to build/sharecard-test/.
     * Optional args: background image, avatar image and output prefix for the 4:3 glass regression set.
     */
    public static void main(String[] args) throws Exception {
        File dir=new File(args.length==0?"build/sharecard-test":args[0]);
        if(!dir.isDirectory()&&!dir.mkdirs())throw new java.io.IOException("Cannot create "+dir);
        if(args.length>1&&!clean(args[1]).isEmpty()) {
            referenceExports(dir,args[1],args.length>2?args[2]:"",args.length>3&&!clean(args[3]).isEmpty()?args[3]:"v4");
            return;
        }
        MeQrProfile p=new MeQrProfile();p.name="扩列测试 · MeQR";p.backgroundColor="#A9DCD6";
        java.util.Collections.addAll(p.tags,"初音未来","Project Sekai","MyGO!!!!!","明日方舟","摄影","Android","音乐","旅行","欢迎扩列");
        MeQrItem item=new MeQrItem();item.platform="qq";item.qrContent="https://meqrcode.cn";
        File fixture=new File(dir,"fixture.png");
        Bitmap image=Bitmap.createBitmap(800,600,Bitmap.Config.ARGB_8888);
        try(FileOutputStream out=new FileOutputStream(fixture)) {
            Canvas c=new Canvas(image);Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
            paint.setShader(new LinearGradient(0,0,800,600,0xffaaccee,0xffeeccaa,Shader.TileMode.CLAMP));
            c.drawPaint(paint);paint.setShader(null);paint.setColor(0xff447799);
            c.drawCircle(180,170,90,paint);c.drawRect(500,360,740,550,paint);
            image.compress(Bitmap.CompressFormat.PNG,100,out);
        } finally {image.recycle();}
        p.avatarPath=fixture.getAbsolutePath();p.backgroundPath=fixture.getAbsolutePath();
        for(Aspect aspect:Aspect.values())for(boolean longIntro:new boolean[]{false,true}) {
            StringBuilder introduction=new StringBuilder();
            for(int n=0;n<10;n++) introduction.append("你好！喜欢音乐、摄影和旅行，欢迎一起交流。\n周末会参加活动，也喜欢开发有趣的小工具。\n");
            p.subtitle=longIntro?introduction.toString():"你好，很高兴认识你！\n欢迎扫码扩列。";
            ShareCardConfig cfg=new ShareCardConfig();cfg.aspect=aspect;cfg.surface=longIntro?Surface.GLASS:Surface.WHITE;
            if(aspect==Aspect.LANDSCAPE_43)cfg.background=Background.CARD_IMAGE;
            else if(aspect!=Aspect.PORTRAIT_34) {
                cfg.background=Background.CUSTOM_IMAGE;cfg.customImagePath=fixture.getAbsolutePath();
                cfg.transform.scale=1.5f;cfg.transform.offsetX=.12f;cfg.transform.offsetY=-.08f;
            }
            DecorationLayout decoration=new DecorationLayout(0);decoration.imagePath=fixture.getAbsolutePath();
            decoration.x=.9f;decoration.y=.08f;decoration.scale=.3f;decoration.rotation=25;
            cfg.decorations.add(decoration);
            DecorationLayout hidden=new DecorationLayout(1);hidden.imagePath=fixture.getAbsolutePath();hidden.hidden=true;
            cfg.decorations.add(hidden);
            Bitmap bitmap=render(p,item,cfg);
            try(FileOutputStream out=new FileOutputStream(new File(dir,"v3-"+aspect.name()+(longIntro?"-long":"-short")+".png"))) {
                if(bitmap.getWidth()!=aspect.width||bitmap.getHeight()!=aspect.height)throw new AssertionError("Wrong canvas size");
                int[] pixels=new int[bitmap.getWidth()*bitmap.getHeight()];
                bitmap.getPixels(pixels,0,bitmap.getWidth(),0,0,bitmap.getWidth(),bitmap.getHeight());
                com.google.zxing.BinaryBitmap binary=new com.google.zxing.BinaryBitmap(new com.google.zxing.common.HybridBinarizer(
                        new com.google.zxing.RGBLuminanceSource(bitmap.getWidth(),bitmap.getHeight(),pixels)));
                String decoded=new com.google.zxing.qrcode.QRCodeReader().decode(binary).getText();
                if(!item.qrContent.equals(decoded))throw new AssertionError("QR round trip failed");
                if(!bitmap.compress(Bitmap.CompressFormat.PNG,100,out))throw new java.io.IOException("PNG failed");
            } finally {bitmap.recycle();}
        }
    }
}

package com.lucasli.meqr;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * State and persistence layer for the share-card (扩列图) editor.
 *
 * <p>All card-related editor state is kept here so that the rendering code does not
 * need to know about {@link SharedPreferences} keys, JSON formats, or image files:</p>
 *
 * <ul>
 *   <li>the selected output aspect ratio (global);</li>
 *   <li>per-profile QQ-character decoration placement (slot, image, position, scale,
 *       rotation and visibility);</li>
 *   <li>per-profile background framing (scale and normalized offsets);</li>
 *   <li>the global card surface style and glass opacity;</li>
 *   <li>the per-profile custom background PNG stored in {@code files/sharecard/}.</li>
 * </ul>
 *
 * <p>Every value written by this class is clamped to its documented range. Reads are
 * defensive: a missing preference, a wrong value type, or malformed JSON silently
 * falls back to the documented default instead of throwing.</p>
 *
 * <p>Example:</p>
 *
 * <pre>{@code
 * ShareCardState state = new ShareCardState(context);
 *
 * // Aspect ratio and global card style.
 * state.saveAspectRatio(ShareCardState.AspectRatio.PORTRAIT_916);
 * state.saveCardStyle(ShareCardState.CardStyle.GLASS);
 * state.saveGlassOpacity(0.62f); // clamped to 0.25 .. 0.95
 *
 * // QQ-character layouts.
 * List<ShareCardState.DecorationLayout> layouts = new ArrayList<>();
 * ShareCardState.DecorationLayout layout =
 *         new ShareCardState.DecorationLayout(0, imagePath, 0.5f, 0.5f, 1.2f, 12f, false);
 * layouts.add(layout);
 * state.saveDecorations(profile.id, layouts);
 * List<ShareCardState.DecorationLayout> restored = state.loadDecorations(profile.id);
 *
 * // Background framing.
 * state.saveBackgroundTransform(profile.id,
 *         new ShareCardState.BackgroundTransform(1.35f, -0.12f, 0.08f));
 *
 * // Custom background image (call off the main thread).
 * String path = state.saveCustomBackground(profile.id, bitmap);
 * String samePath = state.loadCustomBackgroundPath(profile.id);
 * state.deleteCustomBackground(profile.id);
 * }</pre>
 *
 * <p>Image writes and deletes are serialized process-wide (static lock); all other
 * operations delegate to the thread-safe {@link SharedPreferences} implementation.</p>
 */
public final class ShareCardState {

    /** SharedPreferences file used by this state layer. */
    static final String PREFS_NAME = "share_card_state_v1";

    /** Directory created below {@code Context#getFilesDir()} for custom backgrounds. */
    static final String IMAGE_DIR_NAME = "sharecard";

    private static final String KEY_ASPECT_RATIO = "aspect_ratio";
    private static final String KEY_CARD_STYLE = "card_style";
    private static final String KEY_GLASS_OPACITY = "glass_opacity";
    private static final String KEY_DECORATIONS_PREFIX = "decorations.";
    private static final String KEY_DECORATION_VISIBILITY_PREFIX = "decoration_visibility.";
    private static final String KEY_BACKGROUND_TRANSFORM_PREFIX = "background_transform.";
    private static final String KEY_CUSTOM_BACKGROUND_PREFIX = "custom_background.";
    private static final String KEY_AVATAR_OVERRIDE_PREFIX = "avatar_override.";
    private static final String KEY_RICH_TEXT_PREFIX = "rich_text.";

    private static final int PNG_QUALITY = 100;
    private static final String BACKGROUND_EXTENSION = ".png";
    private static final String LEGACY_BACKGROUND_EXTENSION = ".jpg";
    private static final String DECORATIONS_VERSION = "1";

    /** Default global glass opacity. */
    public static final float DEFAULT_GLASS_OPACITY = 0.5f;

    /** Smallest accepted global glass opacity. */
    public static final float MIN_GLASS_OPACITY = 0.25f;

    /** Largest accepted global glass opacity. */
    public static final float MAX_GLASS_OPACITY = 0.95f;

    private final SharedPreferences preferences;
    private final File imageDir;
    // 静态锁：MainActivity 每次都会 new ShareCardState，实例锁无法串行化跨实例的图片写入。
    private static final Object imageLock = new Object();

    /**
     * Creates a state instance backed by the app-private preferences and
     * {@code files/sharecard/} directory.
     *
     * @param context any context; only its application-scoped storage is used
     */
    public ShareCardState(Context context) {
        this(context, context == null ? null : context.getApplicationContext());
    }

    private ShareCardState(Context context, Context applicationContext) {
        Context storage = applicationContext == null ? context : applicationContext;
        if (storage == null) throw new NullPointerException("context");
        this.preferences = storage.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        this.imageDir = new File(storage.getFilesDir(), IMAGE_DIR_NAME);
    }

    /**
     * Test/embedding constructor. Package-private on purpose: production code should
     * use {@link #ShareCardState(Context)} so the canonical preference file and image
     * directory are used.
     *
     * @param preferences backing preferences, never {@code null}
     * @param imageDir    directory for custom background PNGs, never {@code null}
     */
    ShareCardState(SharedPreferences preferences, File imageDir) {
        if (preferences == null) throw new NullPointerException("preferences");
        if (imageDir == null) throw new NullPointerException("imageDir");
        this.preferences = preferences;
        this.imageDir = imageDir;
    }

    // ---------------------------------------------------------------------
    // Aspect ratio
    // ---------------------------------------------------------------------

    /**
     * Output sizes supported by the share-card renderer. Values are expressed in
     * pixels; callers may scale them down while preserving the ratio.
     */
    public enum AspectRatio {
        /** 3:4 portrait, 1080 x 1440. */
        PORTRAIT_34(1080, 1440),
        /** 4:3 landscape, 1440 x 1080. */
        LANDSCAPE_43(1440, 1080),
        /** 1:1 square, 1080 x 1080. */
        SQUARE(1080, 1080),
        /** 9:16 portrait, 1080 x 1920. */
        PORTRAIT_916(1080, 1920),
        /** 16:9 landscape, 1920 x 1080. */
        LANDSCAPE_169(1920, 1080);

        private final int width;
        private final int height;

        AspectRatio(int width, int height) {
            this.width = width;
            this.height = height;
        }

        /**
         * Returns the output width.
         *
         * @return output width in pixels
         */
        public int getWidth() {
            return width;
        }

        /**
         * Returns the output height.
         *
         * @return output height in pixels
         */
        public int getHeight() {
            return height;
        }

        /**
         * Returns the numeric aspect ratio.
         *
         * @return width divided by height
         */
        public float getRatio() {
            return width / (float) height;
        }

        private static AspectRatio fromStored(String value) {
            if (value != null) {
                String normalized = value.trim();
                for (AspectRatio ratio : values()) {
                    if (ratio.name().equalsIgnoreCase(normalized)) return ratio;
                }
            }
            return PORTRAIT_34;
        }
    }

    /**
     * Loads the globally selected aspect ratio.
     *
     * @return the stored ratio, or {@link AspectRatio#PORTRAIT_34} when unset/corrupt
     */
    public AspectRatio loadAspectRatio() {
        try {
            return AspectRatio.fromStored(preferences.getString(
                    KEY_ASPECT_RATIO, AspectRatio.PORTRAIT_34.name()));
        } catch (ClassCastException ignored) {
            return AspectRatio.PORTRAIT_34;
        }
    }

    /**
     * Stores the globally selected aspect ratio.
     *
     * @param ratio ratio to store; {@code null} selects {@link AspectRatio#PORTRAIT_34}
     */
    public void saveAspectRatio(AspectRatio ratio) {
        AspectRatio value = ratio == null ? AspectRatio.PORTRAIT_34 : ratio;
        preferences.edit().putString(KEY_ASPECT_RATIO, value.name()).apply();
    }

    // ---------------------------------------------------------------------
    // QQ-character decoration layouts
    // ---------------------------------------------------------------------

    /**
     * Placement of one QQ-character image on a card.
     *
     * <p>Coordinates are normalized to the card: {@code (0,0)} is the top-left and
     * {@code (1,1)} the bottom-right. The default position is the card centre.
     * Scale, rotation and position setters clamp to the ranges documented below;
     * non-finite values fall back to the default for that field.</p>
     */
    public static final class DecorationLayout {

        /** Smallest permitted decoration scale. */
        public static final float MIN_SCALE = 0.3f;

        /** Largest permitted decoration scale. */
        public static final float MAX_SCALE = 2.5f;

        /** Smallest permitted slot index. */
        public static final int MIN_SLOT = 0;

        /** Largest permitted slot index (the renderer supports three slots). */
        public static final int MAX_SLOT = 2;

        /** Smallest permitted rotation, in degrees. */
        public static final float MIN_ROTATION = -180f;

        /** Largest permitted rotation, in degrees. */
        public static final float MAX_ROTATION = 180f;

        /** Stickers may be dragged partly off-canvas; the editor bounds the centre. */
        public static final float MIN_POSITION = -2f;

        /** Upper bound for a partially off-canvas sticker centre. */
        public static final float MAX_POSITION = 3f;

        private int slot;
        private String imagePath;
        private float x;
        private float y;
        private float scale;
        private float rotation;
        private boolean hidden;

        /**
         * Creates a visible decoration at the card centre with scale {@code 1}
         * and rotation {@code 0}.
         *
         * @param slot      slot index, clamped to {@link #MIN_SLOT} .. {@link #MAX_SLOT}
         * @param imagePath absolute image path, {@code null} becomes an empty string
         */
        public DecorationLayout(int slot, String imagePath) {
            this(slot, imagePath, 0.5f, 0.5f, 1f, 0f, false);
        }

        /**
         * Creates a fully specified decoration. Every numeric argument is clamped.
         *
         * @param slot      slot index, clamped to {@link #MIN_SLOT} .. {@link #MAX_SLOT}
         * @param imagePath absolute image path, {@code null} becomes an empty string
         * @param x         normalized horizontal centre, clamped to {@code 0 .. 1}
         * @param y         normalized vertical centre, clamped to {@code 0 .. 1}
         * @param scale     scale factor, clamped to {@link #MIN_SCALE} .. {@link #MAX_SCALE}
         * @param rotation  rotation in degrees, clamped to
         *                  {@link #MIN_ROTATION} .. {@link #MAX_ROTATION}
         * @param hidden    {@code true} if the decoration should not be rendered
         */
        public DecorationLayout(int slot, String imagePath, float x, float y,
                                float scale, float rotation, boolean hidden) {
            setSlot(slot);
            setImagePath(imagePath);
            setX(x);
            setY(y);
            setScale(scale);
            setRotation(rotation);
            setHidden(hidden);
        }

        /**
         * Returns the slot index.
         *
         * @return slot index, always in {@link #MIN_SLOT} .. {@link #MAX_SLOT}
         */
        public int getSlot() {
            return slot;
        }

        /**
         * Sets the slot index.
         *
         * @param slot requested slot; values are clamped to
         *             {@link #MIN_SLOT} .. {@link #MAX_SLOT}
         */
        public void setSlot(int slot) {
            this.slot = Math.max(MIN_SLOT, Math.min(MAX_SLOT, slot));
        }

        /**
         * Returns the image path.
         *
         * @return absolute image path, never {@code null}
         */
        public String getImagePath() {
            return imagePath;
        }

        /**
         * Sets the image path.
         *
         * @param imagePath absolute path; {@code null} is stored as an empty string
         */
        public void setImagePath(String imagePath) {
            this.imagePath = imagePath == null ? "" : imagePath;
        }

        /**
         * Returns the normalized horizontal centre.
         *
         * @return normalized horizontal centre, in {@code 0 .. 1}
         */
        public float getX() {
            return x;
        }

        /**
         * Sets the normalized horizontal centre.
         *
         * @param x requested position; clamped to
         *          {@link #MIN_POSITION} .. {@link #MAX_POSITION}, non-finite becomes 0.5
         */
        public void setX(float x) {
            this.x = clamp(x, MIN_POSITION, MAX_POSITION, 0.5f);
        }

        /**
         * Returns the normalized vertical centre.
         *
         * @return normalized vertical centre, in {@code 0 .. 1}
         */
        public float getY() {
            return y;
        }

        /**
         * Sets the normalized vertical centre.
         *
         * @param y requested position; clamped to
         *          {@link #MIN_POSITION} .. {@link #MAX_POSITION}, non-finite becomes 0.5
         */
        public void setY(float y) {
            this.y = clamp(y, MIN_POSITION, MAX_POSITION, 0.5f);
        }

        /**
         * Returns the scale factor.
         *
         * @return scale factor, in {@link #MIN_SCALE} .. {@link #MAX_SCALE}
         */
        public float getScale() {
            return scale;
        }

        /**
         * Sets the scale factor.
         *
         * @param scale requested scale; clamped to
         *              {@link #MIN_SCALE} .. {@link #MAX_SCALE}, non-finite becomes 1
         */
        public void setScale(float scale) {
            this.scale = clamp(scale, MIN_SCALE, MAX_SCALE, 1f);
        }

        /**
         * Returns the rotation.
         *
         * @return rotation in degrees, in {@link #MIN_ROTATION} .. {@link #MAX_ROTATION}
         */
        public float getRotation() {
            return rotation;
        }

        /**
         * Sets the rotation.
         *
         * @param rotation requested rotation in degrees; clamped to
         *                 {@link #MIN_ROTATION} .. {@link #MAX_ROTATION},
         *                 non-finite becomes 0
         */
        public void setRotation(float rotation) {
            this.rotation = clamp(rotation, MIN_ROTATION, MAX_ROTATION, 0f);
        }

        /**
         * Returns whether the decoration is hidden.
         *
         * @return {@code true} when this decoration should not be rendered
         */
        public boolean isHidden() {
            return hidden;
        }

        /**
         * Sets whether the decoration is hidden.
         *
         * @param hidden {@code true} to hide the decoration
         */
        public void setHidden(boolean hidden) {
            this.hidden = hidden;
        }

        private JSONObject toJson() throws JSONException {
            JSONObject object = new JSONObject();
            object.put("slot", slot);
            object.put("imagePath", imagePath);
            object.put("x", x);
            object.put("y", y);
            object.put("scale", scale);
            object.put("rotation", rotation);
            object.put("hidden", hidden);
            return object;
        }

        private static DecorationLayout fromJson(JSONObject object) {
            int slot = object.optInt("slot", -1);
            if (slot < MIN_SLOT || slot > MAX_SLOT) return null;
            Object rawPath = object.opt("imagePath");
            String path = rawPath instanceof String ? (String) rawPath : "";
            return new DecorationLayout(
                    slot,
                    path,
                    (float) object.optDouble("x", 0.5),
                    (float) object.optDouble("y", 0.5),
                    (float) object.optDouble("scale", 1),
                    (float) object.optDouble("rotation", 0),
                    object.optBoolean("hidden", false));
        }
    }

    /**
     * Loads decoration layouts for one profile.
     *
     * <p>Missing, unreadable, or malformed JSON yields an empty mutable list. Entries
     * with an out-of-range slot are skipped; every other value is clamped by
     * {@link DecorationLayout}'s setters.</p>
     *
     * @param profileId profile/card id; {@code null} is treated as an empty id
     * @return mutable list of layouts in stored order, never {@code null}
     */
    public List<DecorationLayout> loadDecorations(String profileId) {
        List<DecorationLayout> result = new ArrayList<>();
        String json;
        try {
            json = preferences.getString(decorationsKey(profileId), "");
        } catch (ClassCastException ignored) {
            return result;
        }
        if (json == null || json.trim().isEmpty()) return result;

        try {
            JSONArray array = parseDecorationArray(json);
            if (array == null) return result;
            for (int index = 0; index < array.length(); index++) {
                JSONObject object = array.optJSONObject(index);
                if (object == null) continue;
                DecorationLayout layout = DecorationLayout.fromJson(object);
                if (layout != null) result.add(layout);
            }
        } catch (Exception ignored) {
            result.clear();
        }
        return result;
    }

    /**
     * Replaces all decoration layouts for one profile. {@code null} entries are
     * skipped; {@code null} list stores an empty list. Values are written in their
     * clamped form.
     *
     * @param profileId   profile/card id; {@code null} is treated as an empty id
     * @param decorations layouts to persist; may be {@code null}
     */
    public void saveDecorations(String profileId, List<DecorationLayout> decorations) {
        JSONArray array = new JSONArray();
        if (decorations != null) {
            for (DecorationLayout layout : decorations) {
                if (layout == null) continue;
                try {
                    array.put(layout.toJson());
                } catch (JSONException ignored) {
                    // All fields are finite and non-null, so this cannot normally
                    // happen; skip the entry rather than losing the whole list.
                }
            }
        }
        JSONObject root = new JSONObject();
        try {
            root.put("version", DECORATIONS_VERSION);
            root.put("decorations", array);
        } catch (JSONException ignored) {
            // Unreachable with the values above.
        }
        preferences.edit().putString(decorationsKey(profileId), root.toString()).apply();
    }

    private static JSONArray parseDecorationArray(String json) throws JSONException {
        String trimmed = json.trim();
        if (trimmed.startsWith("[")) {
            // Tolerate a bare array written by an older build.
            return new JSONArray(trimmed);
        }
        JSONObject root = new JSONObject(trimmed);
        return root.optJSONArray("decorations");
    }

    // ---------------------------------------------------------------------
    // Per-orientation decoration visibility
    // ---------------------------------------------------------------------

    /**
     * 读取某个贴纸在竖版或横版下的可见状态。旧版本只保存了单一 hidden，因此
     * 调用方传入 {@code fallback} 用于兼容升级前的数据。
     *
     * @param profileId 卡片 id
     * @param landscape {@code true} 读取横版，{@code false} 读取竖版
     * @param slot      贴纸槽位
     * @param fallback  没有历史记录时使用的默认值
     * @return 该画幅方向下是否显示
     */
    public boolean loadDecorationVisible(String profileId, boolean landscape, int slot,
                                         boolean fallback) {
        JSONObject root = readJsonObject(decorationVisibilityKey(profileId));
        if (root == null) return fallback;
        JSONObject group = root.optJSONObject(landscape ? "landscape" : "portrait");
        if (group == null || !group.has(String.valueOf(slot))) return fallback;
        return group.optBoolean(String.valueOf(slot), fallback);
    }

    /**
     * 保存某个贴纸在竖版或横版下的可见状态；两个方向互不影响。
     *
     * @param profileId 卡片 id
     * @param landscape {@code true} 保存横版，{@code false} 保存竖版
     * @param slot      贴纸槽位
     * @param visible   是否显示
     */
    public void saveDecorationVisible(String profileId, boolean landscape, int slot,
                                      boolean visible) {
        String key = decorationVisibilityKey(profileId);
        JSONObject root = readJsonObject(key);
        if (root == null) root = new JSONObject();
        String groupName = landscape ? "landscape" : "portrait";
        JSONObject group = root.optJSONObject(groupName);
        if (group == null) {
            group = new JSONObject();
            try {
                root.put(groupName, group);
            } catch (JSONException ignored) {
                return;
            }
        }
        try {
            group.put(String.valueOf(slot), visible);
        } catch (JSONException ignored) {
            return;
        }
        preferences.edit().putString(key, root.toString()).apply();
    }

    private JSONObject readJsonObject(String key) {
        try {
            String json = preferences.getString(key, "");
            if (json == null || json.trim().isEmpty()) return null;
            return new JSONObject(json);
        } catch (Exception ignored) {
            return null;
        }
    }

    // ---------------------------------------------------------------------
    // Background framing
    // ---------------------------------------------------------------------

    /**
     * Background framing transform for one profile.
     *
     * <p>{@code scale} is clamped to {@code 1 .. 3}. {@code offsetX} and
     * {@code offsetY} are normalized to the card size and clamped to
     * {@code -1 .. 1}; they express how far the image centre is moved from the
     * card centre.</p>
     */
    public static final class BackgroundTransform {

        /** Smallest permitted background scale. */
        public static final float MIN_SCALE = 1f;

        /** Largest permitted background scale. */
        public static final float MAX_SCALE = 3f;

        /** Smallest permitted normalized offset. */
        public static final float MIN_OFFSET = -1f;

        /** Largest permitted normalized offset. */
        public static final float MAX_OFFSET = 1f;

        private float scale;
        private float offsetX;
        private float offsetY;

        /** Creates an identity transform: scale {@code 1}, offsets {@code 0}. */
        public BackgroundTransform() {
            this(1f, 0f, 0f);
        }

        /**
         * Creates a transform with clamped values.
         *
         * @param scale   background scale, clamped to {@link #MIN_SCALE} .. {@link #MAX_SCALE}
         * @param offsetX normalized horizontal offset, clamped to
         *                {@link #MIN_OFFSET} .. {@link #MAX_OFFSET}
         * @param offsetY normalized vertical offset, clamped to
         *                {@link #MIN_OFFSET} .. {@link #MAX_OFFSET}
         */
        public BackgroundTransform(float scale, float offsetX, float offsetY) {
            setScale(scale);
            setOffsetX(offsetX);
            setOffsetY(offsetY);
        }

        /**
         * Returns the background scale.
         *
         * @return background scale, in {@link #MIN_SCALE} .. {@link #MAX_SCALE}
         */
        public float getScale() {
            return scale;
        }

        /**
         * Sets the background scale.
         *
         * @param scale requested scale; clamped to
         *              {@link #MIN_SCALE} .. {@link #MAX_SCALE}, non-finite becomes 1
         */
        public void setScale(float scale) {
            this.scale = clamp(scale, MIN_SCALE, MAX_SCALE, 1f);
        }

        /**
         * Returns the normalized horizontal offset.
         *
         * @return normalized horizontal offset, in {@link #MIN_OFFSET} .. {@link #MAX_OFFSET}
         */
        public float getOffsetX() {
            return offsetX;
        }

        /**
         * Sets the normalized horizontal offset.
         *
         * @param offsetX requested offset; clamped to
         *                {@link #MIN_OFFSET} .. {@link #MAX_OFFSET}, non-finite becomes 0
         */
        public void setOffsetX(float offsetX) {
            this.offsetX = clamp(offsetX, MIN_OFFSET, MAX_OFFSET, 0f);
        }

        /**
         * Returns the normalized vertical offset.
         *
         * @return normalized vertical offset, in {@link #MIN_OFFSET} .. {@link #MAX_OFFSET}
         */
        public float getOffsetY() {
            return offsetY;
        }

        /**
         * Sets the normalized vertical offset.
         *
         * @param offsetY requested offset; clamped to
         *                {@link #MIN_OFFSET} .. {@link #MAX_OFFSET}, non-finite becomes 0
         */
        public void setOffsetY(float offsetY) {
            this.offsetY = clamp(offsetY, MIN_OFFSET, MAX_OFFSET, 0f);
        }

        private JSONObject toJson() throws JSONException {
            JSONObject object = new JSONObject();
            object.put("scale", scale);
            object.put("offsetX", offsetX);
            object.put("offsetY", offsetY);
            return object;
        }

        private static BackgroundTransform fromJson(JSONObject object) {
            if (object == null) return new BackgroundTransform();
            return new BackgroundTransform(
                    (float) object.optDouble("scale", 1),
                    (float) object.optDouble("offsetX", 0),
                    (float) object.optDouble("offsetY", 0));
        }
    }

    /**
     * Loads the background framing transform for one profile.
     *
     * @param profileId profile/card id; {@code null} is treated as an empty id
     * @return stored transform, or an identity transform when unset/corrupt
     */
    public BackgroundTransform loadBackgroundTransform(String profileId) {
        String json;
        try {
            json = preferences.getString(backgroundTransformKey(profileId), "");
        } catch (ClassCastException ignored) {
            return new BackgroundTransform();
        }
        if (json == null || json.trim().isEmpty()) return new BackgroundTransform();
        try {
            return BackgroundTransform.fromJson(new JSONObject(json));
        } catch (Exception ignored) {
            return new BackgroundTransform();
        }
    }

    /**
     * Stores the background framing transform for one profile.
     *
     * @param profileId profile/card id; {@code null} is treated as an empty id
     * @param transform transform to store; {@code null} stores an identity transform
     */
    public void saveBackgroundTransform(String profileId, BackgroundTransform transform) {
        BackgroundTransform value = transform == null ? new BackgroundTransform() : transform;
        String json;
        try {
            json = value.toJson().toString();
        } catch (JSONException ignored) {
            json = new JSONObject().toString();
        }
        preferences.edit().putString(backgroundTransformKey(profileId), json).apply();
    }

    // ---------------------------------------------------------------------
    // Global card surface style
    // ---------------------------------------------------------------------

    /** Visual treatment of the card surface. */
    public enum CardStyle {
        /** Opaque white surface. */
        WHITE,
        /** Translucent glass surface; pair with {@link ShareCardState#loadGlassOpacity()}. */
        GLASS;

        private static CardStyle fromStored(String value) {
            if (value != null) {
                for (CardStyle style : values()) {
                    if (style.name().equalsIgnoreCase(value.trim())) return style;
                }
            }
            return WHITE;
        }
    }

    /**
     * Loads the globally selected card surface style.
     *
     * @return stored style, or {@link CardStyle#WHITE} when unset/corrupt
     */
    public CardStyle loadCardStyle() {
        try {
            return CardStyle.fromStored(preferences.getString(KEY_CARD_STYLE, CardStyle.WHITE.name()));
        } catch (ClassCastException ignored) {
            return CardStyle.WHITE;
        }
    }

    /**
     * Stores the globally selected card surface style.
     *
     * @param style style to store; {@code null} selects {@link CardStyle#WHITE}
     */
    public void saveCardStyle(CardStyle style) {
        CardStyle value = style == null ? CardStyle.WHITE : style;
        preferences.edit().putString(KEY_CARD_STYLE, value.name()).apply();
    }

    /**
     * Loads the global glass opacity.
     *
     * @return opacity in {@link #MIN_GLASS_OPACITY} .. {@link #MAX_GLASS_OPACITY},
     *         defaulting to {@link #DEFAULT_GLASS_OPACITY} when unset/corrupt
     */
    public float loadGlassOpacity() {
        try {
            return clamp(preferences.getFloat(KEY_GLASS_OPACITY, DEFAULT_GLASS_OPACITY),
                    MIN_GLASS_OPACITY, MAX_GLASS_OPACITY, DEFAULT_GLASS_OPACITY);
        } catch (ClassCastException ignored) {
            return DEFAULT_GLASS_OPACITY;
        }
    }

    /**
     * Stores the global glass opacity.
     *
     * @param opacity requested opacity; clamped to
     *                {@link #MIN_GLASS_OPACITY} .. {@link #MAX_GLASS_OPACITY},
     *                non-finite becomes {@link #DEFAULT_GLASS_OPACITY}
     */
    public void saveGlassOpacity(float opacity) {
        preferences.edit().putFloat(KEY_GLASS_OPACITY,
                clamp(opacity, MIN_GLASS_OPACITY, MAX_GLASS_OPACITY, DEFAULT_GLASS_OPACITY)).apply();
    }

    // ---------------------------------------------------------------------
    // Rich-text drafts (name / bio runs)
    // ---------------------------------------------------------------------

    /**
     * Loads a per-profile rich-text draft for one field.
     *
     * <p>The canonical card data lives in the profile JSON, where a rich field is
     * itself the shared runs array. This draft mirrors the last editor state so the
     * share-card generator can restore it even while the card store has not been
     * written yet. Drafts written by this version carry a style-aware fingerprint and
     * a timestamp: a successful profile save deletes the draft, so a remaining timed
     * draft is the newest unsaved edit. Legacy drafts without a timestamp are only
     * used when both text and runs match {@code fallback}.</p>
     *
     * @param profileId profile/card id; {@code null} is treated as an empty id
     * @param field     field name such as {@code "name"} or {@code "subtitle"}
     * @param fallback  value to use when there is no matching draft; may be {@code null}
     * @return the matching draft, or {@code fallback} (never {@code null})
     */
    public RichText loadRichText(String profileId, String field, RichText fallback) {
        RichText safeFallback = fallback == null ? new RichText() : fallback;
        String json;
        try {
            json = preferences.getString(richTextKey(profileId, field), "");
        } catch (ClassCastException ignored) {
            return safeFallback;
        }
        if (json == null || json.trim().isEmpty()) return safeFallback;
        try {
            String trimmed = json.trim();
            if (trimmed.startsWith("[")) {
                // 旧版草稿没有时间戳和样式指纹，无法判断新旧；只有内容完全一致才采用，
                // 避免主编辑器已取消样式后又被旧草稿“复活”。
                RichText parsed = RichText.fromStored(new JSONArray(trimmed), false);
                if (parsed.isEmpty() && !safeFallback.isEmpty()) return safeFallback;
                return sameRichText(parsed, safeFallback) ? parsed : safeFallback;
            }
            JSONObject root = new JSONObject(trimmed);
            JSONArray runs = root.optJSONArray("runs");
            if (runs == null) return safeFallback;
            RichText parsed = RichText.fromStored(runs, false);
            if (parsed.isEmpty() && !safeFallback.isEmpty()) return safeFallback;
            String storedFingerprint = root.optString("fingerprint", "");
            String fallbackFingerprint = richTextFingerprint(safeFallback);
            if (!storedFingerprint.isEmpty() && storedFingerprint.equals(fallbackFingerprint)) {
                // 草稿与磁盘内容完全一致，用哪个都可以。
                return parsed;
            }
            long savedAt = root.optLong("savedAt", 0L);
            // 新版草稿带时间戳：成功持久化后会删除草稿，因此仍存在的草稿一定是
            // 尚未写入 profile 的最新编辑（包括进程在 500ms 窗口内被杀的情况）。
            if (savedAt > 0L) return parsed;
            // 旧版草稿只做严格匹配兜底。
            String text = root.optString("text", null);
            if (text != null && text.equals(safeFallback.plainText())
                    && sameRichText(parsed, safeFallback)) {
                return parsed;
            }
            return safeFallback;
        } catch (Exception ignored) {
            return safeFallback;
        }
    }

    /**
     * Stores a rich-text draft for one field. The runs array is written in full,
     * including every {@code b/i/u/c/s} member, together with the plain-text
     * fingerprint and a timestamp used by {@link #loadRichText(String, String, RichText)}.
     *
     * @param profileId profile/card id; {@code null} is treated as an empty id
     * @param field     field name such as {@code "name"} or {@code "subtitle"}
     * @param value     value to store; {@code null} stores an empty value
     */
    public void saveRichText(String profileId, String field, RichText value) {
        RichText safe = value == null ? new RichText() : value;
        JSONObject root = new JSONObject();
        try {
            root.put("version", 2);
            root.put("text", safe.plainText());
            root.put("runs", safe.toJsonArray());
            root.put("fingerprint", richTextFingerprint(safe));
            root.put("savedAt", System.currentTimeMillis());
        } catch (JSONException ignored) {
            // Unreachable with the values above.
        }
        preferences.edit().putString(richTextKey(profileId, field), root.toString()).apply();
    }

    /** Removes the rich-text draft for one field. */
    public void clearRichText(String profileId, String field) {
        preferences.edit().remove(richTextKey(profileId, field)).apply();
    }

    /** Removes both name and subtitle drafts for one profile. */
    public void clearRichText(String profileId) {
        preferences.edit()
                .remove(richTextKey(profileId, "name"))
                .remove(richTextKey(profileId, "subtitle"))
                .apply();
    }

    private static String richTextFingerprint(RichText value) {
        if (value == null) return "";
        return value.plainText() + "\u0000" + value.toJsonArray();
    }

    private static boolean sameRichText(RichText first, RichText second) {
        if (first == null || second == null) return first == second;
        return first.toJsonArray().toString().equals(second.toJsonArray().toString());
    }

    private static String richTextKey(String profileId, String field) {
        String normalizedField = field == null ? "" : field.trim().toLowerCase(java.util.Locale.US);
        StringBuilder safe = new StringBuilder(normalizedField.length());
        for (int index = 0; index < normalizedField.length(); index++) {
            char character = normalizedField.charAt(index);
            boolean allowed = character >= 'a' && character <= 'z'
                    || character >= '0' && character <= '9' || character == '_';
            safe.append(allowed ? character : '_');
        }
        return KEY_RICH_TEXT_PREFIX + safe + "." + normalizedProfileId(profileId);
    }

    // ---------------------------------------------------------------------
    // Custom background image
    // ---------------------------------------------------------------------

    /**
     * Compresses {@code bitmap} to a lossless PNG in {@code files/sharecard/},
     * associates the resulting path with {@code profileId}, and deletes the profile's
     * previous custom background, if any (including a legacy {@code .jpg} file).
     *
     * <p>PNG is used instead of JPEG so that transparent backgrounds keep their alpha
     * channel; JPEG has no alpha and would turn transparent pixels black. This method
     * performs file I/O and bitmap compression; call it off the main thread. The bitmap
     * is not recycled.</p>
     *
     * @param profileId profile/card id; must not be {@code null} or blank
     * @param bitmap    bitmap to persist; must not be {@code null}
     * @return absolute path of the new PNG, or {@code null} when the arguments are
     *         invalid or the image could not be written
     */
    public String saveCustomBackground(String profileId, Bitmap bitmap) {
        String staged = stageCustomBackground(profileId, bitmap);
        if (staged == null) return null;
        if (!commitCustomBackground(profileId, staged)) {
            discardStagedBackground(staged);
            return null;
        }
        return staged;
    }

    /**
     * 把图片写进 {@code sharecard/} 并返回暂存路径，但**不**更新 prefs。
     * 调用方可在确认 generation/画幅仍然有效后再调用
     * {@link #commitCustomBackground(String, String)}，避免快速切换画幅时旧结果覆盖新结果。
     *
     * @return 新文件绝对路径，失败返回 {@code null}
     */
    public String stageCustomBackground(String profileId, Bitmap bitmap) {
        if (bitmap == null || profileId == null || profileId.trim().isEmpty()) return null;

        synchronized (imageLock) {
            if (!imageDir.isDirectory() && !imageDir.mkdirs()) return null;

            String fileName = "background_" + safeFileToken(profileId) + "_"
                    + UUID.randomUUID().toString().replace("-", "") + BACKGROUND_EXTENSION;
            File target = new File(imageDir, fileName);
            if (!writeBitmapAtomically(target, bitmap)) return null;
            return target.getAbsolutePath();
        }
    }

    /**
     * 提交暂存图片：原子更新 prefs 后再删除旧图。使用 {@code commit()} 确保进程
     * 在删除旧文件前新路径已经落盘。
     *
     * @param profileId 卡片 id
     * @param stagedPath {@link #stageCustomBackground} 返回的路径
     * @return 是否提交成功
     */
    public boolean commitCustomBackground(String profileId, String stagedPath) {
        if (stagedPath == null || stagedPath.isEmpty()) return false;
        synchronized (imageLock) {
            File staged = new File(stagedPath);
            try {
                File directory = imageDir.getCanonicalFile();
                File canonical = staged.getCanonicalFile();
                if (!canonical.getPath().startsWith(directory.getPath() + File.separator)
                        || !canonical.isFile()) {
                    return false;
                }
            } catch (Exception ignored) {
                return false;
            }
            String previous = storedBackgroundPath(profileId);
            if (!preferences.edit()
                    .putString(customBackgroundKey(profileId), stagedPath)
                    .commit()) {
                return false;
            }
            deleteBackgroundVariants(previous, stagedPath);
            return true;
        }
    }

    /** 删除一个尚未提交的暂存背景文件。 */
    public void discardStagedBackground(String path) {
        synchronized (imageLock) {
            deleteImageFile(path);
        }
    }

    private boolean writeBitmapAtomically(File target, Bitmap bitmap) {
        File temp = new File(target.getParentFile(), target.getName() + ".tmp");
        boolean written;
        try (FileOutputStream output = new FileOutputStream(temp)) {
            written = bitmap.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, output);
        } catch (Exception ignored) {
            written = false;
        }
        if (!written) {
            //noinspection ResultOfMethodCallIgnored
            temp.delete();
            return false;
        }
        try {
            // rename 在同一目录内是原子操作；失败时回退到普通替换。
            java.nio.file.Files.move(temp.toPath(), target.toPath(),
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                    java.nio.file.StandardCopyOption.ATOMIC_MOVE);
        } catch (Exception ignored) {
            try {
                java.nio.file.Files.move(temp.toPath(), target.toPath(),
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            } catch (Exception second) {
                //noinspection ResultOfMethodCallIgnored
                temp.delete();
                //noinspection ResultOfMethodCallIgnored
                target.delete();
                return false;
            }
        }
        return true;
    }

    /**
     * Loads the custom background path associated with a profile.
     *
     * <p>The stored path is resolved against the filesystem: a {@code .png} sibling is
     * preferred, then a legacy {@code .jpg} sibling. This keeps backgrounds saved by
     * older versions usable while they are migrated to PNG on the next save.</p>
     *
     * @param profileId profile/card id; {@code null} is treated as an empty id
     * @return absolute path of an existing image, or an empty string when none is
     *         recorded or the file no longer exists
     */
    public String loadCustomBackgroundPath(String profileId) {
        return resolveBackgroundPath(storedBackgroundPath(profileId));
    }

    /**
     * Removes the custom background association for a profile and deletes the
     * underlying image (PNG, or a legacy JPEG) when it is inside this state's
     * {@code sharecard/} directory.
     *
     * @param profileId profile/card id; {@code null} is treated as an empty id
     * @return {@code true} when a stored association or image file was removed
     */
    public boolean deleteCustomBackground(String profileId) {
        synchronized (imageLock) {
            String key = customBackgroundKey(profileId);
            boolean hadAssociation;
            try {
                hadAssociation = preferences.contains(key);
            } catch (ClassCastException ignored) {
                hadAssociation = false;
            }
            String storedPath = storedBackgroundPath(profileId);
            preferences.edit().remove(key).commit();
            boolean deleted = deleteBackgroundVariants(storedPath, null);
            return hadAssociation || deleted;
        }
    }

    /**
     * 返回所有已关联的自定义背景（profileId 到现存文件路径），供备份使用。
     * 仅包含能解析到真实文件的记录。
     */
    public java.util.Map<String, String> customBackgroundFiles() {
        java.util.Map<String, String> result = new java.util.LinkedHashMap<>();
        for (String key : new ArrayList<>(preferences.getAll().keySet())) {
            if (!key.startsWith(KEY_CUSTOM_BACKGROUND_PREFIX)) continue;
            String profileId = key.substring(KEY_CUSTOM_BACKGROUND_PREFIX.length());
            String path = resolveBackgroundPath(storedBackgroundPath(profileId));
            if (!path.isEmpty()) result.put(profileId, path);
        }
        return result;
    }

    /**
     * 恢复备份时把一个外部 PNG 收编到 {@code sharecard/} 并绑定到指定卡片。
     *
     * @param profileId 卡片 id
     * @param source    备份解压出的有效图片文件
     * @return 新文件路径，失败返回 {@code null}
     */
    public String adoptCustomBackground(String profileId, File source) {
        if (profileId == null || profileId.trim().isEmpty() || source == null
                || !source.isFile()) {
            return null;
        }
        synchronized (imageLock) {
            if (!imageDir.isDirectory() && !imageDir.mkdirs()) return null;
            String fileName = "background_" + safeFileToken(profileId) + "_"
                    + UUID.randomUUID().toString().replace("-", "") + BACKGROUND_EXTENSION;
            File target = new File(imageDir, fileName);
            File temp = new File(imageDir, target.getName() + ".tmp");
            try {
                java.nio.file.Files.copy(source.toPath(), temp.toPath(),
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                java.nio.file.Files.move(temp.toPath(), target.toPath(),
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                        java.nio.file.StandardCopyOption.ATOMIC_MOVE);
            } catch (Exception ignored) {
                try {
                    java.nio.file.Files.move(temp.toPath(), target.toPath(),
                            java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                } catch (Exception second) {
                    //noinspection ResultOfMethodCallIgnored
                    temp.delete();
                    return null;
                }
            }
            String previous = storedBackgroundPath(profileId);
            if (!preferences.edit()
                    .putString(customBackgroundKey(profileId), target.getAbsolutePath())
                    .commit()) {
                //noinspection ResultOfMethodCallIgnored
                target.delete();
                return null;
            }
            deleteBackgroundVariants(previous, target.getAbsolutePath());
            return target.getAbsolutePath();
        }
    }

    // ---------------------------------------------------------------------
    // Share-card avatar override
    // ---------------------------------------------------------------------

    /**
     * Saves a share-card-only avatar (the card's own avatar stays untouched) and
     * returns its path. Call off the main thread because the PNG is compressed here.
     */
    public String saveAvatarOverride(String profileId, Bitmap bitmap) {
        if (bitmap == null || profileId == null || profileId.trim().isEmpty()) return null;
        synchronized (imageLock) {
            if (!imageDir.isDirectory() && !imageDir.mkdirs()) return null;
            String fileName = "avatar_" + safeFileToken(profileId) + "_"
                    + UUID.randomUUID().toString().replace("-", "") + BACKGROUND_EXTENSION;
            File target = new File(imageDir, fileName);
            if (!writeBitmapAtomically(target, bitmap)) return null;
            String previous = storedAvatarPath(profileId);
            if (!preferences.edit()
                    .putString(avatarOverrideKey(profileId), target.getAbsolutePath())
                    .commit()) {
                //noinspection ResultOfMethodCallIgnored
                target.delete();
                return null;
            }
            if (!previous.equals(target.getAbsolutePath())) deleteImageFile(previous);
            return target.getAbsolutePath();
        }
    }

    /** @return an existing share-card avatar override path, or an empty string. */
    public String loadAvatarOverridePath(String profileId) {
        String stored = storedAvatarPath(profileId);
        return stored.isEmpty() || !new File(stored).isFile() ? "" : stored;
    }

    /** Removes the share-card avatar override and its image file. */
    public void deleteAvatarOverride(String profileId) {
        synchronized (imageLock) {
            String stored = storedAvatarPath(profileId);
            preferences.edit().remove(avatarOverrideKey(profileId)).apply();
            deleteImageFile(stored);
            deleteAvatarFiles(profileId);
        }
    }

    private String storedAvatarPath(String profileId) {
        try {
            String path = preferences.getString(avatarOverrideKey(profileId), "");
            return path == null ? "" : path;
        } catch (ClassCastException ignored) {
            return "";
        }
    }

    private void deleteAvatarFiles(String profileId) {
        String token = safeFileToken(profileId);
        File[] files = imageDir.listFiles();
        if (files == null) return;
        String prefix = "avatar_" + token + "_";
        for (File file : files) {
            if (file.getName().startsWith(prefix)) deleteImageFile(file.getAbsolutePath());
        }
    }

    /**
     * 删除卡片时清理它在分享卡编辑器里的全部痕迹：自定义背景与原图、
     * decorations/背景变换/富文本草稿/横竖可见性以及 editor_ui.* 偏好。
     *
     * @param profileId 被删除卡片的 id
     */
    public void deleteProfileData(String profileId) {
        String normalized = normalizedProfileId(profileId);
        deleteCustomBackground(profileId);
        deleteOriginalFiles(profileId);
        deleteAvatarFiles(profileId);
        String suffix = "." + normalized;
        SharedPreferences.Editor editor = preferences.edit();
        for (String key : new ArrayList<>(preferences.getAll().keySet())) {
            if (key.endsWith(suffix)) editor.remove(key);
        }
        editor.commit();
    }

    private void deleteOriginalFiles(String profileId) {
        if (profileId == null) return;
        String token = safeFileToken(profileId);
        String raw = normalizedProfileId(profileId);
        deleteImageFile(new File(imageDir, "background_" + token + "_original.png").getAbsolutePath());
        deleteImageFile(new File(imageDir, "background_" + token + "_original.jpg").getAbsolutePath());
        if (!raw.equals(token)) {
            deleteImageFile(new File(imageDir, "background_" + raw + "_original.png").getAbsolutePath());
            deleteImageFile(new File(imageDir, "background_" + raw + "_original.jpg").getAbsolutePath());
        }
        // 清理未确认的候选原图和写了一半的临时文件。
        File[] files = imageDir.listFiles();
        if (files == null) return;
        String prefix = "background_" + token + "_original_";
        for (File file : files) {
            if (file.getName().startsWith(prefix)) deleteImageFile(file.getAbsolutePath());
        }
    }

    private String storedBackgroundPath(String profileId) {
        try {
            String path = preferences.getString(customBackgroundKey(profileId), "");
            return path == null ? "" : path;
        } catch (ClassCastException ignored) {
            return "";
        }
    }

    /**
     * Resolves {@code storedPath} to an existing file, preferring the PNG sibling and
     * falling back to the legacy JPEG sibling.
     */
    private static String resolveBackgroundPath(String storedPath) {
        if (storedPath == null || storedPath.isEmpty()) return "";
        File stored = new File(storedPath);
        File directory = stored.getParentFile();
        if (directory != null) {
            String baseName = baseName(stored.getName());
            File png = new File(directory, baseName + BACKGROUND_EXTENSION);
            if (png.isFile()) return png.getAbsolutePath();
            File legacy = new File(directory, baseName + LEGACY_BACKGROUND_EXTENSION);
            if (legacy.isFile()) return legacy.getAbsolutePath();
        }
        return stored.isFile() ? stored.getAbsolutePath() : "";
    }

    /**
     * Deletes all known variants of a stored background path, keeping {@code keepPath}
     * untouched. Image files outside this state's image directory are ignored by
     * {@link #deleteImageFile(String)}.
     */
    private boolean deleteBackgroundVariants(String storedPath, String keepPath) {
        if (storedPath == null || storedPath.isEmpty()) return false;
        File stored = new File(storedPath);
        File directory = stored.getParentFile();
        boolean deleted = deleteImageFileUnless(stored.getAbsolutePath(), keepPath);
        if (directory == null) return deleted;
        String baseName = baseName(stored.getName());
        deleted |= deleteImageFileUnless(
                new File(directory, baseName + BACKGROUND_EXTENSION).getAbsolutePath(), keepPath);
        deleted |= deleteImageFileUnless(
                new File(directory, baseName + LEGACY_BACKGROUND_EXTENSION).getAbsolutePath(), keepPath);
        return deleted;
    }

    private boolean deleteImageFileUnless(String path, String keepPath) {
        if (keepPath != null && keepPath.equals(path)) return false;
        return deleteImageFile(path);
    }

    private static String baseName(String fileName) {
        int dot = fileName.lastIndexOf('.');
        return dot > 0 ? fileName.substring(0, dot) : fileName;
    }

    private boolean deleteImageFile(String path) {
        if (path == null || path.isEmpty()) return false;
        try {
            File file = new File(path).getCanonicalFile();
            File directory = imageDir.getCanonicalFile();
            if (!file.getPath().startsWith(directory.getPath() + File.separator)) return false;
            return file.isFile() && file.delete();
        } catch (Exception ignored) {
            return false;
        }
    }

    // ---------------------------------------------------------------------
    // Keys and small helpers
    // ---------------------------------------------------------------------

    private static String decorationsKey(String profileId) {
        return KEY_DECORATIONS_PREFIX + normalizedProfileId(profileId);
    }

    private static String decorationVisibilityKey(String profileId) {
        return KEY_DECORATION_VISIBILITY_PREFIX + normalizedProfileId(profileId);
    }

    private static String backgroundTransformKey(String profileId) {
        return KEY_BACKGROUND_TRANSFORM_PREFIX + normalizedProfileId(profileId);
    }

    private static String customBackgroundKey(String profileId) {
        return KEY_CUSTOM_BACKGROUND_PREFIX + normalizedProfileId(profileId);
    }

    private static String avatarOverrideKey(String profileId) {
        return KEY_AVATAR_OVERRIDE_PREFIX + normalizedProfileId(profileId);
    }

    private static String normalizedProfileId(String profileId) {
        return profileId == null ? "" : profileId.trim();
    }

    static String safeFileToken(String profileId) {
        String value = normalizedProfileId(profileId);
        StringBuilder token = new StringBuilder(Math.min(value.length(), 48));
        for (int index = 0; index < value.length() && token.length() < 48; index++) {
            char character = value.charAt(index);
            boolean allowed = character >= 'a' && character <= 'z'
                    || character >= 'A' && character <= 'Z'
                    || character >= '0' && character <= '9'
                    || character == '-' || character == '_';
            token.append(allowed ? character : '_');
        }
        return token.length() == 0 ? "profile" : token.toString();
    }

    /**
     * Clamps a finite value into {@code [min, max]}.
     *
     * @param value    requested value
     * @param min      inclusive lower bound
     * @param max      inclusive upper bound
     * @param fallback value used when {@code value} is NaN or infinite
     * @return clamped value
     */
    private static float clamp(float value, float min, float max, float fallback) {
        if (!Float.isFinite(value)) return fallback;
        return Math.max(min, Math.min(max, value));
    }
}

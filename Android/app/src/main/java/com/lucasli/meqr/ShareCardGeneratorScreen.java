package com.lucasli.meqr;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * Full-screen editor screen for the share card (扩列图) generator.
 *
 * <p>The screen owns only presentation and editor wiring. Card data is still owned by
 * {@link MeQrProfile}; durable card/editor state is read from and written to
 * {@link ShareCardState}. The export pipeline is intentionally not part of this class:
 * the host supplies a {@link Listener}, calls {@link #createExportConfig()} and performs
 * the full-resolution render/save itself.</p>
 *
 * <p>Usage from the hosting activity:</p>
 *
 * <pre>{@code
 * ShareCardGeneratorScreen screen = new ShareCardGeneratorScreen(this, profile,
 *         new ShareCardGeneratorScreen.Listener() {
 *             @Override public void onSave() {
 *                 ShareCardRenderer.ShareCardConfig config = screen.createExportConfig();
 *                 MeQrItem item = screen.getSelectedQrItem();
 *                 // Render/export at config.aspect's full resolution.
 *             }
 *
 *             @Override public void onRequestCustomBackground(ShareCardGeneratorScreen s) {
 *                 // Launch the cropper here, then call
 *                 // s.setCustomBackgroundPath(savedPath) or s.refreshPreview().
 *             }
 *         });
 * screen.show();
 * }</pre>
 *
 * <p>All text is looked up through {@link I18n}; keys added by this screen are listed in
 * the comment block at the end of this file. Missing keys fall back to Simplified
 * Chinese so the screen remains usable while those keys are being added.</p>
 */
final class ShareCardGeneratorScreen {

    /** Host integration points. */
    interface Listener {
        /** Called when the user taps the enabled save button. */
        void onSave();

        /**
         * Placeholder entry point for the custom-background cropper (implemented in
         * another change). The host should launch its picker/cropper and later call
         * {@link #setCustomBackgroundPath(String)} or {@link #refreshPreview()}.
         */
        default void onRequestCustomBackground(ShareCardGeneratorScreen screen) {
        }

        /** Launch the avatar picker/cropper; the host calls {@link #setAvatarOverridePath}. */
        default void onRequestAvatar(ShareCardGeneratorScreen screen) {
        }

        /** Called after the dialog has been dismissed and its rendering resources released. */
        default void onDismiss() {
        }

        /** Called after the name/bio rich text was edited, so the host can save the card.
         *  @return {@code true} when the profile was persisted successfully */
        default boolean onProfileChanged(ShareCardGeneratorScreen screen) {
            return false;
        }

        /**
         * Called after the user switches the output aspect ratio. The host uses this to
         * re-crop a previously chosen custom background (center crop) to the new ratio.
         */
        default void onAspectChanged(ShareCardGeneratorScreen screen) {
        }
    }

    private static final String TAG = "MeQR";
    private static final int PREVIEW_WIDTH = 720;
    private static final long PREVIEW_DEBOUNCE_MS = 300L;
    private static final long PREVIEW_THROTTLE_MS = 80L;
    private static final long RICH_DRAFT_DELAY_MS = 400L;
    private static final long PROFILE_PERSIST_DELAY_MS = 700L;
    private static final long KEYBOARD_DELAY_MS = 320L;
    private static final String UI_KEY_PREFIX = "editor_ui.";

    // Existing I18n keys reused by this screen.
    private static final String KEY_CANCEL = "cancel";
    private static final String KEY_SAVE = "save";
    private static final String KEY_PLATFORM = "platform";
    private static final String KEY_OPACITY = "opacity";
    private static final String KEY_GLASS = "glassEffect";
    private static final String KEY_GLASS_SURFACE = "shareCardSurfaceGlass";
    private static final String KEY_GLASS_OPACITY = "shareCardGlassOpacity";
    private static final String KEY_DECORATIONS = "cardDecorations";
    private static final String KEY_DECORATION_SIZE = "cardDecorationSize";
    private static final String KEY_DECORATION_ROTATION = "cardDecorationRotation";

    // New keys added by this screen (listed again in the block comment at EOF).
    private static final String KEY_TITLE = "shareCardGeneratorTitle";
    private static final String KEY_ASPECT = "shareCardAspect";
    private static final String KEY_QR_PLATFORM = "shareCardQrPlatform";
    private static final String KEY_SHOW_PLATFORM = "shareCardShowPlatformName";
    private static final String KEY_BACKGROUND = "shareCardBackground";
    private static final String KEY_BG_GRADIENT = "shareCardBackgroundGradient";
    private static final String KEY_BG_CARD = "shareCardBackgroundCard";
    private static final String KEY_BG_CUSTOM = "shareCardBackgroundCustom";
    private static final String KEY_PICK_CUSTOM = "shareCardPickCustomBackground";
    private static final String KEY_CUSTOM_EMPTY = "shareCardCustomBackgroundEmpty";
    private static final String KEY_SURFACE = "shareCardSurface";
    private static final String KEY_SURFACE_WHITE = "shareCardSurfaceWhite";
    private static final String KEY_DISPLAY = "shareCardDisplay";
    private static final String KEY_SHOW_TAGS = "shareCardShowTags";
    private static final String KEY_DECORATION_SLOT = "shareCardDecorationSlot";
    private static final String KEY_DECORATION_VISIBLE = "shareCardDecorationVisible";
    private static final String KEY_NO_PLATFORM = "shareCardNoPlatform";
    private static final String KEY_SAVE_DISABLED = "shareCardSaveDisabled";
    private static final String KEY_PREVIEW_LOADING = "shareCardPreviewLoading";
    private static final String KEY_PREVIEW_FAILED = "shareCardPreviewFailed";
    private static final String KEY_ADJUST = "shareCardAdjust";
    private static final String KEY_DONE = "done";
    private static final String KEY_ZONE_AVATAR = "shareZoneAvatar";
    private static final String KEY_ZONE_NAME = "shareZoneName";
    private static final String KEY_ZONE_BIO = "shareZoneBio";
    private static final String KEY_ZONE_TAGS = "shareZoneTags";
    private static final String KEY_ZONE_QR = "shareZoneQr";
    private static final String KEY_DECORATION_UNSAFE = "shareCardDecorationUnsafe";
    private static final String KEY_RETURN_PREVIOUS = "shareCardReturnPrevPosition";
    private static final String KEY_BLOCK_TITLE = "shareCardBlockTitle";
    private static final String KEY_BLOCK_RESTORE = "shareCardBlockRestore";
    private static final String KEY_BLOCK_KEEP = "shareCardBlockKeep";
    private static final String[] ASPECT_LABELS = {"3:4", "4:3", "1:1", "9:16", "16:9"};

    private final Activity activity;
    private final MeQrProfile profile;
    private final ShareCardState state;
    private final I18n i18n;
    private final Listener listener;
    private final SharedPreferences uiPreferences;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    // One render in flight and at most one queued snapshot. Newer edits replace queued
    // work and generation checks throw away results that finished too late.
    private final ThreadPoolExecutor previewExecutor =
            new ThreadPoolExecutor(1, 1, 0L, TimeUnit.MILLISECONDS,
                    new ArrayBlockingQueue<>(1),
                    new ThreadPoolExecutor.DiscardOldestPolicy());
    private volatile long previewGeneration;
    private Runnable pendingPreview;
    private Runnable pendingThrottle;
    private boolean closed;

    private Dialog dialog;
    private ImageView preview;
    private FrameLayout previewFrame;
    private TextView previewHint;
    private Bitmap previewBitmap;
    private Bitmap previewBackgroundBitmap;
    private ShareCardPreviewOverlay previewOverlay;
    private Button saveButton;
    private TextView saveHint;
    private LinearLayout adjustPanel;
    private ScrollView adjustScroll;
    private View nameSectionView;
    private View bioSectionView;
    private View platformSectionView;
    private View backgroundSectionView;
    private View displaySectionView;
    private LinearLayout unsafeBanner;
    private TextView unsafeBannerText;
    private RectF[] previewZones;
    private String avatarOverridePath = "";
    private int unsafeSlot = -1;
    private int dismissedUnsafeSlot = -1;
    private final Map<Integer, ShareCardState.DecorationLayout> previousLayouts = new HashMap<>();
    private final Set<Integer> legalDecorationSlots = new HashSet<>();
    private final Set<Integer> confirmedBlockSlots = new HashSet<>();

    private TextView[] aspectButtons;
    private TextView[] backgroundButtons;
    private TextView[] surfaceButtons;
    private View customBackgroundActions;
    private TextView customBackgroundHint;
    private TextView decorationsHiddenHint;
    private View glassOpacityRow;
    private SeekBar glassOpacityBar;
    private TextView glassOpacityValue;
    private Spinner platformSpinner;
    private boolean spinnerListenerMuted;

    private final List<DecorationControls> decorationControls = new ArrayList<>();
    private final List<ShareCardState.DecorationLayout> decorations = new ArrayList<>();
    // [0] 竖版可见，[1] 横版可见；两个方向各自持久化，互不影响。
    private final boolean[][] decorationVisible = new boolean[2][ShareCardState.DecorationLayout.MAX_SLOT + 1];
    private RichTextEditor nameEditor;
    private RichTextEditor subtitleEditor;
    private EditText nameField;
    private EditText bioField;
    private Runnable pendingProfilePersist;
    private Runnable pendingRichDraft;
    private boolean draftNameDirty;
    private boolean draftSubtitleDirty;

    private ShareCardState.AspectRatio aspectRatio;
    private ShareCardState.CardStyle cardStyle;
    private float glassOpacity;
    private ShareCardRenderer.Background backgroundMode;
    private String customBackgroundPath = "";
    private boolean showTags;
    private boolean showPlatformName;
    private int selectedIndex;

    /**
     * Creates the screen. The caller owns the lifecycle and must call {@link #show()}.
     *
     * @param activity hosting activity, used for the full-screen dialog and theme
     * @param profile  profile being exported; its QR items and card content are read-only
     * @param listener save/custom-background callbacks; may be {@code null}
     */
    ShareCardGeneratorScreen(Activity activity, MeQrProfile profile, Listener listener) {
        if (activity == null) throw new NullPointerException("activity");
        if (profile == null) throw new NullPointerException("profile");
        this.activity = activity;
        this.profile = profile;
        this.listener = listener;
        this.state = new ShareCardState(activity);
        this.i18n = new I18n(activity);
        this.uiPreferences = activity.getSharedPreferences(ShareCardState.PREFS_NAME, Context.MODE_PRIVATE);
    }

    /**
     * Convenience entry point that creates and immediately shows the screen.
     *
     * @return the shown screen, so the host can keep it for custom-background callbacks
     */
    static ShareCardGeneratorScreen show(Activity activity, MeQrProfile profile, Listener listener) {
        ShareCardGeneratorScreen screen = new ShareCardGeneratorScreen(activity, profile, listener);
        screen.show();
        return screen;
    }

    /** Shows the dialog. Calling this more than once while visible is a no-op. */
    void show() {
        if (closed || (dialog != null && dialog.isShowing())) return;
        loadEditorState();
        buildUi();
        dialog.show();
        Ui.fullscreenDialogWindow(dialog, Ui.BG, Ui.BG, systemBarFlags());
        Window window = dialog.getWindow();
        if (window != null) {
            if (Build.VERSION.SDK_INT >= 29) window.setNavigationBarDividerColor(Ui.BG);
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        updatePreviewNow();
    }

    /** Dismisses the dialog. Rendering resources are released from the dismiss listener. */
    void dismiss() {
        if (dialog != null && dialog.isShowing()) dialog.dismiss();
    }

    /**
     * Returns the full-resolution config the export layer should render. The preview uses
     * the same config but scales the resulting bitmap down; this method never scales the
     * aspect dimensions.
     *
     * @return a fresh mutable config snapshot, never {@code null}
     */
    ShareCardRenderer.ShareCardConfig createExportConfig() {
        ShareCardRenderer.ShareCardConfig config = new ShareCardRenderer.ShareCardConfig();
        config.aspect = toRenderAspect(aspectRatio);
        config.surface = cardStyle == ShareCardState.CardStyle.GLASS
                ? ShareCardRenderer.Surface.GLASS : ShareCardRenderer.Surface.WHITE;
        config.glassOpacity = glassOpacity;
        config.showTags = showTags;
        config.showPlatformName = showPlatformName;
        config.background = backgroundMode;
        config.customImagePath = customBackgroundPath;
        config.avatarPath = avatarOverridePath;
        config.transform = toRenderTransform(state.loadBackgroundTransform(profile.id));
        applyVisibilityToLayouts();
        for (ShareCardState.DecorationLayout layout : decorations) {
            config.decorations.add(toRenderDecoration(layout));
        }
        MeQrItem item = selectedItem();
        if (item != null) config.platformName = platformDisplayName(item);
        return config;
    }

    /** @return currently selected QR platform item, or {@code null} when there is none */
    MeQrItem getSelectedQrItem() {
        return selectedItem();
    }

    /** @return selected aspect ratio, persisted globally through {@link ShareCardState} */
    ShareCardState.AspectRatio getAspectRatio() {
        return aspectRatio;
    }

    /**
     * Sets the custom background path after the cropper/picker produced (and normally
     * persisted) an image. This does <b>not</b> switch the background mode: only the
     * host's explicit {@link #updateCustomBackgroundPath(String, boolean)} may activate
     * custom mode, so changing the aspect ratio can never force a mode change.
     *
     * @param path absolute image path, or {@code null}/empty to clear
     */
    void setCustomBackgroundPath(String path) {
        updateCustomBackgroundPath(path, false);
    }

    /**
     * 更新自定义背景路径。
     *
     * @param path     绝对路径，空字符串表示清除
     * @param activate 是否同时切换到“自定义图”模式；重裁时应传 {@code false}
     */
    void updateCustomBackgroundPath(String path, boolean activate) {
        customBackgroundPath = path == null ? "" : path.trim();
        if (activate && !customBackgroundPath.isEmpty()) {
            backgroundMode = ShareCardRenderer.Background.CUSTOM_IMAGE;
            persistBackgroundMode();
        }
        updateBackgroundButtons();
        updateCustomBackgroundActions();
        schedulePreview();
    }

    /** @return 当前背景模式是否为自定义图，宿主据此决定切画幅时是否重裁 */
    boolean isCustomBackgroundActive() {
        return backgroundMode == ShareCardRenderer.Background.CUSTOM_IMAGE;
    }

    /** Requests a preview refresh after the host changed persisted state or the profile. */
    void refreshPreview() {
        schedulePreview();
    }

    // ---------------------------------------------------------------------
    // State
    // ---------------------------------------------------------------------

    private void loadEditorState() {
        aspectRatio = state.loadAspectRatio();
        cardStyle = state.loadCardStyle();
        glassOpacity = state.loadGlassOpacity();
        String customPath = state.loadCustomBackgroundPath(profile.id);
        customBackgroundPath = customPath == null ? "" : customPath;
        avatarOverridePath = state.loadAvatarOverridePath(profile.id);
        backgroundMode = loadBackgroundMode();
        // ShareCardState owns all card data, but it has no API yet for these four
        // editor-only choices. Keep them in the same profile-scoped preference file,
        // behind an isolated editor_ui.* namespace, so reopening the editor restores
        // what the user last chose without changing ShareCardState.
        showTags = readUiBoolean("show_tags", true);
        showPlatformName = readUiBoolean("show_platform_name", true);
        selectedIndex = loadSelectedIndex();
        loadDecorations();
    }

    private ShareCardRenderer.Background loadBackgroundMode() {
        String stored = readUiString("background", "");
        if (stored != null && !stored.isEmpty()) {
            try {
                return ShareCardRenderer.Background.valueOf(stored);
            } catch (IllegalArgumentException ignored) {
                // Fall through to the derived default.
            }
        }
        return customBackgroundPath.isEmpty()
                ? ShareCardRenderer.Background.GRADIENT
                : ShareCardRenderer.Background.CUSTOM_IMAGE;
    }

    private int loadSelectedIndex() {
        if (profile.qrItems.isEmpty()) return -1;
        String storedId = readUiString("selected_item", "");
        if (storedId != null && !storedId.isEmpty()) {
            for (int index = 0; index < profile.qrItems.size(); index++) {
                MeQrItem item = profile.qrItems.get(index);
                if (item != null && storedId.equals(item.id)) return index;
            }
        }
        return 0;
    }

    private void loadDecorations() {
        decorations.clear();
        List<ShareCardState.DecorationLayout> stored = state.loadDecorations(profile.id);
        for (int slot = ShareCardState.DecorationLayout.MIN_SLOT;
             slot <= ShareCardState.DecorationLayout.MAX_SLOT; slot++) {
            ShareCardState.DecorationLayout layout = null;
            for (ShareCardState.DecorationLayout candidate : stored) {
                if (candidate != null && candidate.getSlot() == slot) {
                    layout = candidate;
                    break;
                }
            }
            CardDecoration source = profile.decoration(slot);
            String sourcePath = source == null || source.imagePath == null
                    ? "" : source.imagePath.trim();
            String storedPath = layout == null || layout.getImagePath() == null
                    ? "" : layout.getImagePath().trim();
            boolean needsSeed = source != null
                    && (storedPath.isEmpty() || !storedPath.equals(sourcePath));
            if (needsSeed) {
                // 旧逻辑会把空 slot 也整体持久化；卡片编辑器后来新增/替换贴纸时，
                // 这里重新从 profile 播种位置/大小，并把实际图片路径写回 layout，
                // 之后用户在分享卡里的调整才会被持久化（M-07）。
                float x = source.hasPosition() ? source.x : 0.5f;
                float y = source.hasPosition() ? source.y : 0.5f;
                boolean hidden = layout != null && layout.isHidden();
                layout = new ShareCardState.DecorationLayout(slot, sourcePath, x, y,
                        source.scale, source.rotation, hidden);
            } else if (layout == null) {
                layout = new ShareCardState.DecorationLayout(slot, "");
            }
            decorations.add(layout);
            boolean legacyVisible = !layout.isHidden();
            decorationVisible[0][slot] = state.loadDecorationVisible(profile.id, false, slot, legacyVisible);
            decorationVisible[1][slot] = state.loadDecorationVisible(profile.id, true, slot, legacyVisible);
        }
        applyVisibilityToLayouts();
    }

    /** 当前画幅是否横版；1:1 归入竖版，避免出现第三种状态。 */
    private boolean isLandscapeAspect() {
        return aspectRatio != null && aspectRatio.getWidth() > aspectRatio.getHeight();
    }

    /** 把当前画幅方向的可见性写回内存 layout，供渲染/导出使用。 */
    private void applyVisibilityToLayouts() {
        int orientation = isLandscapeAspect() ? 1 : 0;
        for (ShareCardState.DecorationLayout layout : decorations) {
            int slot = layout.getSlot();
            if (slot >= 0 && slot < decorationVisible[orientation].length) {
                layout.setHidden(!decorationVisible[orientation][slot]);
            }
        }
    }

    private MeQrItem selectedItem() {
        if (profile.qrItems.isEmpty()) return null;
        int index = Math.max(0, Math.min(selectedIndex, profile.qrItems.size() - 1));
        return profile.qrItems.get(index);
    }

    private void persistDecorations() {
        state.saveDecorations(profile.id, decorations);
        // 同时把两个方向的可见性都落盘，避免只存了一个方向时，另一个方向
        // 在下次打开时回退到当前方向的 hidden 值。
        for (ShareCardState.DecorationLayout layout : decorations) {
            int slot = layout.getSlot();
            if (slot < 0 || slot >= decorationVisible[0].length) continue;
            state.saveDecorationVisible(profile.id, false, slot, decorationVisible[0][slot]);
            state.saveDecorationVisible(profile.id, true, slot, decorationVisible[1][slot]);
        }
        updateDecorationsHiddenHint();
    }

    private void persistBackgroundMode() {
        uiPreferences.edit().putString(uiKey("background"), backgroundMode.name()).apply();
    }

    private String uiKey(String name) {
        String id = profile.id == null ? "" : profile.id.trim();
        return UI_KEY_PREFIX + name + "." + id;
    }

    private boolean readUiBoolean(String name, boolean fallback) {
        try {
            return uiPreferences.getBoolean(uiKey(name), fallback);
        } catch (ClassCastException ignored) {
            return fallback;
        }
    }

    private String readUiString(String name, String fallback) {
        try {
            String value = uiPreferences.getString(uiKey(name), fallback);
            return value == null ? fallback : value;
        } catch (ClassCastException ignored) {
            return fallback;
        }
    }

    // ---------------------------------------------------------------------
    // UI construction
    // ---------------------------------------------------------------------

    private void buildUi() {
        dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setCanceledOnTouchOutside(false);

        LinearLayout page = new LinearLayout(activity);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(Ui.BG);

        page.addView(buildTopBar());

        FrameLayout content = new FrameLayout(activity);
        // The live preview dominates the whole content area; it fits (letterboxes)
        // internally, so every aspect ratio uses the same large viewport.
        previewFrame = new FrameLayout(activity);
        preview = new ImageView(activity);
        preview.setScaleType(ImageView.ScaleType.FIT_CENTER);
        preview.setAdjustViewBounds(false);
        previewFrame.addView(preview, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        previewHint = Ui.text(activity, text(KEY_PREVIEW_LOADING, "正在生成预览…"), Ui.MUTED, 13);
        previewHint.setGravity(Gravity.CENTER);
        previewHint.setPadding(dp(14), dp(9), dp(14), dp(9));
        previewHint.setBackground(Ui.rounded(Ui.SURFACE, dp(12), Ui.BORDER, dp(1)));
        FrameLayout.LayoutParams hintParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        previewFrame.addView(previewHint, hintParams);

        // The interactive preview overlay (zones, taps, sticker/background gestures) is
        // created on the first delivered render in deliverPreview().
        preview.setVisibility(View.GONE);

        FrameLayout.LayoutParams frameParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        frameParams.setMargins(dp(12), dp(4), dp(12), dp(6));
        content.addView(previewFrame, frameParams);

        content.addView(buildUnsafeBanner(), topOverlayParams());
        content.addView(buildAdjustTrigger(), adjustTriggerParams());
        buildAdjustPanel(content);

        page.addView(content, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        page.addView(buildBottomBar());
        dialog.setContentView(page);
        dialog.setOnDismissListener(ignored -> dispose());
        updatePreviewFrameHeight();
        updateServiceState();
    }

    private FrameLayout.LayoutParams topOverlayParams() {
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        params.setMargins(dp(20), dp(12), dp(20), 0);
        return params;
    }

    private View buildUnsafeBanner() {
        unsafeBanner = new LinearLayout(activity);
        unsafeBanner.setOrientation(LinearLayout.VERTICAL);
        unsafeBanner.setPadding(dp(12), dp(8), dp(10), dp(8));
        unsafeBanner.setBackground(Ui.rounded(
                Color.argb(246, 255, 250, 242), dp(14), Color.argb(170, 255, 140, 0), dp(1)));
        unsafeBanner.setVisibility(View.GONE);

        LinearLayout header = new LinearLayout(activity);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        unsafeBannerText = Ui.text(activity,
                text(KEY_DECORATION_UNSAFE,
                        "您的QQ人摆放位置可能会导致部分内容不可读，建议您手动确认或者返回之前的位置"),
                Color.rgb(255, 140, 0), 12);
        unsafeBannerText.setLineSpacing(dp(1), 1f);
        header.addView(unsafeBannerText, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView close = Ui.boldText(activity, "×", Color.rgb(255, 140, 0), 20);
        close.setGravity(Gravity.CENTER);
        close.setContentDescription(text(KEY_CANCEL, "取消"));
        close.setOnClickListener(view -> {
            dismissedUnsafeSlot = unsafeSlot;
            hideUnsafeBanner();
        });
        header.addView(close, new LinearLayout.LayoutParams(dp(34), dp(34)));
        unsafeBanner.addView(header);

        TextView restore = Ui.boldText(activity,
                text(KEY_RETURN_PREVIOUS, "返回之前的位置"), Color.rgb(255, 140, 0), 13);
        restore.setGravity(Gravity.CENTER_VERTICAL);
        restore.setPadding(dp(2), dp(4), dp(2), dp(4));
        restore.setOnClickListener(view -> {
            if (unsafeSlot >= 0) restoreDecoration(unsafeSlot);
        });
        unsafeBanner.addView(restore);
        return unsafeBanner;
    }

    private View buildAdjustTrigger() {
        TextView trigger = Ui.boldText(activity, text(KEY_ADJUST, "调整"), Color.WHITE, 13);
        trigger.setGravity(Gravity.CENTER);
        trigger.setPadding(dp(16), dp(9), dp(16), dp(9));
        trigger.setBackground(Ui.rounded(Color.argb(120, 20, 24, 30), dp(18)));
        trigger.setOnClickListener(view -> openAdjustPanel());
        return trigger;
    }

    private FrameLayout.LayoutParams adjustTriggerParams() {
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.END);
        params.setMargins(0, 0, dp(22), dp(18));
        return params;
    }

    private void buildAdjustPanel(FrameLayout content) {
        adjustPanel = new LinearLayout(activity);
        adjustPanel.setOrientation(LinearLayout.VERTICAL);
        adjustPanel.setBackground(Ui.rounded(Ui.SURFACE, dp(20), Ui.BORDER, dp(1)));
        adjustPanel.setElevation(dp(10));
        adjustPanel.setVisibility(View.GONE);

        LinearLayout header = new LinearLayout(activity);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(18), dp(10), dp(10), dp(6));
        TextView title = Ui.boldText(activity, text(KEY_ADJUST, "调整"), Ui.TEXT, 18);
        header.addView(title, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        Button done = quietButton(text(KEY_DONE, "完成"));
        done.setOnClickListener(view -> hideAdjustPanel());
        header.addView(done, new LinearLayout.LayoutParams(dp(86), dp(38)));
        adjustPanel.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        adjustScroll = new ScrollView(activity);
        adjustScroll.setFillViewport(false);
        LinearLayout form = new LinearLayout(activity);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(16), 0, dp(16), dp(28));
        adjustScroll.addView(form);
        adjustPanel.addView(adjustScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        buildAspectSection(form);
        buildRichTextSection(form);
        buildPlatformSection(form);
        buildBackgroundSection(form);
        buildSurfaceSection(form);
        buildDisplaySection(form);
        buildDecorationSection(form);

        int screenHeight = activity.getResources().getDisplayMetrics().heightPixels;
        final int desiredHeight = Math.min(dp(560), Math.round(screenHeight * 0.62f));
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, desiredHeight, Gravity.BOTTOM);
        params.setMargins(dp(8), 0, dp(8), dp(8));
        content.addView(adjustPanel, params);

        // The panel must never outgrow the content area: recalculate its height from the
        // measured content height on every layout pass (keyboard resize, multi-window,
        // foldables), so it always stays above the bottom save bar instead of covering it
        // or getting its header clipped on short viewports.
        content.getViewTreeObserver().addOnGlobalLayoutListener(() -> {
            if (closed || adjustPanel == null) return;
            int available = Math.max(dp(120), content.getHeight() - dp(16));
            int height = Math.min(desiredHeight, available);
            ViewGroup.LayoutParams layout = adjustPanel.getLayoutParams();
            if (layout != null && layout.height != height) {
                layout.height = height;
                adjustPanel.setLayoutParams(layout);
            }
        });
    }

    private void openAdjustPanel() {
        openAdjustPanel(null, null);
    }

    private void openAdjustPanel(View section, View focus) {
        if (adjustPanel == null) return;
        adjustPanel.setVisibility(View.VISIBLE);
        adjustPanel.setAlpha(0f);
        adjustPanel.animate().alpha(1f).setDuration(150).start();
        if (section != null && adjustScroll != null) {
            adjustScroll.post(() -> adjustScroll.smoothScrollTo(0, Math.max(0, section.getTop())));
        }
        if (focus != null) {
            mainHandler.postDelayed(() -> {
                if (closed || adjustPanel == null || adjustPanel.getVisibility() != View.VISIBLE) return;
                focus.requestFocus();
                showKeyboard(focus);
            }, KEYBOARD_DELAY_MS);
        }
    }

    private void openPlatformPicker() {
        openAdjustPanel(platformSectionView, null);
        mainHandler.postDelayed(() -> {
            if (closed || platformSpinner == null || !platformSpinner.isEnabled()) return;
            platformSpinner.performClick();
        }, KEYBOARD_DELAY_MS);
    }

    private void hideAdjustPanel() {
        if (adjustPanel == null) return;
        hideKeyboard();
        adjustPanel.setVisibility(View.GONE);
    }

    private void showKeyboard(View view) {
        if (view == null) return;
        InputMethodManager input = (InputMethodManager) activity.getSystemService(Context.INPUT_METHOD_SERVICE);
        if (input != null) input.showSoftInput(view, InputMethodManager.SHOW_IMPLICIT);
    }

    private void hideKeyboard() {
        View focus = activity.getCurrentFocus();
        InputMethodManager input = (InputMethodManager) activity.getSystemService(Context.INPUT_METHOD_SERVICE);
        if (input != null && focus != null) {
            input.hideSoftInputFromWindow(focus.getWindowToken(), 0);
        }
    }

    private void showUnsafeBanner(int slot) {
        if (unsafeBanner == null || dismissedUnsafeSlot == slot) return;
        unsafeSlot = slot;
        unsafeBannerText.setText(text(KEY_DECORATION_UNSAFE,
                "您的QQ人摆放位置可能会导致部分内容不可读，建议您手动确认或者返回之前的位置"));
        unsafeBanner.setVisibility(View.VISIBLE);
        unsafeBanner.bringToFront();
    }

    private void hideUnsafeBanner() {
        unsafeSlot = -1;
        if (unsafeBanner != null) unsafeBanner.setVisibility(View.GONE);
    }

    private View buildTopBar() {
        LinearLayout topBar = new LinearLayout(activity);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setPadding(dp(18), statusTop() + dp(10), dp(18), dp(8));

        Button close = iconButton("×");
        close.setTextSize(22);
        close.setContentDescription(text(KEY_CANCEL, "取消"));
        close.setOnClickListener(view -> dismiss());
        topBar.addView(close, new LinearLayout.LayoutParams(dp(44), dp(44)));

        TextView title = Ui.boldText(activity,
                text(KEY_TITLE, "扩列图生成器"), Ui.TEXT, 22);
        title.setGravity(Gravity.CENTER_VERTICAL);
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        title.setPadding(dp(14), 0, 0, 0);
        topBar.addView(title, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        return topBar;
    }

    private View buildBottomBar() {
        LinearLayout bottom = new LinearLayout(activity);
        bottom.setOrientation(LinearLayout.VERTICAL);
        bottom.setPadding(dp(18), dp(8), dp(18), navigationBottom() + dp(10));
        bottom.setBackgroundColor(Ui.BG);

        saveHint = Ui.text(activity,
                text(KEY_SAVE_DISABLED, "请先添加一个可用的二维码平台"), Ui.MUTED, 12);
        saveHint.setGravity(Gravity.CENTER);
        saveHint.setPadding(0, 0, 0, dp(6));
        bottom.addView(saveHint, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        saveButton = filledButton(text(KEY_SAVE, "保存"));
        saveButton.setOnClickListener(view -> requestSave());
        bottom.addView(saveButton, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(52)));
        return bottom;
    }

    /**
     * Save-time occlusion gate: any visible sticker whose rotated bounds cover more than
     * 5% of a safety zone blocks the save until the user restores or confirms it.
     */
    private void requestSave() {
        MeQrItem item = selectedItem();
        if (item == null || item.qrContent == null || item.qrContent.trim().isEmpty()) return;
        int blocking = blockingDecorationSlot();
        if (blocking >= 0) {
            showOcclusionDialog(blocking);
            return;
        }
        if (listener != null) listener.onSave();
    }

    private void showOcclusionDialog(final int slot) {
        AlertDialog.Builder builder = new AlertDialog.Builder(activity)
                .setTitle(text(KEY_BLOCK_TITLE, "你的QQ人摆放位置可能会导致内容被遮挡哦"))
                .setPositiveButton(text(KEY_BLOCK_RESTORE, "还是返回之前的位置吧"),
                        (dialog, which) -> restoreDecoration(slot))
                .setNegativeButton(text(KEY_BLOCK_KEEP, "我觉得没问题"),
                        (dialog, which) -> {
                            confirmedBlockSlots.add(slot);
                            if (listener != null) listener.onSave();
                        });
        AlertDialog dialog = builder.create();
        dialog.show();
    }

    private void buildRichTextSection(LinearLayout form) {
        nameSectionView = section(text("shareCardRichText", "文字样式"));
        form.addView(nameSectionView);
        LinearLayout namePanel = panel();
        namePanel.addView(panelLabel(text("shareCardName", "名字")));

        nameField = richField(profile.name, false);
        // 草稿可能比 profile 更新（进程在持久化窗口内被杀），因此无论 profile
        // 是否已有富文本都走同一套版本判断。
        RichText nameValue = state.loadRichText(profile.id, "name", profile.richName());
        profile.setRichName(nameValue);
        nameEditor = new RichTextEditor(activity, nameField, nameValue, true,
                (editor, value) -> onRichTextChanged(true, value));
        namePanel.addView(nameEditor.toolbar());
        namePanel.addView(nameField);
        form.addView(namePanel);

        bioSectionView = section(text("shareCardBio", "签名 / 简介"));
        form.addView(bioSectionView);
        LinearLayout bioPanel = panel();
        bioField = richField(profile.subtitle, true);
        RichText bioValue = state.loadRichText(profile.id, "subtitle", profile.richSubtitle());
        profile.setRichSubtitle(bioValue);
        subtitleEditor = new RichTextEditor(activity, bioField, bioValue, false,
                (editor, value) -> onRichTextChanged(false, value));
        bioPanel.addView(subtitleEditor.toolbar());
        bioPanel.addView(bioField);
        form.addView(bioPanel);
    }

    private EditText richField(String value, boolean multiline) {
        RichEditText edit = new RichEditText(activity);
        edit.setText(value == null ? "" : value);
        edit.setTextSize(18);
        edit.setTextColor(Ui.TEXT);
        edit.setHintTextColor(Color.rgb(118, 118, 124));
        edit.setBackgroundColor(Color.TRANSPARENT);
        edit.setPadding(dp(14), dp(8), dp(14), dp(8));
        edit.setSingleLine(!multiline);
        edit.setMinLines(multiline ? 2 : 1);
        edit.setGravity(multiline ? Gravity.TOP : Gravity.CENTER_VERTICAL);
        edit.setInputType(multiline
                ? android.text.InputType.TYPE_CLASS_TEXT
                        | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
                : android.text.InputType.TYPE_CLASS_TEXT);
        edit.setSelectAllOnFocus(false);
        return edit;
    }

    private void onRichTextChanged(boolean name, RichText value) {
        if (name) profile.setRichName(value);
        else profile.setRichSubtitle(value);
        // 草稿写入与整卡持久化都做批处理，避免每个按键都 JSON 序列化 + 落盘。
        if (name) draftNameDirty = true;
        else draftSubtitleDirty = true;
        scheduleRichDraftSave();
        schedulePreview();
        scheduleProfilePersist();
    }

    private void scheduleRichDraftSave() {
        if (closed || pendingRichDraft != null) return;
        pendingRichDraft = () -> {
            pendingRichDraft = null;
            flushRichDrafts();
        };
        mainHandler.postDelayed(pendingRichDraft, RICH_DRAFT_DELAY_MS);
    }

    private void flushRichDrafts() {
        if (pendingRichDraft != null) {
            mainHandler.removeCallbacks(pendingRichDraft);
            pendingRichDraft = null;
        }
        if (draftNameDirty) {
            state.saveRichText(profile.id, "name", profile.richName());
            draftNameDirty = false;
        }
        if (draftSubtitleDirty) {
            state.saveRichText(profile.id, "subtitle", profile.richSubtitle());
            draftSubtitleDirty = false;
        }
    }

    private void scheduleProfilePersist() {
        if (closed) return;
        if (pendingProfilePersist != null) mainHandler.removeCallbacks(pendingProfilePersist);
        pendingProfilePersist = this::persistProfileNow;
        mainHandler.postDelayed(pendingProfilePersist, PROFILE_PERSIST_DELAY_MS);
    }

    private void persistProfileNow() {
        pendingProfilePersist = null;
        boolean saved = listener != null && listener.onProfileChanged(this);
        if (saved) {
            // profile 已落盘，草稿不再需要；同时取消可能仍在排队的草稿写入，
            // 避免清除后又被旧回调写回来（H-08）。
            if (pendingRichDraft != null) {
                mainHandler.removeCallbacks(pendingRichDraft);
                pendingRichDraft = null;
            }
            draftNameDirty = false;
            draftSubtitleDirty = false;
            state.clearRichText(profile.id);
        } else {
            // 持久化失败时至少把编辑保留在草稿里。
            flushRichDrafts();
        }
    }

    private void flushProfilePersist() {
        if (pendingProfilePersist != null) {
            mainHandler.removeCallbacks(pendingProfilePersist);
            pendingProfilePersist = null;
            persistProfileNow();
        } else {
            flushRichDrafts();
        }
    }

    private void buildAspectSection(LinearLayout form) {
        form.addView(section(text(KEY_ASPECT, "画幅")));
        LinearLayout panel = panel();
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(4), 0, dp(4));

        ShareCardState.AspectRatio[] values = ShareCardState.AspectRatio.values();
        aspectButtons = new TextView[values.length];
        for (int index = 0; index < values.length; index++) {
            final int target = index;
            TextView button = segmentButton(ASPECT_LABELS[index], 13);
            button.setOnClickListener(view -> selectAspect(target));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            params.setMargins(dp(2), 0, dp(2), 0);
            row.addView(button, params);
            aspectButtons[index] = button;
        }
        panel.addView(row);
        form.addView(panel);
        updateAspectButtons();
    }

    private void buildPlatformSection(LinearLayout form) {
        platformSectionView = section(text(KEY_QR_PLATFORM, "二维码平台"));
        form.addView(platformSectionView);
        LinearLayout panel = panel();

        TextView label = panelLabel(text(KEY_PLATFORM, "平台"));
        panel.addView(label);

        platformSpinner = new Spinner(activity);
        platformSpinner.setBackground(Ui.rounded(Ui.SURFACE_2, dp(12), Ui.BORDER, dp(1)));
        platformSpinner.setPadding(dp(12), 0, dp(8), 0);
        platformSpinner.setMinimumHeight(dp(48));
        platformSpinner.setPopupBackgroundDrawable(Ui.rounded(
                Ui.SURFACE_2, dp(12), Ui.BORDER, dp(1)));
        platformSpinner.setAdapter(buildPlatformAdapter());
        platformSpinner.setEnabled(!profile.qrItems.isEmpty());
        if (!profile.qrItems.isEmpty()) {
            spinnerListenerMuted = true;
            platformSpinner.setSelection(Math.max(0, Math.min(selectedIndex,
                    profile.qrItems.size() - 1)), false);
            spinnerListenerMuted = false;
        }
        platformSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onNothingSelected(AdapterView<?> parent) {
            }

            @Override public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (spinnerListenerMuted || position < 0 || position >= profile.qrItems.size()) return;
                if (position == selectedIndex) return;
                selectedIndex = position;
                MeQrItem item = selectedItem();
                if (item != null) {
                    uiPreferences.edit().putString(uiKey("selected_item"), item.id).apply();
                }
                updateServiceState();
                schedulePreview();
            }
        });
        panel.addView(platformSpinner, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(48)));

        if (profile.qrItems.isEmpty()) {
            TextView empty = Ui.text(activity,
                    text(KEY_NO_PLATFORM, "还没有可用的二维码平台，请先在卡片编辑器中添加。"),
                    Ui.DIM, 12);
            empty.setPadding(dp(12), dp(8), dp(12), dp(4));
            panel.addView(empty);
        }

        panel.addView(separator());
        panel.addView(toggleRow(text(KEY_SHOW_PLATFORM, "显示平台名"), showPlatformName,
                checked -> {
                    showPlatformName = checked;
                    uiPreferences.edit().putBoolean(uiKey("show_platform_name"), checked).apply();
                    schedulePreview();
                }));
        form.addView(panel);
    }

    private void buildBackgroundSection(LinearLayout form) {
        backgroundSectionView = section(text(KEY_BACKGROUND, "背景"));
        form.addView(backgroundSectionView);
        LinearLayout panel = panel();
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(4), 0, dp(4));

        String[] labels = {
                text(KEY_BG_GRADIENT, "渐变"),
                text(KEY_BG_CARD, "卡片背景"),
                text(KEY_BG_CUSTOM, "自定义图")
        };
        ShareCardRenderer.Background[] values = {
                ShareCardRenderer.Background.GRADIENT,
                ShareCardRenderer.Background.CARD_IMAGE,
                ShareCardRenderer.Background.CUSTOM_IMAGE
        };
        backgroundButtons = new TextView[values.length];
        for (int index = 0; index < values.length; index++) {
            final int target = index;
            TextView button = segmentButton(labels[index], 12);
            button.setOnClickListener(view -> selectBackground(values[target]));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            params.setMargins(dp(2), 0, dp(2), 0);
            row.addView(button, params);
            backgroundButtons[index] = button;
        }
        panel.addView(row);

        customBackgroundActions = new LinearLayout(activity);
        ((LinearLayout) customBackgroundActions).setOrientation(LinearLayout.VERTICAL);
        customBackgroundHint = Ui.text(activity,
                text(KEY_CUSTOM_EMPTY, "尚未选择自定义图，点击下方按钮添加。"),
                Ui.DIM, 12);
        customBackgroundHint.setPadding(dp(12), dp(8), dp(12), dp(4));
        ((LinearLayout) customBackgroundActions).addView(customBackgroundHint);
        Button pickCustom = quietButton(text(KEY_PICK_CUSTOM, "选择自定义图"));
        pickCustom.setOnClickListener(view -> requestCustomBackground());
        LinearLayout.LayoutParams pickParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
        pickParams.setMargins(dp(8), dp(4), dp(8), dp(6));
        ((LinearLayout) customBackgroundActions).addView(pickCustom, pickParams);
        panel.addView(customBackgroundActions);
        form.addView(panel);

        updateBackgroundButtons();
        updateCustomBackgroundActions();
    }

    private void buildSurfaceSection(LinearLayout form) {
        form.addView(section(text(KEY_SURFACE, "卡面")));
        LinearLayout panel = panel();
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(4), 0, dp(4));

        String[] labels = {
                text(KEY_SURFACE_WHITE, "白色"),
                text(KEY_GLASS_SURFACE, "玻璃卡面")
        };
        surfaceButtons = new TextView[2];
        for (int index = 0; index < surfaceButtons.length; index++) {
            final int target = index;
            TextView button = segmentButton(labels[index], 13);
            button.setOnClickListener(view -> selectSurface(target));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            params.setMargins(dp(2), 0, dp(2), 0);
            row.addView(button, params);
            surfaceButtons[index] = button;
        }
        panel.addView(row);
        panel.addView(separator());

        LinearLayout opacityRow = new LinearLayout(activity);
        opacityRow.setOrientation(LinearLayout.VERTICAL);
        opacityRow.setPadding(dp(12), dp(2), dp(12), dp(2));
        LinearLayout opacityHeader = new LinearLayout(activity);
        opacityHeader.setOrientation(LinearLayout.HORIZONTAL);
        opacityHeader.setGravity(Gravity.CENTER_VERTICAL);
        TextView opacityLabel = Ui.text(activity, text(KEY_GLASS_OPACITY, "玻璃透明度"), Ui.TEXT, 15);
        opacityHeader.addView(opacityLabel, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        glassOpacityValue = Ui.boldText(activity, formatOpacity(glassOpacity), Ui.TEAL, 14);
        opacityHeader.addView(glassOpacityValue);
        opacityRow.addView(opacityHeader);

        glassOpacityBar = new SeekBar(activity);
        glassOpacityBar.setMax(70);
        glassOpacityBar.setProgress(opacityToProgress(glassOpacity));
        styleSeek(glassOpacityBar);
        glassOpacityBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (!fromUser) return;
                glassOpacity = progressToOpacity(progress);
                glassOpacityValue.setText(formatOpacity(glassOpacity));
                schedulePreviewThrottled();
            }

            @Override public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override public void onStopTrackingTouch(SeekBar seekBar) {
                glassOpacity = progressToOpacity(seekBar.getProgress());
                state.saveGlassOpacity(glassOpacity);
                schedulePreview();
            }
        });
        opacityRow.addView(glassOpacityBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        glassOpacityRow = opacityRow;
        panel.addView(glassOpacityRow);
        form.addView(panel);

        updateSurfaceButtons();
        updateGlassOpacityEnabled();
    }

    private void buildDisplaySection(LinearLayout form) {
        displaySectionView = section(text(KEY_DISPLAY, "显示"));
        form.addView(displaySectionView);
        LinearLayout panel = panel();
        panel.addView(toggleRow(text(KEY_SHOW_TAGS, "显示 Tag"), showTags, checked -> {
            showTags = checked;
            uiPreferences.edit().putBoolean(uiKey("show_tags"), checked).apply();
            schedulePreview();
        }));
        form.addView(panel);
    }

    private void buildDecorationSection(LinearLayout form) {
        form.addView(section(text(KEY_DECORATIONS, "QQ人装饰")));
        LinearLayout panel = panel();
        decorationsHiddenHint = Ui.text(activity,
                text("shareCardDecorationsAllHidden",
                        "QQ 人已全部隐藏：打开下方「显示」开关即可出现在扩列图中。"),
                Color.rgb(255, 140, 60), 13);
        decorationsHiddenHint.setPadding(dp(12), dp(8), dp(12), dp(4));
        panel.addView(decorationsHiddenHint);
        for (int index = 0; index < decorations.size(); index++) {
            if (index > 0) panel.addView(separator());
            panel.addView(buildDecorationRow(decorations.get(index)));
        }
        form.addView(panel);
        updateDecorationsHiddenHint();
    }

    // All slots hidden is a persisted state, and the home card still shows the
    // stickers, so without a visible hint it looks exactly like a lost-data bug.
    private void updateDecorationsHiddenHint() {
        if (decorationsHiddenHint == null) return;
        int orientation = isLandscapeAspect() ? 1 : 0;
        boolean any = false;
        boolean anyVisible = false;
        for (ShareCardState.DecorationLayout layout : decorations) {
            CardDecoration source = profile.decoration(layout.getSlot());
            boolean hasImage = layout.getImagePath() != null
                    && !layout.getImagePath().trim().isEmpty() || source != null;
            if (!hasImage) continue;
            any = true;
            int slot = layout.getSlot();
            boolean visible = slot >= 0 && slot < decorationVisible[orientation].length
                    && decorationVisible[orientation][slot];
            if (visible) anyVisible = true;
        }
        decorationsHiddenHint.setVisibility(any && !anyVisible ? View.VISIBLE : View.GONE);
    }

    private View buildDecorationRow(ShareCardState.DecorationLayout layout) {
        LinearLayout block = new LinearLayout(activity);
        block.setOrientation(LinearLayout.VERTICAL);
        block.setPadding(dp(2), dp(4), dp(2), dp(4));

        LinearLayout header = new LinearLayout(activity);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(10), 0, dp(8), 0);

        String slotLabel = String.format(Locale.getDefault(),
                text(KEY_DECORATION_SLOT, "QQ人 %d"), layout.getSlot() + 1);
        TextView title = Ui.boldText(activity, slotLabel, Ui.TEXT, 15);
        header.addView(title, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        block.addView(header);

        // 横竖版独立开关：同一张贴纸可以在竖版隐藏、横版保留（反之亦然）。
        LinearLayout visibilityRow = new LinearLayout(activity);
        visibilityRow.setOrientation(LinearLayout.HORIZONTAL);
        visibilityRow.setGravity(Gravity.CENTER_VERTICAL);
        visibilityRow.setPadding(dp(12), 0, dp(8), 0);

        CheckBox portraitVisible = new CheckBox(activity);
        portraitVisible.setText(text("shareCardDecorationPortrait", "竖版显示"));
        portraitVisible.setTextSize(13);
        portraitVisible.setTextColor(Ui.TEXT);
        portraitVisible.setContentDescription(text("shareCardDecorationPortrait", "竖版显示"));
        portraitVisible.setChecked(decorationVisible[0][layout.getSlot()]);
        styleCheckBox(portraitVisible);
        visibilityRow.addView(portraitVisible, new LinearLayout.LayoutParams(
                0, dp(38), 1));

        CheckBox landscapeVisible = new CheckBox(activity);
        landscapeVisible.setText(text("shareCardDecorationLandscape", "横版显示"));
        landscapeVisible.setTextSize(13);
        landscapeVisible.setTextColor(Ui.TEXT);
        landscapeVisible.setContentDescription(text("shareCardDecorationLandscape", "横版显示"));
        landscapeVisible.setChecked(decorationVisible[1][layout.getSlot()]);
        styleCheckBox(landscapeVisible);
        visibilityRow.addView(landscapeVisible, new LinearLayout.LayoutParams(
                0, dp(38), 1));
        block.addView(visibilityRow);

        DecorationControls controls = new DecorationControls();
        controls.layout = layout;
        controls.portraitVisible = portraitVisible;
        controls.landscapeVisible = landscapeVisible;

        controls.scale = sliderRow(block,
                text(KEY_DECORATION_SIZE, "大小"),
                220,
                Math.round((layout.getScale() - ShareCardState.DecorationLayout.MIN_SCALE) * 100f),
                formatScale(layout.getScale()),
                new SeekBar.OnSeekBarChangeListener() {
                    @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                        if (!fromUser) return;
                        float value = ShareCardState.DecorationLayout.MIN_SCALE + progress / 100f;
                        layout.setScale(value);
                        controls.scaleValue.setText(formatScale(layout.getScale()));
                        schedulePreviewThrottled();
                    }

                    @Override public void onStartTrackingTouch(SeekBar seekBar) {
                    }

                    @Override public void onStopTrackingTouch(SeekBar seekBar) {
                        persistDecorations();
                        schedulePreview();
                    }
                });
        controls.scaleValue = controls.scale.value;
        controls.rotation = sliderRow(block,
                text(KEY_DECORATION_ROTATION, "旋转角度"),
                360,
                Math.round(layout.getRotation() - ShareCardState.DecorationLayout.MIN_ROTATION),
                formatRotation(layout.getRotation()),
                new SeekBar.OnSeekBarChangeListener() {
                    @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                        if (!fromUser) return;
                        float value = ShareCardState.DecorationLayout.MIN_ROTATION + progress;
                        layout.setRotation(value);
                        controls.rotationValue.setText(formatRotation(layout.getRotation()));
                        schedulePreviewThrottled();
                    }

                    @Override public void onStartTrackingTouch(SeekBar seekBar) {
                    }

                    @Override public void onStopTrackingTouch(SeekBar seekBar) {
                        persistDecorations();
                        schedulePreview();
                    }
                });
        controls.rotationValue = controls.rotation.value;

        portraitVisible.setOnCheckedChangeListener((button, checked) -> {
            decorationVisible[0][layout.getSlot()] = checked;
            state.saveDecorationVisible(profile.id, false, layout.getSlot(), checked);
            applyVisibilityToLayouts();
            persistDecorations();
            updateDecorationsHiddenHint();
            schedulePreview();
        });
        landscapeVisible.setOnCheckedChangeListener((button, checked) -> {
            decorationVisible[1][layout.getSlot()] = checked;
            state.saveDecorationVisible(profile.id, true, layout.getSlot(), checked);
            applyVisibilityToLayouts();
            persistDecorations();
            updateDecorationsHiddenHint();
            schedulePreview();
        });

        decorationControls.add(controls);
        return block;
    }

    private SliderControl sliderRow(LinearLayout parent, String label, int max, int progress,
                                    String valueText, SeekBar.OnSeekBarChangeListener change) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(dp(12), dp(4), dp(12), dp(2));

        LinearLayout header = new LinearLayout(activity);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = Ui.text(activity, label, Ui.MUTED, 14);
        header.addView(title, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView value = Ui.boldText(activity, valueText, Ui.TEXT, 13);
        header.addView(value);
        row.addView(header);

        SeekBar bar = new SeekBar(activity);
        bar.setMax(max);
        bar.setProgress(Math.max(0, Math.min(max, progress)));
        styleSeek(bar);
        bar.setOnSeekBarChangeListener(change);
        row.addView(bar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        parent.addView(row);
        return new SliderControl(bar, value);
    }


    private ArrayAdapter<String> buildPlatformAdapter() {
        List<String> labels = new ArrayList<>();
        if (profile.qrItems.isEmpty()) {
            labels.add(text(KEY_NO_PLATFORM, "暂无可用平台"));
        } else {
            for (MeQrItem item : profile.qrItems) labels.add(platformDisplayName(item));
        }
        return new ArrayAdapter<String>(activity,
                android.R.layout.simple_spinner_item, labels) {
            @Override public View getView(int position, View convertView, ViewGroup parent) {
                TextView view = (TextView) super.getView(position, convertView, parent);
                view.setTextColor(Ui.TEXT);
                view.setTextSize(15);
                return view;
            }

            @Override public View getDropDownView(int position, View convertView, ViewGroup parent) {
                TextView view = (TextView) super.getDropDownView(position, convertView, parent);
                view.setTextColor(Ui.TEXT);
                view.setTextSize(15);
                view.setPadding(dp(16), dp(12), dp(16), dp(12));
                return view;
            }
        };
    }

    // ---------------------------------------------------------------------
    // Control actions
    // ---------------------------------------------------------------------

    private void selectAspect(int index) {
        ShareCardState.AspectRatio[] values = ShareCardState.AspectRatio.values();
        if (index < 0 || index >= values.length) return;
        ShareCardState.AspectRatio next = values[index];
        if (aspectRatio == next) return;
        aspectRatio = next;
        state.saveAspectRatio(aspectRatio);
        applyVisibilityToLayouts();
        previousLayouts.clear();
        legalDecorationSlots.clear();
        confirmedBlockSlots.clear();
        dismissedUnsafeSlot = -1;
        hideUnsafeBanner();
        previewZones = null;
        updateAspectButtons();
        updatePreviewFrameHeight();
        updateDecorationsHiddenHint();
        schedulePreview();
        if (listener != null) listener.onAspectChanged(this);
    }

    private void selectBackground(ShareCardRenderer.Background next) {
        if (backgroundMode == next) {
            if (next == ShareCardRenderer.Background.CUSTOM_IMAGE) {
                requestCustomBackground();
            }
            return;
        }
        backgroundMode = next;
        persistBackgroundMode();
        updateBackgroundButtons();
        updateCustomBackgroundActions();
        schedulePreview();
        if (next == ShareCardRenderer.Background.CUSTOM_IMAGE && customBackgroundPath.isEmpty()) {
            requestCustomBackground();
        }
    }

    private void requestCustomBackground() {
        if (listener != null) listener.onRequestCustomBackground(this);
    }

    private void selectSurface(int index) {
        ShareCardState.CardStyle next = index == 1
                ? ShareCardState.CardStyle.GLASS : ShareCardState.CardStyle.WHITE;
        if (cardStyle == next) return;
        cardStyle = next;
        state.saveCardStyle(cardStyle);
        updateSurfaceButtons();
        updateGlassOpacityEnabled();
        schedulePreview();
    }

    private void updateAspectButtons() {
        ShareCardState.AspectRatio[] values = ShareCardState.AspectRatio.values();
        for (int index = 0; index < aspectButtons.length; index++) {
            styleSegment(aspectButtons[index], aspectRatio == values[index]);
        }
    }

    private void updateBackgroundButtons() {
        if (backgroundButtons == null) return;
        ShareCardRenderer.Background[] values = {
                ShareCardRenderer.Background.GRADIENT,
                ShareCardRenderer.Background.CARD_IMAGE,
                ShareCardRenderer.Background.CUSTOM_IMAGE
        };
        for (int index = 0; index < backgroundButtons.length; index++) {
            styleSegment(backgroundButtons[index], backgroundMode == values[index]);
        }
    }

    private void updateCustomBackgroundActions() {
        if (customBackgroundActions == null) return;
        boolean custom = backgroundMode == ShareCardRenderer.Background.CUSTOM_IMAGE;
        customBackgroundActions.setVisibility(custom ? View.VISIBLE : View.GONE);
        if (custom && customBackgroundHint != null) {
            boolean empty = customBackgroundPath.isEmpty();
            customBackgroundHint.setText(empty
                    ? text(KEY_CUSTOM_EMPTY, "尚未选择自定义图，点击下方按钮添加。")
                    : new File(customBackgroundPath).getName());
            customBackgroundHint.setSingleLine(!empty);
            customBackgroundHint.setEllipsize(empty ? null
                    : android.text.TextUtils.TruncateAt.MIDDLE);
        }
    }

    private void updateSurfaceButtons() {
        if (surfaceButtons == null) return;
        styleSegment(surfaceButtons[0], cardStyle == ShareCardState.CardStyle.WHITE);
        styleSegment(surfaceButtons[1], cardStyle == ShareCardState.CardStyle.GLASS);
    }

    private void updateGlassOpacityEnabled() {
        if (glassOpacityRow == null || glassOpacityBar == null) return;
        boolean enabled = cardStyle == ShareCardState.CardStyle.GLASS;
        glassOpacityBar.setEnabled(enabled);
        glassOpacityRow.setAlpha(enabled ? 1f : 0.45f);
    }

    private void updateServiceState() {
        if (saveButton == null) return;
        MeQrItem item = selectedItem();
        boolean available = item != null && item.qrContent != null
                && !item.qrContent.trim().isEmpty();
        saveButton.setEnabled(available);
        saveButton.setAlpha(available ? 1f : 0.45f);
        saveHint.setVisibility(available ? View.GONE : View.VISIBLE);
        saveHint.setText(text(KEY_SAVE_DISABLED, "请先添加一个可用的二维码平台"));
        if (platformSpinner != null) platformSpinner.setEnabled(available);
    }

    private void updatePreviewFrameHeight() {
        // The preview fills the content area; ShareCardPreviewOverlay fits the selected
        // aspect ratio inside it at draw time, so no per-aspect height is needed.
    }

    // ---------------------------------------------------------------------
    // Preview rendering
    // ---------------------------------------------------------------------

    /**
     * Debounces edits by {@link #PREVIEW_DEBOUNCE_MS}. Generation increments on every
     * edit and every queued render is discarded, so a stale bitmap can never be posted
     * after a newer snapshot.
     */
    private void schedulePreview() {
        if (closed || dialog == null) return;
        cancelPendingPreview();
        final long generation = previewGeneration;
        pendingPreview = () -> {
            pendingPreview = null;
            if (generation != previewGeneration || !isActive()) return;
            renderPreview(generation);
        };
        mainHandler.postDelayed(pendingPreview, PREVIEW_DEBOUNCE_MS);
    }

    /**
     * 滑块拖动期间使用固定间隔节流：每次 progress 只登记一次，最多每
     * {@link #PREVIEW_THROTTLE_MS} 毫秒触发一次完整预览，松手后再走 debounce。
     */
    private void schedulePreviewThrottled() {
        if (closed || dialog == null) return;
        if (pendingThrottle != null) return;
        pendingThrottle = () -> {
            pendingThrottle = null;
            if (!isActive()) return;
            updatePreviewNow();
        };
        mainHandler.postDelayed(pendingThrottle, PREVIEW_THROTTLE_MS);
    }

    private void updatePreviewNow() {
        if (closed || dialog == null) return;
        cancelPendingPreview();
        renderPreview(previewGeneration);
    }

    private void cancelPendingPreview() {
        previewGeneration++;
        previewExecutor.getQueue().clear();
        if (pendingPreview != null) {
            mainHandler.removeCallbacks(pendingPreview);
            pendingPreview = null;
        }
        if (pendingThrottle != null) {
            mainHandler.removeCallbacks(pendingThrottle);
            pendingThrottle = null;
        }
    }

    private boolean isActive() {
        if (closed || dialog == null || !dialog.isShowing()) return false;
        if (activity.isFinishing()) return false;
        return Build.VERSION.SDK_INT < 17 || !activity.isDestroyed();
    }

    private void renderPreview(long generation) {
        final MeQrItem item = selectedItem();
        if (item == null) {
            mainHandler.post(() -> {
                if (generation != previewGeneration || !isActive()) return;
                clearPreview(text(KEY_NO_PLATFORM, "暂无可用的二维码平台"));
            });
            return;
        }

        final ShareCardRenderer.ShareCardConfig config;
        try {
            config = createExportConfig();
        } catch (RuntimeException error) {
            Log.e(TAG, "Could not build share-card preview config", error);
            return;
        }

        previewExecutor.execute(() -> {
            if (generation != previewGeneration) return;
            Bitmap rendered = null;
            Bitmap backgroundBitmap = null;
            RectF[] zones = new RectF[ShareCardRenderer.ZONE_COUNT];
            try {
                ShareCardRenderer.ShareCardConfig previewConfig = copyConfig(config);
                // Preview discipline: render at a reduced width instead of the export
                // resolution, and leave decorations (and, for image backgrounds, the
                // background itself) to the interactive overlay.
                previewConfig.outputScale = PREVIEW_WIDTH / (float) config.aspect.width;
                previewConfig.decorations.clear();
                if (previewConfig.background != ShareCardRenderer.Background.GRADIENT) {
                    String path = previewConfig.background == ShareCardRenderer.Background.CARD_IMAGE
                            ? profile.backgroundPath : previewConfig.customImagePath;
                    if (path != null && !path.trim().isEmpty()) {
                        backgroundBitmap = ShareCardRenderer.decode(path, Math.round(PREVIEW_WIDTH / (float) config.aspect.width * Math.max(config.aspect.width, config.aspect.height)));
                    }
                    previewConfig.omitBackground = backgroundBitmap != null;
                }
                rendered = ShareCardRenderer.render(profile, item, previewConfig, zones);
                if (generation != previewGeneration) return;
                final Bitmap result = rendered;
                final Bitmap overlayBackground = previewConfig.omitBackground ? backgroundBitmap : null;
                final RectF[] resultZones = zones;
                rendered = null;
                if (overlayBackground != null) backgroundBitmap = null; // delivered
                mainHandler.post(() -> deliverPreview(generation, result, overlayBackground, resultZones));
            } catch (OutOfMemoryError error) {
                Log.e(TAG, "Not enough memory for share-card preview", error);
                mainHandler.post(() -> deliverPreviewError(generation));
            } catch (RuntimeException error) {
                Log.e(TAG, "Could not render share-card preview", error);
                if (rendered != null) {
                    rendered.recycle();
                    rendered = null;
                }
                if (backgroundBitmap != null) { backgroundBitmap.recycle(); backgroundBitmap = null; }
                mainHandler.post(() -> deliverPreviewError(generation));
            } finally {
                if (rendered != null) rendered.recycle();
                if (backgroundBitmap != null) backgroundBitmap.recycle();
            }
        });
    }

    private void deliverPreview(long generation, Bitmap result, Bitmap overlayBackground,
                                RectF[] zones) {
        if (generation != previewGeneration || !isActive()) {
            result.recycle();
            if (overlayBackground != null) overlayBackground.recycle();
            return;
        }
        RectF[] normalized = normalizeZones(zones, result.getWidth(), result.getHeight());
        try {
            rebuildPreviewOverlay(result, overlayBackground, normalized);
            previewZones = normalized;
        } catch (RuntimeException | OutOfMemoryError error) {
            // 新层未安装时保留旧层及其 Bitmap。
            result.recycle();
            if (overlayBackground != null) overlayBackground.recycle();
            Log.e(TAG, "Could not replace share-card overlay", error);
            previewHint.setText(text(KEY_PREVIEW_FAILED, "预览生成失败，请简化内容后重试"));
            previewHint.setVisibility(View.VISIBLE);
            return;
        }
        Bitmap previous = previewBitmap;
        previewBitmap = result;
        preview.setImageBitmap(result);
        previewHint.setVisibility(View.GONE);
        if (previous != null && previous != result) previous.recycle();
    }

    private static RectF[] normalizeZones(RectF[] zones, int width, int height) {
        if (zones == null || width <= 0 || height <= 0) return null;
        RectF[] result = new RectF[ShareCardRenderer.ZONE_COUNT];
        for (int i = 0; i < result.length && i < zones.length; i++) {
            RectF zone = zones[i];
            if (zone == null || zone.isEmpty() || zone.width() <= 0 || zone.height() <= 0) continue;
            result[i] = new RectF(zone.left / width, zone.top / height,
                    zone.right / width, zone.bottom / height);
        }
        return result;
    }

    /** 释放 Overlay 与背景层；前景由调用方按自己的顺序回收。 */
    private void releasePreviewOverlay() {
        if (previewOverlay != null) {
            previewOverlay.release();
            if (previewFrame != null) previewFrame.removeView(previewOverlay);
            previewOverlay = null;
        }
        if (previewBackgroundBitmap != null) {
            previewBackgroundBitmap.recycle();
            previewBackgroundBitmap = null;
        }
    }

    /**
     * 双指缩放/旋转结束后同步右侧滑块，避免下一次拖动滑块把贴纸跳回旧值。
     * setProgress 触发的回调 fromUser=false，因此不会反向覆盖 layout。
     */
    private void updateDecorationControls(ShareCardState.DecorationLayout layout) {
        for (DecorationControls controls : decorationControls) {
            if (controls.layout == null || controls.layout.getSlot() != layout.getSlot()) continue;
            if (controls.scale != null) {
                int progress = Math.round((layout.getScale()
                        - ShareCardState.DecorationLayout.MIN_SCALE) * 100f);
                controls.scale.bar.setProgress(Math.max(0, Math.min(220, progress)));
                controls.scale.value.setText(formatScale(layout.getScale()));
            }
            if (controls.rotation != null) {
                int progress = Math.round(layout.getRotation()
                        - ShareCardState.DecorationLayout.MIN_ROTATION);
                controls.rotation.bar.setProgress(Math.max(0, Math.min(360, progress)));
                controls.rotation.value.setText(formatRotation(layout.getRotation()));
            }
            return;
        }
    }

    private void rebuildPreviewOverlay(Bitmap foreground, Bitmap background, RectF[] zones) {
        String[] labels = {
                text(KEY_ZONE_AVATAR, "头像"),
                text(KEY_ZONE_NAME, "名称"),
                text(KEY_ZONE_BIO, "简介"),
                text(KEY_ZONE_TAGS, "Tag"),
                text(KEY_ZONE_QR, "二维码")
        };
        ShareCardPreviewOverlay next = new ShareCardPreviewOverlay(activity,
                aspectRatio.getWidth(), aspectRatio.getHeight(),
                foreground, background, resolvedDecorationLayouts(),
                state.loadBackgroundTransform(profile.id), zones, labels,
                new ShareCardPreviewOverlay.Callbacks() {
                    @Override public void onDecorationGestureBegin(
                            ShareCardState.DecorationLayout layout, float visibleRatio) {
                        int slot = layout.getSlot();
                        previousLayouts.put(slot, copyLayout(layout));
                        confirmedBlockSlots.remove(slot);
                        dismissedUnsafeSlot = -1;
                        if (visibleRatio >= 0.3f) legalDecorationSlots.add(slot);
                        else legalDecorationSlots.remove(slot);
                    }

                    @Override public void onDecorationGestureEnd(
                            List<ShareCardState.DecorationLayout> layouts,
                            ShareCardState.DecorationLayout changed, float visibleRatio) {
                        for (ShareCardState.DecorationLayout updated : layouts) {
                            for (ShareCardState.DecorationLayout current : decorations) {
                                if (current.getSlot() != updated.getSlot()) continue;
                                current.setX(updated.getX());
                                current.setY(updated.getY());
                                current.setScale(updated.getScale());
                                current.setRotation(updated.getRotation());
                                updateDecorationControls(current);
                                break;
                            }
                        }
                        if (changed != null) {
                            int slot = changed.getSlot();
                            // 再次移动 = 重新需要确认。
                            confirmedBlockSlots.remove(slot);
                            if (visibleRatio >= 0.3f) {
                                legalDecorationSlots.add(slot);
                                dismissedUnsafeSlot = -1;
                                if (unsafeSlot == slot) hideUnsafeBanner();
                            } else if (dismissedUnsafeSlot != slot) {
                                showUnsafeBanner(slot);
                            }
                        }
                        persistDecorations();
                        schedulePreview();
                    }

                    @Override public void onDecorationVisibilityChanged(int slot,
                            ShareCardState.DecorationLayout layout, boolean unsafe) {
                        if (unsafe) showUnsafeBanner(slot);
                        else if (unsafeSlot == slot) hideUnsafeBanner();
                    }

                    @Override public void onDecorationReset(ShareCardState.DecorationLayout layout) {
                        for (ShareCardState.DecorationLayout current : decorations) {
                            if (current.getSlot() != layout.getSlot()) continue;
                            current.setX(layout.getX());
                            current.setY(layout.getY());
                            current.setScale(layout.getScale());
                            current.setRotation(layout.getRotation());
                            updateDecorationControls(current);
                            break;
                        }
                        confirmedBlockSlots.remove(layout.getSlot());
                        legalDecorationSlots.add(layout.getSlot());
                        dismissedUnsafeSlot = -1;
                        hideUnsafeBanner();
                        persistDecorations();
                        schedulePreview();
                    }

                    @Override public void onBackgroundGestureEnd(float scale, float offsetX, float offsetY) {
                        state.saveBackgroundTransform(profile.id,
                                new ShareCardState.BackgroundTransform(scale, offsetX, offsetY));
                        schedulePreview();
                    }

                    @Override public void onZoneTap(int zone) {
                        handleZoneTap(zone);
                    }

                    @Override public void onBackgroundTap() {
                        openAdjustPanel(backgroundSectionView, null);
                    }
                });
        next.setBackgroundColorHex(profile.backgroundColor);
        try {
            previewFrame.addView(next, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        } catch (RuntimeException | OutOfMemoryError error) {
            next.release();
            previewFrame.removeView(next);
            throw error;
        }
        releasePreviewOverlay();
        previewOverlay = next;
        previewBackgroundBitmap = background;
        if (unsafeBanner != null) unsafeBanner.bringToFront();
    }

    private void handleZoneTap(int zone) {
        switch (zone) {
            case ShareCardPreviewOverlay.ZONE_AVATAR:
                if (listener != null) listener.onRequestAvatar(this);
                break;
            case ShareCardPreviewOverlay.ZONE_NAME:
                openAdjustPanel(nameSectionView, nameField);
                break;
            case ShareCardPreviewOverlay.ZONE_BIO:
                openAdjustPanel(bioSectionView, bioField);
                break;
            case ShareCardPreviewOverlay.ZONE_TAGS:
                openAdjustPanel(displaySectionView, null);
                break;
            case ShareCardPreviewOverlay.ZONE_QR:
                openPlatformPicker();
                break;
            default:
                break;
        }
    }

    private static ShareCardState.DecorationLayout copyLayout(
            ShareCardState.DecorationLayout source) {
        return new ShareCardState.DecorationLayout(source.getSlot(), source.getImagePath(),
                source.getX(), source.getY(), source.getScale(), source.getRotation(),
                source.isHidden());
    }

    /** Host callback after the avatar picker/cropper persisted a share-card avatar. */
    void setAvatarOverridePath(String path) {
        avatarOverridePath = path == null ? "" : path.trim();
        schedulePreview();
    }

    /** 恢复贴纸到本次手势开始前的位置；没有合法上一位置时回到画布中心。 */
    private void restoreDecoration(int slot) {
        ShareCardState.DecorationLayout value = previousLayouts.get(slot);
        if (value == null || !legalDecorationSlots.contains(slot)) {
            String path = "";
            for (ShareCardState.DecorationLayout current : decorations) {
                if (current.getSlot() == slot) {
                    path = decorationPath(current);
                    break;
                }
            }
            value = new ShareCardState.DecorationLayout(slot, path, 0.5f, 0.5f, 1f, 0f, false);
        }
        for (ShareCardState.DecorationLayout current : decorations) {
            if (current.getSlot() != slot) continue;
            current.setX(value.getX());
            current.setY(value.getY());
            current.setScale(value.getScale());
            current.setRotation(value.getRotation());
            updateDecorationControls(current);
            break;
        }
        dismissedUnsafeSlot = -1;
        hideUnsafeBanner();
        persistDecorations();
        schedulePreview();
    }

    /** @return first visible, unconfirmed sticker that covers a safety zone, or -1. */
    private int blockingDecorationSlot() {
        RectF[] zones = previewZones;
        if (zones == null || aspectRatio == null) return -1;
        int width = aspectRatio.getWidth();
        int height = aspectRatio.getHeight();
        for (ShareCardState.DecorationLayout layout : decorations) {
            if (layout == null || layout.isHidden()
                    || confirmedBlockSlots.contains(layout.getSlot())) continue;
            String path = decorationPath(layout);
            if (path.isEmpty()) continue;
            int[] size = imageSize(path);
            if (size == null) continue;
            if (decorationBlocksZones(layout, size[0], size[1], zones, width, height)) {
                return layout.getSlot();
            }
        }
        return -1;
    }

    /**
     * 贴纸（旋转包围盒）与任一安全区相交面积超过贴纸面积的 5% 即视为遮挡。
     * Coordinates follow the iOS 1.9.0 implementation.
     */
    private static boolean decorationBlocksZones(ShareCardState.DecorationLayout layout,
                                                 int imageWidth, int imageHeight, RectF[] zones,
                                                 int canvasWidth, int canvasHeight) {
        float width = canvasWidth * 0.22f * layout.getScale();
        float height = width * imageHeight / Math.max(1, imageWidth);
        double angle = Math.toRadians(layout.getRotation());
        float boxW = (float) (Math.abs(Math.cos(angle)) * width + Math.abs(Math.sin(angle)) * height);
        float boxH = (float) (Math.abs(Math.sin(angle)) * width + Math.abs(Math.cos(angle)) * height);
        RectF sticker = new RectF(layout.getX() * canvasWidth - boxW / 2f,
                layout.getY() * canvasHeight - boxH / 2f,
                layout.getX() * canvasWidth + boxW / 2f,
                layout.getY() * canvasHeight + boxH / 2f);
        float stickerArea = width * height;
        if (stickerArea <= 0) return false;
        for (RectF zone : zones) {
            if (zone == null) continue;
            RectF scaled = new RectF(zone.left * canvasWidth, zone.top * canvasHeight,
                    zone.right * canvasWidth, zone.bottom * canvasHeight);
            RectF intersection = new RectF(sticker);
            if (intersection.intersect(scaled)
                    && intersection.width() * intersection.height() > stickerArea * 0.05f) {
                return true;
            }
        }
        return false;
    }

    private String decorationPath(ShareCardState.DecorationLayout layout) {
        String path = layout.getImagePath();
        if (path == null || path.trim().isEmpty()) {
            CardDecoration source = profile.decoration(layout.getSlot());
            path = source == null ? "" : source.imagePath;
        }
        return path == null ? "" : path.trim();
    }

    private static int[] imageSize(String path) {
        if (path == null || path.trim().isEmpty()) return null;
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(path, options);
        if (options.outWidth <= 0 || options.outHeight <= 0) return null;
        return new int[]{options.outWidth, options.outHeight};
    }

    // The overlay decodes decoration images itself, so slots need concrete paths:
    // fall back to the card editor's sticker for that slot and drop empty slots.
    private List<ShareCardState.DecorationLayout> resolvedDecorationLayouts() {
        List<ShareCardState.DecorationLayout> result = new ArrayList<>();
        int orientation = isLandscapeAspect() ? 1 : 0;
        for (ShareCardState.DecorationLayout layout : decorations) {
            String path = layout.getImagePath();
            if (path == null || path.trim().isEmpty()) {
                CardDecoration source = profile.decoration(layout.getSlot());
                path = source == null ? "" : source.imagePath;
            }
            if (path == null || path.trim().isEmpty()) continue;
            int slot = layout.getSlot();
            boolean hidden = slot >= 0 && slot < decorationVisible[orientation].length
                    && !decorationVisible[orientation][slot];
            if (path.equals(layout.getImagePath())) {
                layout.setHidden(hidden);
                result.add(layout);
            } else {
                result.add(new ShareCardState.DecorationLayout(slot, path,
                        layout.getX(), layout.getY(), layout.getScale(), layout.getRotation(),
                        hidden));
            }
        }
        return result;
    }

    private void deliverPreviewError(long generation) {
        if (generation != previewGeneration || !isActive()) return;
        clearPreview(text(KEY_PREVIEW_FAILED, "预览生成失败，请简化内容后重试"));
    }

    private void clearPreview(String message) {
        // 先让 Overlay 释放对前景的引用并从视图树移除，再回收前景/背景（H-02）。
        releasePreviewOverlay();
        if (preview != null) preview.setImageDrawable(null);
        if (previewBitmap != null) {
            previewBitmap.recycle();
            previewBitmap = null;
        }
        previewZones = null;
        previewHint.setText(message);
        previewHint.setVisibility(View.VISIBLE);
    }

    private static ShareCardRenderer.ShareCardConfig copyConfig(ShareCardRenderer.ShareCardConfig source) {
        ShareCardRenderer.ShareCardConfig copy = new ShareCardRenderer.ShareCardConfig();
        copy.aspect = source.aspect;
        copy.surface = source.surface;
        copy.glassOpacity = source.glassOpacity;
        copy.showTags = source.showTags;
        copy.showPlatformName = source.showPlatformName;
        copy.background = source.background;
        copy.customImagePath = source.customImagePath;
        copy.avatarPath = source.avatarPath;
        copy.platformName = source.platformName;
        copy.omitBackground = source.omitBackground;
        copy.outputScale = source.outputScale;
        copy.transform.scale = source.transform.scale;
        copy.transform.offsetX = source.transform.offsetX;
        copy.transform.offsetY = source.transform.offsetY;
        for (ShareCardRenderer.DecorationLayout layout : source.decorations) {
            ShareCardRenderer.DecorationLayout clone = new ShareCardRenderer.DecorationLayout(layout.slot);
            clone.imagePath = layout.imagePath;
            clone.x = layout.x;
            clone.y = layout.y;
            clone.scale = layout.scale;
            clone.rotation = layout.rotation;
            clone.hidden = layout.hidden;
            copy.decorations.add(clone);
        }
        return copy;
    }

    void dispose() {
        if (closed) return;
        closed = true;
        cancelPendingPreview();
        previewExecutor.shutdownNow();
        releasePreviewOverlay();
        if (preview != null) preview.setImageDrawable(null);
        if (previewBitmap != null) {
            previewBitmap.recycle();
            previewBitmap = null;
        }
        flushProfilePersist();
        mainHandler.removeCallbacksAndMessages(null);
        if (listener != null) listener.onDismiss();
    }

    // ---------------------------------------------------------------------
    // Small view/format helpers
    // ---------------------------------------------------------------------

    private String text(String key, String fallback) {
        String value = i18n.t(key);
        return value == null || value.equals(key) ? fallback : value;
    }

    private String platformDisplayName(MeQrItem item) {
        if (item == null) return text(KEY_NO_PLATFORM, "暂无平台");
        String platform = item.platform == null ? "" : item.platform.trim();
        if (platform.isEmpty()) return text("custom", "自定义");
        try {
            String name = item.platformDisplayName(i18n);
            if (name != null && !name.trim().isEmpty()) return name;
        } catch (RuntimeException ignored) {
            // Fall through to the raw id; a malformed stored id must not crash the editor.
        }
        return platform;
    }

    private void styleSegment(TextView button, boolean selected) {
        if (button == null) return;
        button.setTextColor(selected ? Color.BLACK : Ui.MUTED);
        button.setBackground(Ui.rounded(selected ? Ui.TEAL : Ui.SURFACE_2, dp(10)));
    }

    private TextView segmentButton(String label, float size) {
        TextView button = new TextView(activity);
        button.setText(label);
        button.setTextSize(size);
        button.setTypeface(Typeface.DEFAULT_BOLD);
        button.setGravity(Gravity.CENTER);
        button.setPadding(dp(2), dp(10), dp(2), dp(10));
        button.setClickable(true);
        button.setFocusable(true);
        return button;
    }

    private View toggleRow(String label, boolean checked, Consumer<Boolean> onChange) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(6), dp(8), dp(6));

        TextView title = Ui.text(activity, label, Ui.TEXT, 16);
        title.setPadding(dp(2), 0, dp(8), 0);
        row.addView(title, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

        Switch toggle = new Switch(activity);
        toggle.setContentDescription(label);
        toggle.setChecked(checked);
        styleSwitch(toggle);
        toggle.setOnCheckedChangeListener((button, value) -> onChange.accept(value));
        row.addView(toggle, new LinearLayout.LayoutParams(dp(72), dp(42)));
        return row;
    }

    private void styleSwitch(Switch toggle) {
        if (Build.VERSION.SDK_INT < 21) return;
        int[][] states = new int[][]{
                new int[]{android.R.attr.state_checked},
                new int[]{}
        };
        toggle.setThumbTintList(new ColorStateList(states, new int[]{Ui.TEAL, Ui.DIM}));
        toggle.setTrackTintList(new ColorStateList(states, new int[]{
                Color.argb(120, 57, 197, 187), Ui.BORDER}));
    }

    private void styleCheckBox(CheckBox checkBox) {
        if (Build.VERSION.SDK_INT < 21) return;
        int[][] states = new int[][]{
                new int[]{android.R.attr.state_checked},
                new int[]{}
        };
        checkBox.setButtonTintList(new ColorStateList(states, new int[]{Ui.TEAL, Ui.DIM}));
    }

    private void styleSeek(SeekBar seekBar) {
        if (Build.VERSION.SDK_INT >= 21) {
            seekBar.setProgressTintList(ColorStateList.valueOf(Ui.TEAL));
            seekBar.setThumbTintList(ColorStateList.valueOf(Color.WHITE));
            seekBar.setProgressBackgroundTintList(ColorStateList.valueOf(Ui.BORDER));
        }
        seekBar.setPadding(dp(10), 0, dp(10), dp(8));
    }

    private TextView section(String label) {
        TextView view = Ui.boldText(activity, label, Ui.MUTED, 16);
        view.setPadding(dp(2), dp(22), 0, dp(8));
        return view;
    }

    private TextView panelLabel(String label) {
        TextView view = Ui.text(activity, label, Ui.TEXT, 15);
        view.setPadding(dp(12), dp(8), dp(12), dp(4));
        return view;
    }

    private LinearLayout panel() {
        LinearLayout panel = new LinearLayout(activity);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(8), dp(6), dp(8), dp(6));
        panel.setBackground(Ui.rounded(Ui.SURFACE_2, dp(16), Ui.BORDER, dp(1)));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, 0, 0, dp(8));
        panel.setLayoutParams(params);
        return panel;
    }

    private View separator() {
        View view = new View(activity);
        view.setBackgroundColor(Ui.BORDER);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(1)));
        params.setMargins(dp(14), dp(4), dp(14), dp(4));
        view.setLayoutParams(params);
        return view;
    }

    private Button iconButton(String label) {
        Button button = new UiIcons.IconButton(activity);
        normalizeButton(button);
        button.setText(label);
        button.setAllCaps(false);
        button.setTextColor(Ui.TEXT);
        button.setTextSize(20);
        button.setGravity(Gravity.CENTER);
        button.setBackground(Ui.rounded(Ui.SURFACE, dp(12), Ui.BORDER, dp(1)));
        return button;
    }

    private Button filledButton(String label) {
        Button button = new Button(activity);
        normalizeButton(button);
        button.setText(label);
        button.setAllCaps(false);
        button.setTextColor(Color.WHITE);
        button.setTextSize(15);
        button.setTypeface(Typeface.DEFAULT_BOLD);
        button.setGravity(Gravity.CENTER);
        button.setBackground(Ui.tealButton(dp(12)));
        return button;
    }

    private Button quietButton(String label) {
        Button button = new Button(activity);
        normalizeButton(button);
        button.setText(label);
        button.setAllCaps(false);
        button.setTextColor(Ui.TEXT);
        button.setTextSize(14);
        button.setGravity(Gravity.CENTER);
        button.setBackground(Ui.rounded(Ui.SURFACE, dp(12), Ui.BORDER, dp(1)));
        return button;
    }

    private void normalizeButton(Button button) {
        button.setAllCaps(false);
        button.setMinWidth(0);
        button.setMinHeight(0);
        button.setMinimumWidth(0);
        button.setMinimumHeight(0);
        button.setIncludeFontPadding(false);
        button.setPadding(dp(10), 0, dp(10), 0);
        if (Build.VERSION.SDK_INT >= 21) button.setStateListAnimator(null);
    }

    private int dp(int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }

    private int statusTop() {
        int id = activity.getResources().getIdentifier("status_bar_height", "dimen", "android");
        return id > 0 ? activity.getResources().getDimensionPixelSize(id) : dp(24);
    }

    private int navigationBottom() {
        int id = activity.getResources().getIdentifier("navigation_bar_height", "dimen", "android");
        return id > 0 ? activity.getResources().getDimensionPixelSize(id) : 0;
    }

    private int systemBarFlags() {
        boolean dark = "dark".equals(activity.getSharedPreferences(
                "settings", Context.MODE_PRIVATE).getString("theme", "light"));
        if (dark || Build.VERSION.SDK_INT < 23) return 0;
        return View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
    }

    private static ShareCardRenderer.Aspect toRenderAspect(ShareCardState.AspectRatio ratio) {
        switch (ratio) {
            case LANDSCAPE_43:
                return ShareCardRenderer.Aspect.LANDSCAPE_43;
            case SQUARE:
                return ShareCardRenderer.Aspect.SQUARE;
            case PORTRAIT_916:
                return ShareCardRenderer.Aspect.PORTRAIT_916;
            case LANDSCAPE_169:
                return ShareCardRenderer.Aspect.LANDSCAPE_169;
            case PORTRAIT_34:
            default:
                return ShareCardRenderer.Aspect.PORTRAIT_34;
        }
    }

    private static ShareCardRenderer.BackgroundTransform toRenderTransform(
            ShareCardState.BackgroundTransform source) {
        ShareCardRenderer.BackgroundTransform transform = new ShareCardRenderer.BackgroundTransform();
        if (source != null) {
            transform.scale = source.getScale();
            transform.offsetX = source.getOffsetX();
            transform.offsetY = source.getOffsetY();
        }
        return transform;
    }

    private static ShareCardRenderer.DecorationLayout toRenderDecoration(
            ShareCardState.DecorationLayout source) {
        ShareCardRenderer.DecorationLayout layout = new ShareCardRenderer.DecorationLayout(source.getSlot());
        layout.imagePath = source.getImagePath();
        layout.x = source.getX();
        layout.y = source.getY();
        layout.scale = source.getScale();
        layout.rotation = source.getRotation();
        layout.hidden = source.isHidden();
        return layout;
    }

    private static int opacityToProgress(float opacity) {
        return Math.max(0, Math.min(70, Math.round((opacity - ShareCardState.MIN_GLASS_OPACITY) * 100f)));
    }

    private static float progressToOpacity(int progress) {
        return ShareCardState.MIN_GLASS_OPACITY + Math.max(0, Math.min(70, progress)) / 100f;
    }

    private static String formatOpacity(float opacity) {
        return Math.round(opacity * 100f) + "%";
    }

    private static String formatScale(float scale) {
        return String.format(Locale.getDefault(), "%.2f×", scale);
    }

    private static String formatRotation(float rotation) {
        return Math.round(rotation) + "°";
    }

    private static final class SliderControl {
        final SeekBar bar;
        final TextView value;

        SliderControl(SeekBar bar, TextView value) {
            this.bar = bar;
            this.value = value;
        }
    }

    private static final class DecorationControls {
        ShareCardState.DecorationLayout layout;
        CheckBox portraitVisible;
        CheckBox landscapeVisible;
        SliderControl scale;
        SliderControl rotation;
        TextView scaleValue;
        TextView rotationValue;
    }
}

/*
 * New I18n keys required by ShareCardGeneratorScreen (all have Simplified Chinese
 * fallbacks in this file until I18n is updated):
 *
 *   shareCardGeneratorTitle         扩列图生成器
 *   shareCardAspect                 画幅
 *   shareCardRichText               文字样式
 *   shareCardName                   名字
 *   shareCardBio                    签名 / 简介
 *   shareCardQrPlatform             二维码平台
 *   shareCardShowPlatformName       显示平台名
 *   shareCardBackground             背景
 *   shareCardBackgroundGradient     渐变
 *   shareCardBackgroundCard         卡片背景
 *   shareCardBackgroundCustom       自定义图
 *   shareCardPickCustomBackground   选择自定义图
 *   shareCardCustomBackgroundEmpty  尚未选择自定义图，点击下方按钮添加。
 *   shareCardSurface                卡面
 *   shareCardSurfaceWhite           白色
 *   shareCardDisplay                显示
 *   shareCardShowTags               显示 Tag
 *   shareCardDecorationSlot         QQ人 %d
 *   shareCardDecorationVisible      显示
 *   shareCardNoPlatform             暂无可用平台 / 还没有可用的二维码平台，请先在卡片编辑器中添加。
 *   shareCardSaveDisabled           请先添加一个可用的二维码平台
 *   shareCardPreviewLoading         正在生成预览…
 *   shareCardPreviewFailed          预览生成失败，请简化内容后重试
 *   shareCardAdjust                 调整
 *   shareZoneAvatar / Name / Bio / Tags / Qr   安全区橙框标签
 *   shareCardDecorationUnsafe       30% 可见性提示
 *   shareCardReturnPrevPosition     返回之前的位置
 *   shareCardBlockTitle             你的QQ人摆放位置可能会导致内容被遮挡哦
 *   shareCardBlockRestore           还是返回之前的位置吧
 *   shareCardBlockKeep              我觉得没问题
 *
 * Existing keys reused: cancel, done, save, platform, opacity, glassEffect,
 * cardDecorations, cardDecorationSize, cardDecorationRotation, custom.
 */

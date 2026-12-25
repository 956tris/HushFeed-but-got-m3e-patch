/*
 * Copyright (C) 2026
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * Liquid Glass + Material 3 Expressive (M3E) runtime theme for TikTok 48.3.3.
 * Design tokens, glass optics, readability veil, wavy loader math, and spring feel
 * ported from SkyTok (https://git.skytok.site/skytok/SkyTok, © 2025-2026 @nebeesny).
 */
package app.morphe.extension.tiktok.theme;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.Application;
import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Animatable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.MotionEvent;
import android.view.SurfaceView;
import android.view.TextureView;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.SeekBar;
import android.widget.Switch;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import app.morphe.extension.shared.settings.HushfeedPause;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Runtime Liquid Glass + Material 3 Expressive (M3E) styler for TikTok 48.3.3.
 *
 * <ul>
 *   <li>Verified bytecode hooks: {@link #onTuxSheetShown(Dialog)},
 *       {@link #onCommentSheetCreated(View)}, {@link #onMenuPageCreated(View)},
 *       and {@link #onDetailInputBar(View)}.</li>
 *   <li>Real Android 12–16 (API 31–36) cross-window blur on sheets/dialogs with
 *       SkyTok's readability veil (86% light / 62% dark) and 1dp specular hairline rim.</li>
 *   <li>Layered {@link LiquidGlassDrawable} (translucent tinted fill + diagonal top-left
 *       glint + bottom-right radial bounce + diagonal specular rim) for floating bottom
 *       nav pill, search bar, chips, and overlay pills.</li>
 *   <li>SkyTok's exact M3E wavy circular/linear loader math ({@link M3EWavyProgressDrawable}).</li>
 *   <li>Monet dynamic tonal roles with WCAG contrast guard.</li>
 *   <li>Spring press/release physics on interactive controls.</li>
 *   <li>Leaves {@link SurfaceView} and {@link TextureView} completely untouched.</li>
 * </ul>
 */
@SuppressWarnings("unused")
public final class Material3ExpressiveHook {

    private static final AtomicBoolean INSTALLED = new AtomicBoolean(false);
    private static final Set<View> STYLED_VIEWS =
            Collections.newSetFromMap(new WeakHashMap<>());
    private static final Set<View> SPRING_ATTACHED =
            Collections.newSetFromMap(new WeakHashMap<>());

    // SkyTok glass veil alphas (from CLDGlassSurfaces.x): keep text legible over any video.
    private static final float VEIL_ALPHA_LIGHT = 0.86f;
    private static final float VEIL_ALPHA_DARK = 0.62f;

    // SkyTok M3E geometry tokens (dp).
    private static final float SHEET_RADIUS_DP = 28f;
    private static final float CARD_RADIUS_DP = 20f;
    private static final float PILL_RADIUS_DP = 32f;
    private static final float BUTTON_RADIUS_DP = 24f;
    private static final float CHIP_RADIUS_DP = 18f;
    private static final float HANDLE_WIDTH_DP = 32f;
    private static final float HANDLE_HEIGHT_DP = 4f;
    private static final float HANDLE_TOP_DP = 8f;
    private static final float WINDOW_BLUR_DP = 24f;
    private static final float BLUR_BEHIND_DP = 18f;

    private static final DecelerateInterpolator PRESS_DOWN_INTERPOLATOR = new DecelerateInterpolator();
    private static final OvershootInterpolator RELEASE_SPRING_INTERPOLATOR = new OvershootInterpolator(2.2f);

    private Material3ExpressiveHook() {
    }

    /** Single-arg entry point called from MainActivity.onCreate. */
    public static void installFromActivity(@Nullable Activity activity) {
        if (activity == null) return;
        Application app = activity.getApplication();
        if (app != null && INSTALLED.compareAndSet(false, true)) {
            app.registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
                @Override
                public void onActivityCreated(@NonNull Activity a, @Nullable Bundle savedInstanceState) {
                    styleWindowBars(a);
                    attachWindowObserver(a);
                }

                @Override
                public void onActivityResumed(@NonNull Activity a) {
                    styleWindowBars(a);
                    View decor = safeDecor(a);
                    if (decor != null) applyExpressivePass(a, decor);
                }

                @Override public void onActivityStarted(@NonNull Activity a) {}
                @Override public void onActivityPaused(@NonNull Activity a) {}
                @Override public void onActivityStopped(@NonNull Activity a) {}
                @Override public void onActivitySaveInstanceState(@NonNull Activity a, @NonNull Bundle outState) {}
                @Override public void onActivityDestroyed(@NonNull Activity a) {}
            });
        }

        styleWindowBars(activity);
        attachWindowObserver(activity);
        View decor = safeDecor(activity);
        if (decor != null) {
            applyExpressivePass(activity, decor);
        }
    }

    private static final WeakHashMap<View, SkyTokMorphLoaderDrawable> HOOKED_LOADERS =
            new WeakHashMap<>();

    /**
     * Direct bytecode hook replacement for TikTok's {@code TuxDualBallView.onDraw(Canvas)} /
     * {@code DoubleColorBallAnimationView.onDraw(Canvas)} / {@code DmtLoadingView.onDraw(Canvas)}:
     * draws SkyTok's 7-shape M3E morph loader instead of TikTok's spinning dual balls.
     */
    public static void drawMorphLoader(@Nullable View view, @Nullable Canvas canvas) {
        if (view == null || canvas == null) return;
        try {
            if (isPaused()) return;
            SkyTokMorphLoaderDrawable loader = HOOKED_LOADERS.get(view);
            if (loader == null) {
                M3EPalette palette = M3EPalette.resolve(view.getContext());
                loader = new SkyTokMorphLoaderDrawable(palette.primary);
                loader.start();
                HOOKED_LOADERS.put(view, loader);
            }
            int w = view.getWidth();
            int h = view.getHeight();
            if (w <= 0 || h <= 0) return;
            loader.setBounds(0, 0, w, h);
            loader.draw(canvas);
            view.postInvalidateOnAnimation();
        } catch (Throwable ignored) {
        }
    }

    /**
     * Verified hook from {@code BaseSheet.onStart()}: applies Liquid Glass cross-window blur,
     * 28dp continuous top corners, readability veil matching the sheet's own light/dark polarity,
     * and specular hairline rim to the inner sheet panel ONLY — NEVER the full-screen decor/scrim.
     */
    public static void onTuxSheetShown(@Nullable Dialog dialog) {
        if (dialog == null) return;
        try {
            Window window = dialog.getWindow();
            if (window == null) return;
            Context ctx = dialog.getContext();
            View decor = window.getDecorView();
            if (decor == null) return;

            applyWindowBlur(ctx, window);
            scheduleSheetStyling(ctx, decor, true, false);
        } catch (Throwable ignored) {
            // Never crash a TikTok sheet if a vendor ROM rejects blur attributes.
        }
    }

    /**
     * Verified hook from {@code BaseCommentPageContainerFragment.onViewCreated(View, Bundle)}.
     *
     * <p>NEVER sets a background on {@code root} (which is a full-screen container covering all of
     * TikTok). Instead waits until layout completes and styles ONLY the inner opaque comment sheet
     * panel whose height is strictly less than the full screen.
     */
    public static void onCommentSheetCreated(@Nullable View root) {
        if (root == null) return;
        try {
            Context ctx = root.getContext();
            scheduleSheetStyling(ctx, root, false, true);
        } catch (Throwable ignored) {
        }
    }

    /**
     * Verified hook from {@code ProfileSidebarPageFragment} and {@code ProfilePageMenuFragment}.
     */
    public static void onMenuPageCreated(@Nullable View root) {
        if (root == null) return;
        try {
            Context ctx = root.getContext();
            Integer origBg = extractSolidColor(root.getBackground());
            boolean isDark = origBg != null ? isDarkColor(origBg) : isNightContext(ctx);
            M3EPalette palette = M3EPalette.resolve(ctx, isDark);
            int menuTint = withAlpha(palette.surface, isDark ? 240 : 246);
            root.setBackgroundColor(menuTint);
            applyExpressivePass(ctx, root);
        } catch (Throwable ignored) {
        }
    }

    /**
     * Verified hook from {@code DetailBottomFakeInput.onViewCreated(View)}: styles the
     * "Add comment..." row under opened posts as a floating Liquid Glass pill.
     */
    public static void onDetailInputBar(@Nullable View bar) {
        if (bar == null) return;
        try {
            Context ctx = bar.getContext();
            Integer origBg = extractSolidColor(bar.getBackground());
            // Detail posts float over video/dark surfaces by default.
            boolean isDark = origBg != null ? isDarkColor(origBg) : true;
            M3EPalette palette = M3EPalette.resolve(ctx, isDark);
            int tint = withAlpha(palette.surfaceContainerHigh, isDark ? 190 : 220);
            LiquidGlassDrawable pill = new LiquidGlassDrawable(
                    ctx, tint, isDark, BUTTON_RADIUS_DP, false
            );
            bar.setBackground(pill);
            bar.setClipToOutline(true);
            applyExpressivePass(ctx, bar);
        } catch (Throwable ignored) {
        }
    }

    /**
     * Defers sheet surface lookup until the view tree has real bounds (never falls back to
     * painting {@code root} or {@code decor}).
     */
    private static void scheduleSheetStyling(
            @NonNull Context ctx,
            @NonNull View root,
            boolean isDialogWindow,
            boolean isCommentSheet
    ) {
        final Runnable tryStyle = () -> {
            if (STYLED_VIEWS.contains(root)) return;
            View target = findPrimarySheetSurface(root, isDialogWindow, isCommentSheet);
            if (target == null) return;

            Integer origBg = extractSolidColor(target.getBackground());
            // Match the sheet's OWN original polarity so dark sheets never get painted white!
            boolean isDark = origBg != null ? isDarkColor(origBg) : isNightContext(ctx);
            M3EPalette palette = M3EPalette.resolve(ctx, isDark);
            int sheetTint = isDark
                    ? withAlpha(palette.surfaceContainer, Math.round(VEIL_ALPHA_DARK * 255f))
                    : withAlpha(0xFFF7F7FA, 245);

            LiquidGlassDrawable glass = new LiquidGlassDrawable(
                    ctx, sheetTint, isDark, SHEET_RADIUS_DP, true
            );
            target.setBackground(glass);
            target.setClipToOutline(true);
            attachGrabberHandle(ctx, target, palette);
            STYLED_VIEWS.add(target);
            STYLED_VIEWS.add(root);
            applyExpressivePass(ctx, target);
        };

        if (root.getWidth() > 0 && root.getHeight() > 0) {
            tryStyle.run();
        }
        if (!STYLED_VIEWS.contains(root)) {
            root.post(tryStyle);
            root.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
                private int attempts = 0;

                @Override
                public void onLayoutChange(
                        View v, int left, int top, int right, int bottom,
                        int oldLeft, int oldTop, int oldRight, int oldBottom
                ) {
                    if (STYLED_VIEWS.contains(root) || ++attempts > 8) {
                        v.removeOnLayoutChangeListener(this);
                        return;
                    }
                    if (right - left > 0 && bottom - top > 0) {
                        tryStyle.run();
                        if (STYLED_VIEWS.contains(root)) {
                            v.removeOnLayoutChangeListener(this);
                        }
                    }
                }
            });
        }
    }

    private static boolean applyWindowBlur(@NonNull Context ctx, @NonNull Window window) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            return false;
        }
        try {
            WindowManager wm = (WindowManager) ctx.getSystemService(Context.WINDOW_SERVICE);
            if (wm != null && !wm.isCrossWindowBlurEnabled()) {
                return false;
            }
            int bgRadius = Math.round(dp(ctx, WINDOW_BLUR_DP));
            int behindRadius = Math.round(dp(ctx, BLUR_BEHIND_DP));
            window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND);
            window.setBackgroundBlurRadius(bgRadius);
            WindowManager.LayoutParams lp = window.getAttributes();
            if (lp != null) {
                lp.setBlurBehindRadius(behindRadius);
                window.setAttributes(lp);
            }
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    @Nullable
    private static View findPrimarySheetSurface(
            @NonNull View root,
            boolean skipRoot,
            boolean isCommentSheet
    ) {
        int rootW = root.getWidth();
        int rootH = root.getHeight();
        if (rootW <= 0 || rootH <= 0 || !(root instanceof ViewGroup)) return null;

        int maxAllowedH = isCommentSheet ? (int) (rootH * 0.94f) : rootH;
        float minH = dp(root.getContext(), 48f);

        ViewGroup vg = (ViewGroup) root;
        for (int i = 0; i < vg.getChildCount(); i++) {
            View child = vg.getChildAt(i);
            if (child instanceof SurfaceView || child instanceof TextureView) continue;
            if (child.getVisibility() != View.VISIBLE) continue;

            Integer bgColor = extractSolidColor(child.getBackground());
            int cw = child.getWidth();
            int ch = child.getHeight();
            if (bgColor != null
                    && Color.alpha(bgColor) >= 220
                    && cw >= rootW * 0.85f
                    && ch >= minH
                    && ch <= maxAllowedH
                    && (!skipRoot || child != root)) {
                return child;
            }
            if (child instanceof ViewGroup) {
                View nested = findPrimarySheetSurface(child, false, isCommentSheet);
                if (nested != null) return nested;
            }
        }
        return null;
    }

    @Nullable
    private static Integer extractSolidColor(@Nullable Drawable bg) {
        if (bg instanceof ColorDrawable) {
            return ((ColorDrawable) bg).getColor();
        }
        if (bg instanceof GradientDrawable) {
            ColorStateList colors = ((GradientDrawable) bg).getColor();
            if (colors != null) return colors.getDefaultColor();
        }
        return null;
    }

    private static boolean isDarkColor(int color) {
        return M3EPalette.relativeLuminance(color) < 0.45;
    }

    private static boolean isNightContext(@NonNull Context ctx) {
        int uiMode = ctx.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK;
        if (uiMode == Configuration.UI_MODE_NIGHT_YES) return true;
        // Fallback: check application context night mode in case Activity overrides theme.
        Context app = ctx.getApplicationContext();
        if (app != null && app != ctx) {
            return (app.getResources().getConfiguration().uiMode
                    & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        }
        return false;
    }

    private static void attachGrabberHandle(
            @NonNull Context ctx,
            @NonNull View sheet,
            @NonNull M3EPalette palette
    ) {
        if (!(sheet instanceof ViewGroup)) return;
        ViewGroup vg = (ViewGroup) sheet;
        final String tag = "m3e_sheet_handle";
        if (vg.findViewWithTag(tag) != null) return;

        View handle = new View(ctx);
        handle.setTag(tag);
        GradientDrawable pill = new GradientDrawable();
        pill.setColor(withAlpha(palette.onSurfaceVariant, 102)); // 40% alpha per SkyTok spec
        pill.setCornerRadius(dp(ctx, HANDLE_HEIGHT_DP / 2f));
        handle.setBackground(pill);
        handle.setClickable(false);
        handle.setFocusable(false);

        int w = Math.round(dp(ctx, HANDLE_WIDTH_DP));
        int h = Math.round(dp(ctx, HANDLE_HEIGHT_DP));
        int top = Math.round(dp(ctx, HANDLE_TOP_DP));
        if (vg instanceof FrameLayout) {
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                    w, h, android.view.Gravity.TOP | android.view.Gravity.CENTER_HORIZONTAL
            );
            lp.topMargin = top;
            vg.addView(handle, lp);
        }
    }

    private static void styleWindowBars(@NonNull Activity activity) {
        Window window = activity.getWindow();
        if (window == null) return;
        String actName = activity.getClass().getName().toLowerCase();
        boolean isFeedMain = actName.contains("mainactivity") || actName.contains("detailactivity");
        M3EPalette palette = M3EPalette.resolve(activity);
        if (!isFeedMain) {
            window.setStatusBarColor(palette.surface);
            window.setNavigationBarColor(palette.surface);
            View decor = window.getDecorView();
            if (decor != null) {
                decor.setBackgroundColor(palette.surface);
            }
        }
    }

    private static void attachWindowObserver(@NonNull Activity activity) {
        View decor = safeDecor(activity);
        if (decor == null) return;
        decor.getViewTreeObserver().addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListener() {
            private long lastPassMs = 0L;

            @Override
            public void onGlobalLayout() {
                long now = System.currentTimeMillis();
                if (now - lastPassMs < 200L) return;
                lastPassMs = now;
                applyExpressivePass(activity, decor);
            }
        });
    }

    // Verified TikTok 48.3.3 resource IDs (from HushFeed's VideoOverlayHider.java):
    private static final String ID_BOTTOM_TABS_4833 = "q7i";
    private static final String ID_BOTTOM_TABS_DIVIDER_4833 = "eed";
    private static final String ID_TAB_STRIP_4833 = "wi2";
    private static final String ID_LOADING_LINE_4833 = "ow1";

    private static int bottomTabsResId = 0;
    private static int bottomTabsDividerResId = 0;
    private static int tabStripResId = 0;
    private static int loadingLineResId = 0;
    private static boolean idsResolved = false;

    private static void ensureIdsResolved(@NonNull Context ctx) {
        if (idsResolved) return;
        idsResolved = true;
        String pkg = ctx.getPackageName();
        bottomTabsResId = ctx.getResources().getIdentifier(ID_BOTTOM_TABS_4833, "id", pkg);
        bottomTabsDividerResId = ctx.getResources().getIdentifier(ID_BOTTOM_TABS_DIVIDER_4833, "id", pkg);
        tabStripResId = ctx.getResources().getIdentifier(ID_TAB_STRIP_4833, "id", pkg);
        loadingLineResId = ctx.getResources().getIdentifier(ID_LOADING_LINE_4833, "id", pkg);
    }

    private static void applyExpressivePass(@NonNull Context ctx, @NonNull View root) {
        if (isPaused()) return;
        ensureIdsResolved(ctx);
        M3EPalette palette = M3EPalette.resolve(ctx);
        M3EPalette darkPalette = M3EPalette.resolve(ctx, true);

        // 1. Verified TikTok 48.3.3 bottom tab bar (id/q7i) -> SkyTok floating Liquid Glass capsule.
        View bottomBar = bottomTabsResId != 0 ? root.findViewById(bottomTabsResId) : null;
        if (bottomBar instanceof ViewGroup && bottomBar.getWidth() > 0) {
            try {
                SkyTokGlassTabBar.attach(ctx, (ViewGroup) bottomBar, darkPalette.primary);
            } catch (Throwable ignored) {
            }
        }
        // Hide TikTok's hairline divider (id/eed) above the floating capsule.
        if (bottomTabsDividerResId != 0) {
            View divider = root.findViewById(bottomTabsDividerResId);
            if (divider != null && divider.getAlpha() > 0f) {
                divider.setAlpha(0f);
            }
        }

        // 2. Verified TikTok 48.3.3 top tab strip (id/wi2) -> SkyTok floating glass top tabs capsule.
        View tabStrip = tabStripResId != 0 ? root.findViewById(tabStripResId) : null;
        if (tabStrip != null && tabStrip.getWidth() > 0) {
            try {
                SkyTokTopTabsCapsule.tryApplyOnStrip(ctx, tabStrip);
            } catch (Throwable ignored) {
            }
        } else {
            try {
                SkyTokTopTabsCapsule.tryApply(ctx, root);
            } catch (Throwable ignored) {
            }
        }

        // 3. Verified TikTok 48.3.3 buffering line (id/ow1) -> wavy linear M3E progress bar.
        if (loadingLineResId != 0) {
            View loadingLine = root.findViewById(loadingLineResId);
            if (loadingLine instanceof ProgressBar && !STYLED_VIEWS.contains(loadingLine)) {
                M3EWavyProgressDrawable wavy = new M3EWavyProgressDrawable(ctx, darkPalette.primary, true);
                ((ProgressBar) loadingLine).setIndeterminateDrawable(wavy);
                wavy.start();
                STYLED_VIEWS.add(loadingLine);
            }
        }

        // 4. Profile M3E redesign (bio card, counters plate, pill CTAs).
        try {
            SkyTokProfileLook.tryApply(ctx, root, palette.primary, palette.night);
        } catch (Throwable ignored) {
        }

        // 5. Targeted runtime pass (skips bottom bar subtree so nothing ever spins above "+").
        traverse(ctx, root, bottomBar, palette, 0);
    }

    private static boolean isPaused() {
        try {
            return HushfeedPause.isPaused();
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static void traverse(
            @NonNull Context ctx,
            @Nullable View view,
            @Nullable View skipSubtree,
            @NonNull M3EPalette palette,
            int depth
    ) {
        if (view == null || depth > 28) return;
        // Never touch video playback surfaces or the bottom tab bar subtree!
        if (view instanceof SurfaceView || view instanceof TextureView) return;
        if (skipSubtree != null && view == skipSubtree) return;

        if (!STYLED_VIEWS.contains(view)) {
            styleSingleView(ctx, view, palette);
        }

        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0, count = group.getChildCount(); i < count; i++) {
                traverse(ctx, group.getChildAt(i), skipSubtree, palette, depth + 1);
            }
        }
    }

    private static void styleSingleView(@NonNull Context ctx, @NonNull View view, @NonNull M3EPalette palette) {
        String lowerClass = view.getClass().getName().toLowerCase();
        String resName = safeResourceName(ctx, view.getId());
        String lowerRes = resName != null ? resName.toLowerCase() : "";

        // 1. SkyTok M3E Wavy Loaders (ProgressBar, TuxDualBallView, DmtLoadingView, search spinners)
        if (isLoadingView(view, lowerClass, lowerRes)) {
            styleWavyLoader(ctx, view, palette);
            STYLED_VIEWS.add(view);
            return;
        }

        // 2. Floating Liquid Glass bottom navigation bar pill (always dark glass over video feed)
        if (isBottomNavBar(view, lowerRes)) {
            styleFloatingBottomBar(ctx, view);
            STYLED_VIEWS.add(view);
            return;
        }

        // 3. Explicit TuxSearchBar containers only (never paint arbitrary EditTexts like "Add comment...")
        if (isSearchBarContainer(lowerClass, lowerRes)) {
            Integer origBg = extractSolidColor(view.getBackground());
            boolean isDark = origBg != null ? isDarkColor(origBg) : palette.night;
            M3EPalette p = M3EPalette.resolve(ctx, isDark);
            int tint = withAlpha(p.surfaceContainerHigh, isDark ? 185 : 220);
            view.setBackground(new LiquidGlassDrawable(ctx, tint, isDark, SHEET_RADIUS_DP, false));
            view.setClipToOutline(true);
            STYLED_VIEWS.add(view);
            return;
        }

        // 4. Switches, CheckBoxes, SeekBars -> Monet dynamic primary tint
        if (styleMaterialControls(view, palette)) {
            STYLED_VIEWS.add(view);
            return;
        }

        // 5. Cards (Search, Inbox, Profile) -> 20dp M3E tonal cards
        if (isCardContainer(lowerClass, lowerRes, view)) {
            Integer origBg = extractSolidColor(view.getBackground());
            boolean isDark = origBg != null ? isDarkColor(origBg) : palette.night;
            M3EPalette p = M3EPalette.resolve(ctx, isDark);
            GradientDrawable cardBg = new GradientDrawable();
            cardBg.setColor(p.surfaceContainerLow);
            cardBg.setCornerRadius(dp(ctx, CARD_RADIUS_DP));
            cardBg.setStroke(Math.max(1, Math.round(dp(ctx, 0.75f))), p.outlineVariant);
            view.setBackground(cardBg);
            view.setClipToOutline(true);
            STYLED_VIEWS.add(view);
            return;
        }

        // 6. Buttons & TuxButton -> expressive pill + tonal ripple + spring press
        if (view instanceof Button || lowerClass.contains("tuxbutton")) {
            if (hasOpaqueSolidBackground(view)) {
                GradientDrawable shape = new GradientDrawable();
                shape.setColor(palette.primaryContainer);
                shape.setCornerRadius(dp(ctx, BUTTON_RADIUS_DP));
                RippleDrawable ripple = new RippleDrawable(
                        ColorStateList.valueOf(palette.ripple), shape, null
                );
                view.setBackground(ripple);
                if (view instanceof Button) {
                    ((Button) view).setTextColor(palette.onPrimaryContainer);
                }
            }
            attachSpringTouch(view);
            STYLED_VIEWS.add(view);
            return;
        }

        // 7. Clickable chips & tabs -> Liquid Glass chip + spring press
        if (view.isClickable() && isInteractiveTabOrChip(lowerClass, lowerRes)) {
            if (lowerRes.contains("chip") || lowerClass.contains("tuxchip")) {
                int tint = withAlpha(palette.surfaceContainerHigh, palette.night ? 175 : 210);
                view.setBackground(new LiquidGlassDrawable(ctx, tint, palette.night, CHIP_RADIUS_DP, false));
            }
            attachSpringTouch(view);
            STYLED_VIEWS.add(view);
        }
    }

    private static void styleFloatingBottomBar(@NonNull Context ctx, @NonNull View bar) {
        M3EPalette darkPalette = M3EPalette.resolve(ctx, true);
        if (bar instanceof ViewGroup) {
            try {
                SkyTokGlassTabBar.attach(ctx, (ViewGroup) bar, darkPalette.primary);
                return;
            } catch (Throwable ignored) {
            }
        }
        ViewGroup.LayoutParams lp = bar.getLayoutParams();
        if (lp instanceof ViewGroup.MarginLayoutParams) {
            ViewGroup.MarginLayoutParams mlp = (ViewGroup.MarginLayoutParams) lp;
            int hMargin = Math.round(dp(ctx, 16f));
            int bMargin = Math.round(dp(ctx, 10f));
            if (mlp.leftMargin != hMargin || mlp.bottomMargin != bMargin) {
                mlp.leftMargin = hMargin;
                mlp.rightMargin = hMargin;
                mlp.bottomMargin = bMargin;
                bar.setLayoutParams(mlp);
            }
        }
        int tint = withAlpha(0xFF121216, 175);
        LiquidGlassDrawable pill = new LiquidGlassDrawable(
                ctx, tint, true, PILL_RADIUS_DP, false
        );
        bar.setBackground(pill);
        bar.setElevation(dp(ctx, 10f));
        bar.setClipToOutline(true);
    }

    private static void styleWavyLoader(@NonNull Context ctx, @NonNull View view, @NonNull M3EPalette palette) {
        if (view instanceof ProgressBar) {
            ProgressBar pb = (ProgressBar) view;
            boolean isHorizontal = pb.getWidth() > pb.getHeight() * 2 && pb.getHeight() > 0;
            if (isHorizontal) {
                M3EWavyProgressDrawable drawable = new M3EWavyProgressDrawable(
                        ctx, palette.primary, true
                );
                if (pb.isIndeterminate()) pb.setIndeterminateDrawable(drawable);
                else pb.setProgressDrawable(drawable);
                drawable.start();
            } else {
                // 1:1 SkyTok CLDMorphLoader: 7-shape polar curve spring morph!
                SkyTokMorphLoaderDrawable morph = new SkyTokMorphLoaderDrawable(palette.primary);
                if (pb.isIndeterminate()) pb.setIndeterminateDrawable(morph);
                else pb.setProgressDrawable(morph);
                morph.start();
            }
            return;
        }

        // Custom TikTok loaders (TuxDualBallView, DmtLoadingView, search spinners)
        SkyTokMorphLoaderDrawable morph = new SkyTokMorphLoaderDrawable(palette.primary);
        view.setBackground(morph);
        if (view instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) view;
            for (int i = 0; i < vg.getChildCount(); i++) {
                View child = vg.getChildAt(i);
                String cn = child.getClass().getName().toLowerCase();
                if (cn.contains("dualball") || cn.contains("lottie")) {
                    child.setAlpha(0f);
                }
            }
        }
        morph.start();
    }

    private static boolean styleMaterialControls(@NonNull View view, @NonNull M3EPalette palette) {
        ColorStateList primaryTint = ColorStateList.valueOf(palette.primary);
        ColorStateList trackTint = new ColorStateList(
                new int[][]{
                        new int[]{android.R.attr.state_checked},
                        new int[]{}
                },
                new int[]{palette.primaryContainer, palette.surfaceContainerHigh}
        );

        if (view instanceof Switch) {
            Switch sw = (Switch) view;
            sw.setThumbTintList(primaryTint);
            sw.setTrackTintList(trackTint);
            return true;
        }
        if (view instanceof CompoundButton) {
            ((CompoundButton) view).setButtonTintList(primaryTint);
            return true;
        }
        if (view instanceof SeekBar) {
            SeekBar sb = (SeekBar) view;
            sb.setThumbTintList(primaryTint);
            sb.setProgressTintList(primaryTint);
            sb.setProgressBackgroundTintList(ColorStateList.valueOf(palette.primaryContainer));
            return true;
        }
        return false;
    }

    private static void attachSpringTouch(@NonNull View view) {
        if (SPRING_ATTACHED.contains(view)) return;
        SPRING_ATTACHED.add(view);
        view.setOnTouchListener((v, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    SkyTokSpring.pressDown(v);
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    SkyTokSpring.releaseSpring(v);
                    break;
                default:
                    break;
            }
            return false;
        });
    }

    private static boolean isLoadingView(@NonNull View view, String lowerClass, String lowerRes) {
        // Explicit TikTok custom spinners only.
        if (lowerClass.contains("tuxdualball")
                || lowerClass.contains("dmtloading")
                || lowerClass.contains("tuxspinner")) {
            return true;
        }
        // Only replace genuinely indeterminate square ProgressBars (never upload badges / "+" overlays).
        if (view instanceof ProgressBar) {
            ProgressBar pb = (ProgressBar) view;
            if (!pb.isIndeterminate()) return false;
            int w = pb.getWidth();
            int h = pb.getHeight();
            if (w <= 0 || h <= 0) return false;
            float minDim = Math.min(w, h);
            float maxDim = Math.max(w, h);
            return minDim >= dp(view.getContext(), 20f) && (maxDim / minDim) < 2.2f;
        }
        return false;
    }

    private static boolean isBottomNavBar(@NonNull View view, String lowerRes) {
        if (!(view instanceof ViewGroup)) return false;
        return (lowerRes.contains("bottom_tab")
                || lowerRes.contains("main_bottom_tab")
                || lowerRes.equals("tab_host"))
                && (view instanceof LinearLayout || view instanceof FrameLayout);
    }

    private static boolean isSearchBarContainer(String lowerClass, String lowerRes) {
        return lowerClass.contains("tuxsearchbar")
                || lowerRes.contains("search_bar")
                || lowerRes.contains("search_box")
                || lowerRes.contains("et_search");
    }

    private static boolean isCardContainer(String lowerClass, String lowerRes, @NonNull View view) {
        if (!hasOpaqueSolidBackground(view)) return false;
        return lowerClass.contains("cardview")
                || lowerRes.contains("search_card")
                || lowerRes.contains("suggestion_card")
                || lowerRes.contains("inbox_item");
    }

    private static boolean isInteractiveTabOrChip(String lowerClass, String lowerRes) {
        return lowerClass.contains("tuxchip")
                || lowerClass.contains("tuxtag")
                || lowerRes.contains("tab_")
                || lowerRes.contains("chip");
    }

    private static boolean hasOpaqueSolidBackground(@NonNull View view) {
        Drawable bg = view.getBackground();
        if (bg instanceof ColorDrawable) {
            return Color.alpha(((ColorDrawable) bg).getColor()) > 200;
        }
        return bg instanceof GradientDrawable;
    }

    @Nullable
    private static View safeDecor(@NonNull Activity activity) {
        return activity.getWindow() != null ? activity.getWindow().getDecorView() : null;
    }

    @Nullable
    private static String safeResourceName(@NonNull Context ctx, int id) {
        if (id == View.NO_ID || id == 0) return null;
        try {
            return ctx.getResources().getResourceEntryName(id);
        } catch (Exception ignored) {
            return null;
        }
    }

    private static float dp(@NonNull Context ctx, float value) {
        return TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value, ctx.getResources().getDisplayMetrics()
        );
    }

    private static int withAlpha(int color, int alpha) {
        int clamped = Math.max(0, Math.min(255, alpha));
        return (color & 0x00FFFFFF) | (clamped << 24);
    }

    /**
     * SkyTok-inspired Liquid Glass optical surface drawable:
     * translucent tinted fill + top-left diagonal glint + bottom-right radial bounce
     * + soft 1dp diagonal specular hairline border.
     */
    private static final class LiquidGlassDrawable extends Drawable {
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint glintPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint bouncePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path clipPath = new Path();
        private final RectF rectF = new RectF();
        private final float radiusPx;
        private final float strokePx;
        private final boolean topOnly;
        private final boolean night;

        LiquidGlassDrawable(
                @NonNull Context ctx,
                int tintColor,
                boolean night,
                float radiusDp,
                boolean topOnly
        ) {
            this.night = night;
            this.radiusPx = dp(ctx, radiusDp);
            this.strokePx = Math.max(1f, dp(ctx, 1f));
            this.topOnly = topOnly;

            fillPaint.setStyle(Paint.Style.FILL);
            fillPaint.setColor(tintColor);

            rimPaint.setStyle(Paint.Style.STROKE);
            rimPaint.setStrokeWidth(strokePx);
        }

        @Override
        protected void onBoundsChange(@NonNull Rect bounds) {
            super.onBoundsChange(bounds);
            float w = bounds.width();
            float h = bounds.height();
            if (w <= 0f || h <= 0f) return;

            rectF.set(bounds);
            float half = strokePx / 2f;
            RectF insetRect = new RectF(
                    bounds.left + half,
                    bounds.top + half,
                    bounds.right - half,
                    bounds.bottom - half
            );
            float r = Math.min(radiusPx, Math.min(w, h) / 2f);
            clipPath.reset();
            if (topOnly) {
                clipPath.addRoundRect(
                        insetRect,
                        new float[]{r, r, r, r, 0f, 0f, 0f, 0f},
                        Path.Direction.CW
                );
            } else {
                clipPath.addRoundRect(insetRect, r, r, Path.Direction.CW);
            }

            // SkyTok glint: subtle light falling from top-left, fading out by midpoint.
            int topGlint = Color.argb(night ? 22 : 52, 255, 255, 255); // ~9% dark / 20% light
            int midGlint = Color.argb(night ? 6 : 16, 255, 255, 255); // ~2.5% dark / 6% light
            glintPaint.setShader(new LinearGradient(
                    bounds.left, bounds.top,
                    bounds.left + w * 0.75f, bounds.top + h * 0.9f,
                    new int[]{topGlint, midGlint, Color.TRANSPARENT},
                    new float[]{0f, 0.22f, 0.55f},
                    Shader.TileMode.CLAMP
            ));

            // SkyTok radial bounce glow at bottom-right corner.
            int bounce = Color.argb(night ? 12 : 28, 255, 255, 255); // ~5% dark / 11% light
            float bounceR = Math.max(w, h) * 0.55f;
            bouncePaint.setShader(new RadialGradient(
                    bounds.right, bounds.bottom, bounceR,
                    new int[]{bounce, Color.TRANSPARENT},
                    null,
                    Shader.TileMode.CLAMP
            ));

            // Soft 1dp diagonal specular hairline border (SkyTok CLDGlassPlate rim).
            int rimStart = Color.argb(night ? 56 : 96, 255, 255, 255);
            int rimMid = Color.argb(night ? 8 : 20, 255, 255, 255);
            int rimEnd = Color.argb(night ? 28 : 56, 255, 255, 255);
            rimPaint.setShader(new LinearGradient(
                    bounds.left, bounds.top, bounds.right, bounds.bottom,
                    new int[]{rimStart, rimMid, rimEnd},
                    new float[]{0f, 0.5f, 1f},
                    Shader.TileMode.CLAMP
            ));
        }

        @Override
        public void draw(@NonNull Canvas canvas) {
            if (getBounds().isEmpty()) return;
            canvas.drawPath(clipPath, fillPaint);
            canvas.drawPath(clipPath, glintPaint);
            canvas.drawPath(clipPath, bouncePaint);
            canvas.drawPath(clipPath, rimPaint);
        }

        @Override public void setAlpha(int alpha) { fillPaint.setAlpha(alpha); }
        @Override public void setColorFilter(@Nullable ColorFilter cf) { fillPaint.setColorFilter(cf); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    /**
     * Exact port of SkyTok's {@code CLDWavyRing.m} Material 3 Expressive wavy progress indicator.
     *
     * <p>Indeterminate circular timing:
     * spin = 1568 ms, cycle = 1333 ms, ripple = 900 ms, cubic ease head/tail 250°,
     * base sweep 30°, wave amplitude 1.6dp tapering smoothly at both ends.
     */
    private static final class M3EWavyProgressDrawable extends Drawable implements Animatable {
        private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint wavePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path wavePath = new Path();
        private final RectF trackRect = new RectF();
        private final boolean linear;
        private final float strokePx;
        private final float amplitudePx;
        private final ValueAnimator animator;
        private long startTimeMs = System.currentTimeMillis();

        M3EWavyProgressDrawable(@NonNull Context ctx, int primaryColor, boolean linear) {
            this.linear = linear;
            this.strokePx = dp(ctx, linear ? 3.5f : 4f);
            this.amplitudePx = dp(ctx, linear ? 2.2f : 1.6f);

            trackPaint.setStyle(Paint.Style.STROKE);
            trackPaint.setStrokeWidth(strokePx);
            trackPaint.setStrokeCap(Paint.Cap.ROUND);
            trackPaint.setStrokeJoin(Paint.Join.ROUND);
            trackPaint.setColor(withAlpha(primaryColor, 56)); // 22% alpha per SkyTok CLDWavyRing

            wavePaint.setStyle(Paint.Style.STROKE);
            wavePaint.setStrokeWidth(strokePx);
            wavePaint.setStrokeCap(Paint.Cap.ROUND);
            wavePaint.setStrokeJoin(Paint.Join.ROUND);
            wavePaint.setColor(primaryColor);

            animator = ValueAnimator.ofFloat(0f, 1f);
            animator.setDuration(1000L);
            animator.setRepeatCount(ValueAnimator.INFINITE);
            animator.setInterpolator(new LinearInterpolator());
            animator.addUpdateListener(anim -> invalidateSelf());
        }

        private static double easeInOutCubic(double t) {
            return t < 0.5 ? 4.0 * t * t * t : 1.0 - Math.pow(-2.0 * t + 2.0, 3.0) / 2.0;
        }

        @Override
        public void draw(@NonNull Canvas canvas) {
            Rect b = getBounds();
            if (b.isEmpty()) return;

            double nowSec = (System.currentTimeMillis() - startTimeMs) / 1000.0;

            if (linear) {
                float cy = b.exactCenterY();
                canvas.drawLine(b.left + strokePx, cy, b.right - strokePx, cy, trackPaint);
                wavePath.reset();
                int steps = 56;
                float width = Math.max(1f, b.width() - strokePx * 2f);
                double rip = (nowSec % 0.9) / 0.9 * Math.PI * 2.0;
                for (int i = 0; i <= steps; i++) {
                    float t = i / (float) steps;
                    float x = b.left + strokePx + t * width;
                    float edge = Math.min(1f, Math.min(t, 1f - t) * 8f);
                    float y = cy + (float) (Math.sin(t * Math.PI * 8.0 - rip) * amplitudePx * edge);
                    if (i == 0) wavePath.moveTo(x, y);
                    else wavePath.lineTo(x, y);
                }
                canvas.drawPath(wavePath, wavePaint);
                return;
            }

            float side = Math.min(b.width(), b.height());
            if (side < 8f) return;
            float cx = b.exactCenterX();
            float cy = b.exactCenterY();
            float r = Math.max(4f, side / 2f - strokePx / 2f - amplitudePx);

            final double spin = 1.568;
            final double cycle = 1.333;
            final double ripple = 0.9;

            double turn = (nowSec % spin) / spin * 360.0;
            double within = (nowSec % cycle) / cycle;
            long laps = (long) Math.floor(nowSec / cycle);
            double head = within < 0.5 ? 250.0 * easeInOutCubic(within * 2.0) : 250.0;
            double tail = within < 0.5 ? 0.0 : 250.0 * easeInOutCubic((within - 0.5) * 2.0);
            double startDeg = (turn + tail + (laps % 360) * 250.0) % 360.0;
            double sweepDeg = 30.0 + head - tail;

            double gapDeg = Math.toDegrees((strokePx * 1.6f) / r);
            double roomDeg = 360.0 - sweepDeg - 2.0 * gapDeg;
            if (roomDeg > 0.0) {
                trackRect.set(cx - r, cy - r, cx + r, cy + r);
                canvas.drawArc(
                        trackRect,
                        (float) (startDeg + sweepDeg + gapDeg),
                        (float) roomDeg,
                        false,
                        trackPaint
                );
            }

            int waves = Math.max(6, (int) Math.round(2.0 * Math.PI * r / (strokePx * 3.5f)));
            double rip = (nowSec % ripple) / ripple * Math.PI * 2.0;

            wavePath.reset();
            for (double a = 0.0; a <= sweepDeg; a += 2.0) {
                double ang = Math.toRadians(startDeg + a);
                double along = Math.toRadians(a) * waves - rip;
                double edge = Math.min(1.0, Math.min(a, sweepDeg - a) / 14.0);
                double rr = r + amplitudePx * edge * Math.sin(along);
                float x = (float) (cx + rr * Math.cos(ang));
                float y = (float) (cy + rr * Math.sin(ang));
                if (a == 0.0) wavePath.moveTo(x, y);
                else wavePath.lineTo(x, y);
            }
            canvas.drawPath(wavePath, wavePaint);
        }

        @Override
        public void start() {
            startTimeMs = System.currentTimeMillis();
            if (!animator.isRunning()) animator.start();
        }

        @Override
        public void stop() {
            if (animator.isRunning()) animator.cancel();
        }

        @Override public boolean isRunning() { return animator.isRunning(); }
        @Override public void setAlpha(int alpha) { wavePaint.setAlpha(alpha); trackPaint.setAlpha(alpha); }
        @Override public void setColorFilter(@Nullable ColorFilter cf) { wavePaint.setColorFilter(cf); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    /**
     * Resolves Android 12+ Monet dynamic tonal roles with dark/light fallback
     * and SkyTok's WCAG contrast guard.
     */
    private static final class M3EPalette {
        final boolean night;
        final int surface;
        final int surfaceContainerLow;
        final int surfaceContainer;
        final int surfaceContainerHigh;
        final int primary;
        final int primaryContainer;
        final int onPrimaryContainer;
        final int onSurfaceVariant;
        final int outlineVariant;
        final int ripple;

        private M3EPalette(
                boolean night,
                int surface,
                int surfaceContainerLow,
                int surfaceContainer,
                int surfaceContainerHigh,
                int primary,
                int primaryContainer,
                int onPrimaryContainer,
                int onSurfaceVariant,
                int outlineVariant,
                int ripple
        ) {
            this.night = night;
            this.surface = surface;
            this.surfaceContainerLow = surfaceContainerLow;
            this.surfaceContainer = surfaceContainer;
            this.surfaceContainerHigh = surfaceContainerHigh;
            this.primary = primary;
            this.primaryContainer = primaryContainer;
            this.onPrimaryContainer = onPrimaryContainer;
            this.onSurfaceVariant = onSurfaceVariant;
            this.outlineVariant = outlineVariant;
            this.ripple = ripple;
        }

        static M3EPalette resolve(@NonNull Context ctx) {
            return resolve(ctx, isNightContext(ctx));
        }

        static M3EPalette resolve(@NonNull Context ctx, boolean night) {

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (night) {
                    int container = ctx.getColor(android.R.color.system_neutral1_800);
                    int primary = ctx.getColor(android.R.color.system_accent1_200);
                    return new M3EPalette(
                            true,
                            ctx.getColor(android.R.color.system_neutral1_900),
                            ctx.getColor(android.R.color.system_neutral1_900),
                            container,
                            ctx.getColor(android.R.color.system_neutral1_700),
                            ensureContrast(primary, container, 3.0),
                            ctx.getColor(android.R.color.system_accent1_700),
                            ctx.getColor(android.R.color.system_accent1_100),
                            ctx.getColor(android.R.color.system_neutral2_200),
                            withAlpha(ctx.getColor(android.R.color.system_neutral2_600), 110),
                            withAlpha(primary, 64)
                    );
                } else {
                    int container = ctx.getColor(android.R.color.system_neutral1_100);
                    int primary = ctx.getColor(android.R.color.system_accent1_600);
                    return new M3EPalette(
                            false,
                            ctx.getColor(android.R.color.system_neutral1_10),
                            ctx.getColor(android.R.color.system_neutral1_50),
                            container,
                            ctx.getColor(android.R.color.system_neutral1_200),
                            ensureContrast(primary, container, 3.0),
                            ctx.getColor(android.R.color.system_accent1_100),
                            ctx.getColor(android.R.color.system_accent1_900),
                            ctx.getColor(android.R.color.system_neutral2_700),
                            withAlpha(ctx.getColor(android.R.color.system_neutral2_300), 140),
                            withAlpha(primary, 48)
                    );
                }
            }

            return night
                    ? new M3EPalette(true, 0xFF141218, 0xFF1D1B20, 0xFF211F26, 0xFF2B2930,
                    0xFFD0BCFF, 0xFF4F378B, 0xFFEADDFF, 0xFFCAC4D0, 0x44FFFFFF, 0x33D0BCFF)
                    : new M3EPalette(false, 0xFFFEF7FF, 0xFFF7F2FA, 0xFFF3EDF7, 0xFFECE6F0,
                    0xFF6750A4, 0xFFEADDFF, 0xFF21005D, 0xFF49454F, 0x33000000, 0x226750A4);
        }

        private static int ensureContrast(int fg, int bg, double minRatio) {
            if (contrastRatio(fg, bg) >= minRatio) return fg;
            double bgLum = relativeLuminance(bg);
            return bgLum > 0.18 ? 0xFF1A1A1A : 0xFFF5F5F5;
        }

        private static double contrastRatio(int c1, int c2) {
            double l1 = relativeLuminance(c1);
            double l2 = relativeLuminance(c2);
            return (Math.max(l1, l2) + 0.05) / (Math.min(l1, l2) + 0.05);
        }

        private static double relativeLuminance(int color) {
            double r = linearChannel(Color.red(color) / 255.0);
            double g = linearChannel(Color.green(color) / 255.0);
            double b = linearChannel(Color.blue(color) / 255.0);
            return 0.2126 * r + 0.7152 * g + 0.0722 * b;
        }

        private static double linearChannel(double v) {
            return v <= 0.04045 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
        }
    }
}

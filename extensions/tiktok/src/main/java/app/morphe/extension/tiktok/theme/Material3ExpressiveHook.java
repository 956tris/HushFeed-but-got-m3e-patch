/*
 * Copyright (C) 2026
 * SPDX-License-Identifier: GPL-3.0-only
 */
package app.morphe.extension.tiktok.theme;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Animatable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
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

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * App-wide runtime Material 3 Expressive (M3E) styler for TikTok.
 *
 * Themes:
 * - System bars & non-feed page backgrounds (Search, Profile, Inbox, Settings)
 * - Animated M3E wavy circular/linear loaders (ProgressBar + TuxDualBallView/search loaders)
 * - Floating pill bottom navigation bar
 * - Rounded M3E bottom sheets, search bars, cards, buttons, switches, and seekbars
 * - Spring press/release motion on interactive controls
 */
@SuppressWarnings("unused")
public final class Material3ExpressiveHook {

    private static final AtomicBoolean INSTALLED = new AtomicBoolean(false);
    private static final Set<View> STYLED_VIEWS =
            Collections.newSetFromMap(new WeakHashMap<>());
    private static final Set<View> SPRING_ATTACHED =
            Collections.newSetFromMap(new WeakHashMap<>());

    private static boolean floatingNavEnabled = true;
    private static boolean springMotionEnabled = true;
    private static boolean tonalSurfacesEnabled = true;
    private static boolean wavyLoadersEnabled = true;
    private static int sheetRadiusDp = 28;

    private Material3ExpressiveHook() {
    }

    public static void installFromActivity(Activity activity) {
        if (activity == null) return;
        install(activity.getApplication(), true, true, true, true, 28);
        styleWindowBars(activity);
        attachWindowObserver(activity);
        View decor = activity.getWindow() != null ? activity.getWindow().getDecorView() : null;
        if (decor != null) applyExpressivePass(activity, decor);
    }

    public static void install(
            Application app,
            boolean floatingNav,
            boolean springMotion,
            boolean tonalSurfaces,
            boolean wavyLoaders,
            int sheetRadius
    ) {
        if (app == null || !INSTALLED.compareAndSet(false, true)) {
            return;
        }
        floatingNavEnabled = floatingNav;
        springMotionEnabled = springMotion;
        tonalSurfacesEnabled = tonalSurfaces;
        wavyLoadersEnabled = wavyLoaders;
        sheetRadiusDp = Math.max(8, Math.min(sheetRadius, 40));

        app.registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
            @Override
            public void onActivityCreated(Activity activity, Bundle savedInstanceState) {
                styleWindowBars(activity);
                attachWindowObserver(activity);
            }

            @Override
            public void onActivityResumed(Activity activity) {
                styleWindowBars(activity);
                View decor = activity.getWindow() != null ? activity.getWindow().getDecorView() : null;
                if (decor != null) {
                    applyExpressivePass(activity, decor);
                }
            }

            @Override public void onActivityStarted(Activity activity) {}
            @Override public void onActivityPaused(Activity activity) {}
            @Override public void onActivityStopped(Activity activity) {}
            @Override public void onActivitySaveInstanceState(Activity activity, Bundle outState) {}
            @Override public void onActivityDestroyed(Activity activity) {}
        });
    }

    private static void styleWindowBars(Activity activity) {
        if (!tonalSurfacesEnabled || activity == null || activity.getWindow() == null) return;
        String actName = activity.getClass().getName().toLowerCase();
        // Keep main full-screen video feed immersive black; theme secondary pages (Search, Profile, Inbox, Settings)
        boolean isFeedMain = actName.contains("mainactivity") || actName.contains("detailactivity");
        Window window = activity.getWindow();
        M3EPalette palette = M3EPalette.resolve(activity);
        if (!isFeedMain) {
            window.setStatusBarColor(palette.surface);
            window.setNavigationBarColor(palette.surface);
            if (window.getDecorView() != null) {
                window.getDecorView().setBackgroundColor(palette.surface);
            }
        }
    }

    private static void attachWindowObserver(Activity activity) {
        if (activity.getWindow() == null) return;
        final View decor = activity.getWindow().getDecorView();
        decor.getViewTreeObserver().addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListener() {
            private long lastPassMs = 0L;

            @Override
            public void onGlobalLayout() {
                long now = System.currentTimeMillis();
                if (now - lastPassMs < 180L) return;
                lastPassMs = now;
                applyExpressivePass(activity, decor);
            }
        });
    }

    private static void applyExpressivePass(Context ctx, View root) {
        if (root == null) return;
        M3EPalette palette = M3EPalette.resolve(ctx);
        traverse(ctx, root, palette, 0);
    }

    private static void traverse(Context ctx, View view, M3EPalette palette, int depth) {
        if (view == null || depth > 30) return;
        if (view instanceof SurfaceView || view instanceof TextureView) return;

        if (!STYLED_VIEWS.contains(view)) {
            styleSingleView(ctx, view, palette);
        }

        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0, count = group.getChildCount(); i < count; i++) {
                traverse(ctx, group.getChildAt(i), palette, depth + 1);
            }
        }
    }

    private static void styleSingleView(Context ctx, View view, M3EPalette palette) {
        String className = view.getClass().getName();
        String lowerClass = className.toLowerCase();
        String resName = safeResourceName(ctx, view.getId());
        String lowerRes = resName != null ? resName.toLowerCase() : "";

        // 1. M3E Wavy Loaders (Search loading, ProgressBars, TuxDualBallView, DmtLoading)
        if (wavyLoadersEnabled && isLoadingView(view, lowerClass, lowerRes)) {
            styleWavyLoader(ctx, view, palette);
            STYLED_VIEWS.add(view);
            return;
        }

        // 2. Floating M3E pill bottom navigation bar
        if (floatingNavEnabled && isBottomNavBar(view, lowerRes)) {
            styleFloatingBottomBar(ctx, view, palette);
            STYLED_VIEWS.add(view);
            return;
        }

        // 3. Bottom sheets & dialogs (comments, share sheet, menus)
        if (tonalSurfacesEnabled && isSheetContainer(lowerClass, lowerRes)) {
            GradientDrawable sheetBg = new GradientDrawable();
            sheetBg.setColor(palette.surfaceContainer);
            float r = dp(ctx, sheetRadiusDp);
            sheetBg.setCornerRadii(new float[]{r, r, r, r, 0f, 0f, 0f, 0f});
            view.setBackground(sheetBg);
            view.setClipToOutline(true);
            STYLED_VIEWS.add(view);
            return;
        }

        // 4. Full-page surfaces & app bars (Search, Profile, Inbox, Settings)
        if (tonalSurfacesEnabled && isPageSurfaceOrToolbar(lowerClass, lowerRes, view)) {
            view.setBackgroundColor(palette.surface);
            STYLED_VIEWS.add(view);
            return;
        }

        // 5. Search bar & text inputs -> M3E pill container
        if (tonalSurfacesEnabled && (view instanceof EditText || isSearchBarContainer(lowerRes))) {
            GradientDrawable inputBg = new GradientDrawable();
            inputBg.setColor(palette.surfaceContainerHigh);
            inputBg.setCornerRadius(dp(ctx, 28));
            inputBg.setStroke((int) dp(ctx, 1), palette.outlineVariant);
            view.setBackground(inputBg);
            view.setClipToOutline(true);
            STYLED_VIEWS.add(view);
            return;
        }

        // 6. Switches, Checkboxes, SeekBars -> Monet primary tint
        if (tonalSurfacesEnabled && styleMaterialControls(view, palette)) {
            STYLED_VIEWS.add(view);
            return;
        }

        // 7. Cards & search result containers -> M3E 20dp rounded tonal cards
        if (tonalSurfacesEnabled && isCardContainer(lowerClass, lowerRes, view)) {
            GradientDrawable cardBg = new GradientDrawable();
            cardBg.setColor(palette.surfaceContainerLow);
            cardBg.setCornerRadius(dp(ctx, 20));
            view.setBackground(cardBg);
            view.setClipToOutline(true);
            STYLED_VIEWS.add(view);
            return;
        }

        // 8. Buttons & TuxButton controls -> pill shape + tonal ripple + spring press
        if (view instanceof Button || lowerClass.contains("tuxbutton")) {
            if (tonalSurfacesEnabled && hasOpaqueSolidBackground(view)) {
                GradientDrawable shape = new GradientDrawable();
                shape.setColor(palette.primaryContainer);
                shape.setCornerRadius(dp(ctx, 24));
                RippleDrawable ripple = new RippleDrawable(
                        ColorStateList.valueOf(palette.ripple),
                        shape,
                        null
                );
                view.setBackground(ripple);
                if (view instanceof Button) {
                    ((Button) view).setTextColor(palette.onPrimaryContainer);
                }
            }
            if (springMotionEnabled) {
                attachSpringTouch(view);
            }
            STYLED_VIEWS.add(view);
            return;
        }

        // 9. Expressive spring press on clickable nav tabs & chips
        if (springMotionEnabled && view.isClickable() && isInteractiveTabOrChip(lowerClass, lowerRes)) {
            if (tonalSurfacesEnabled && lowerRes.contains("chip")) {
                GradientDrawable chipBg = new GradientDrawable();
                chipBg.setColor(palette.surfaceContainerHigh);
                chipBg.setCornerRadius(dp(ctx, 16));
                view.setBackground(chipBg);
            }
            attachSpringTouch(view);
            STYLED_VIEWS.add(view);
        }
    }

    private static void styleWavyLoader(Context ctx, View view, M3EPalette palette) {
        if (view instanceof ProgressBar) {
            ProgressBar pb = (ProgressBar) view;
            boolean isHorizontal = pb.getWidth() > pb.getHeight() * 2 && pb.getHeight() > 0;
            M3EWavyProgressDrawable drawable = new M3EWavyProgressDrawable(
                    ctx,
                    palette.primary,
                    palette.primaryContainer,
                    isHorizontal
            );
            if (pb.isIndeterminate()) {
                pb.setIndeterminateDrawable(drawable);
            } else {
                pb.setProgressDrawable(drawable);
            }
            drawable.start();
            return;
        }

        // TikTok custom loaders (TuxDualBallView, DmtLoadingView, search spinners):
        // hide default dual-ball canvas and draw our M3E wavy spinner as its background.
        M3EWavyProgressDrawable spinner = new M3EWavyProgressDrawable(
                ctx,
                palette.primary,
                palette.primaryContainer,
                false
        );
        view.setBackground(spinner);
        if (view instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) view;
            for (int i = 0; i < vg.getChildCount(); i++) {
                View child = vg.getChildAt(i);
                String childName = child.getClass().getName().toLowerCase();
                if (childName.contains("dualball") || childName.contains("lottie")) {
                    child.setAlpha(0f);
                }
            }
        }
        spinner.start();
    }

    private static boolean styleMaterialControls(View view, M3EPalette palette) {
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

    private static void styleFloatingBottomBar(Context ctx, View bar, M3EPalette palette) {
        ViewGroup.LayoutParams lp = bar.getLayoutParams();
        if (lp instanceof ViewGroup.MarginLayoutParams) {
            ViewGroup.MarginLayoutParams mlp = (ViewGroup.MarginLayoutParams) lp;
            int hMargin = (int) dp(ctx, 16);
            int bMargin = (int) dp(ctx, 10);
            if (mlp.leftMargin != hMargin || mlp.bottomMargin != bMargin) {
                mlp.leftMargin = hMargin;
                mlp.rightMargin = hMargin;
                mlp.bottomMargin = bMargin;
                bar.setLayoutParams(mlp);
            }
        }
        GradientDrawable pill = new GradientDrawable();
        pill.setColor(palette.surfaceContainerHigh);
        pill.setCornerRadius(dp(ctx, 32));
        pill.setStroke((int) dp(ctx, 1), palette.outlineVariant);
        bar.setBackground(pill);
        bar.setElevation(dp(ctx, 8));
        bar.setClipToOutline(true);
    }

    private static void attachSpringTouch(View view) {
        if (SPRING_ATTACHED.contains(view)) return;
        SPRING_ATTACHED.add(view);

        view.setOnTouchListener((v, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    v.animate()
                            .scaleX(0.93f)
                            .scaleY(0.93f)
                            .setDuration(110L)
                            .setInterpolator(null)
                            .start();
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    v.animate()
                            .scaleX(1.0f)
                            .scaleY(1.0f)
                            .setDuration(260L)
                            .setInterpolator(new OvershootInterpolator(2.2f))
                            .start();
                    break;
                default:
                    break;
            }
            return false;
        });
    }

    private static boolean isLoadingView(View view, String lowerClass, String lowerRes) {
        if (view instanceof ProgressBar) return true;
        return lowerClass.contains("tuxdualball")
                || lowerClass.contains("dmtloading")
                || lowerClass.contains("tuxspinner")
                || lowerRes.contains("loading_view")
                || lowerRes.contains("search_loading")
                || lowerRes.contains("double_loading");
    }

    private static boolean isBottomNavBar(View view, String lowerRes) {
        if (!(view instanceof ViewGroup)) return false;
        return (lowerRes.contains("bottom_tab")
                || lowerRes.contains("main_bottom_tab")
                || lowerRes.equals("tab_host"))
                && (view instanceof LinearLayout || view instanceof FrameLayout);
    }

    private static boolean isSheetContainer(String lowerClass, String lowerRes) {
        return lowerClass.contains("tuxsheet")
                || lowerClass.contains("bottomsheet")
                || lowerRes.contains("design_bottom_sheet")
                || lowerRes.contains("comment_sheet")
                || lowerRes.contains("share_panel");
    }

    private static boolean isPageSurfaceOrToolbar(String lowerClass, String lowerRes, View view) {
        if (!hasOpaqueSolidBackground(view)) return false;
        return lowerClass.contains("toolbar")
                || lowerClass.contains("tuxnavbar")
                || lowerRes.contains("search_container")
                || lowerRes.contains("search_result")
                || lowerRes.contains("inbox_container")
                || lowerRes.contains("profile_container")
                || lowerRes.contains("settings_container");
    }

    private static boolean isSearchBarContainer(String lowerRes) {
        return lowerRes.contains("search_bar")
                || lowerRes.contains("search_box")
                || lowerRes.contains("et_search");
    }

    private static boolean isCardContainer(String lowerClass, String lowerRes, View view) {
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

    private static boolean hasOpaqueSolidBackground(View view) {
        Drawable bg = view.getBackground();
        if (bg instanceof ColorDrawable) {
            return Color.alpha(((ColorDrawable) bg).getColor()) > 200;
        }
        return bg instanceof GradientDrawable;
    }

    private static String safeResourceName(Context ctx, int id) {
        if (id == View.NO_ID || id == 0) return null;
        try {
            return ctx.getResources().getResourceEntryName(id);
        } catch (Exception ignored) {
            return null;
        }
    }

    private static float dp(Context ctx, float value) {
        return TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                value,
                ctx.getResources().getDisplayMetrics()
        );
    }

    /**
     * Animated Material 3 Expressive wavy circular/linear loading drawable.
     */
    private static final class M3EWavyProgressDrawable extends Drawable implements Animatable {
        private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint wavePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path wavePath = new Path();
        private final boolean linear;
        private final float amplitudePx;
        private final ValueAnimator animator;
        private float phase = 0f;

        M3EWavyProgressDrawable(Context ctx, int primaryColor, int trackColor, boolean linear) {
            this.linear = linear;
            this.amplitudePx = dp(ctx, linear ? 2.5f : 2.2f);
            float stroke = dp(ctx, 3.5f);

            trackPaint.setStyle(Paint.Style.STROKE);
            trackPaint.setStrokeWidth(stroke);
            trackPaint.setStrokeCap(Paint.Cap.ROUND);
            trackPaint.setColor(trackColor);

            wavePaint.setStyle(Paint.Style.STROKE);
            wavePaint.setStrokeWidth(stroke);
            wavePaint.setStrokeCap(Paint.Cap.ROUND);
            wavePaint.setColor(primaryColor);

            animator = ValueAnimator.ofFloat(0f, (float) (Math.PI * 2.0));
            animator.setDuration(1100L);
            animator.setRepeatCount(ValueAnimator.INFINITE);
            animator.setInterpolator(new LinearInterpolator());
            animator.addUpdateListener(anim -> {
                phase = (float) anim.getAnimatedValue();
                invalidateSelf();
            });
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            if (b.isEmpty()) return;

            if (linear) {
                float cy = b.exactCenterY();
                canvas.drawLine(b.left, cy, b.right, cy, trackPaint);
                wavePath.reset();
                int steps = 48;
                float width = b.width();
                for (int i = 0; i <= steps; i++) {
                    float t = i / (float) steps;
                    float x = b.left + t * width;
                    float y = cy + (float) Math.sin(t * Math.PI * 8.0 - phase * 2.0) * amplitudePx;
                    if (i == 0) wavePath.moveTo(x, y);
                    else wavePath.lineTo(x, y);
                }
                canvas.drawPath(wavePath, wavePaint);
                return;
            }

            float cx = b.exactCenterX();
            float cy = b.exactCenterY();
            float baseRadius = Math.max(4f, Math.min(b.width(), b.height()) * 0.34f);
            canvas.drawCircle(cx, cy, baseRadius, trackPaint);

            // Draw rotating 270-degree M3E wavy arc
            wavePath.reset();
            int segments = 64;
            double sweep = Math.PI * 1.5;
            double startAngle = phase;
            for (int i = 0; i <= segments; i++) {
                double frac = i / (double) segments;
                double angle = startAngle + frac * sweep;
                double r = baseRadius + Math.sin(angle * 8.0 - phase * 2.0) * amplitudePx;
                float x = (float) (cx + Math.cos(angle) * r);
                float y = (float) (cy + Math.sin(angle) * r);
                if (i == 0) wavePath.moveTo(x, y);
                else wavePath.lineTo(x, y);
            }
            canvas.drawPath(wavePath, wavePaint);
        }

        @Override public void start() { if (!animator.isRunning()) animator.start(); }
        @Override public void stop() { if (animator.isRunning()) animator.cancel(); }
        @Override public boolean isRunning() { return animator.isRunning(); }
        @Override public void setAlpha(int alpha) { wavePaint.setAlpha(alpha); trackPaint.setAlpha(alpha); }
        @Override public void setColorFilter(ColorFilter cf) { wavePaint.setColorFilter(cf); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    /**
     * Resolves Android 12+ Material You / M3E tonal surface roles with a dark/light fallback.
     */
    private static final class M3EPalette {
        final int surface;
        final int surfaceContainerLow;
        final int surfaceContainer;
        final int surfaceContainerHigh;
        final int primary;
        final int primaryContainer;
        final int onPrimaryContainer;
        final int outlineVariant;
        final int ripple;

        private M3EPalette(
                int surface,
                int surfaceContainerLow,
                int surfaceContainer,
                int surfaceContainerHigh,
                int primary,
                int primaryContainer,
                int onPrimaryContainer,
                int outlineVariant,
                int ripple
        ) {
            this.surface = surface;
            this.surfaceContainerLow = surfaceContainerLow;
            this.surfaceContainer = surfaceContainer;
            this.surfaceContainerHigh = surfaceContainerHigh;
            this.primary = primary;
            this.primaryContainer = primaryContainer;
            this.onPrimaryContainer = onPrimaryContainer;
            this.outlineVariant = outlineVariant;
            this.ripple = ripple;
        }

        static M3EPalette resolve(Context ctx) {
            boolean night = (ctx.getResources().getConfiguration().uiMode
                    & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (night) {
                    return new M3EPalette(
                            ctx.getColor(android.R.color.system_neutral1_900),
                            ctx.getColor(android.R.color.system_neutral1_900),
                            ctx.getColor(android.R.color.system_neutral1_800),
                            ctx.getColor(android.R.color.system_neutral1_700),
                            ctx.getColor(android.R.color.system_accent1_200),
                            ctx.getColor(android.R.color.system_accent1_700),
                            ctx.getColor(android.R.color.system_accent1_100),
                            withAlpha(ctx.getColor(android.R.color.system_neutral2_600), 110),
                            withAlpha(ctx.getColor(android.R.color.system_accent1_200), 64)
                    );
                } else {
                    return new M3EPalette(
                            ctx.getColor(android.R.color.system_neutral1_10),
                            ctx.getColor(android.R.color.system_neutral1_50),
                            ctx.getColor(android.R.color.system_neutral1_100),
                            ctx.getColor(android.R.color.system_neutral1_200),
                            ctx.getColor(android.R.color.system_accent1_600),
                            ctx.getColor(android.R.color.system_accent1_100),
                            ctx.getColor(android.R.color.system_accent1_900),
                            withAlpha(ctx.getColor(android.R.color.system_neutral2_300), 140),
                            withAlpha(ctx.getColor(android.R.color.system_accent1_600), 48)
                    );
                }
            }

            return night
                    ? new M3EPalette(0xFF141218, 0xFF1D1B20, 0xFF211F26, 0xFF2B2930, 0xFFD0BCFF, 0xFF4F378B, 0xFFEADDFF, 0x44FFFFFF, 0x33D0BCFF)
                    : new M3EPalette(0xFFFEF7FF, 0xFFF7F2FA, 0xFFF3EDF7, 0xFFECE6F0, 0xFF6750A4, 0xFFEADDFF, 0xFF21005D, 0x33000000, 0x226750A4);
        }

        private static int withAlpha(int color, int alpha) {
            return (color & 0x00FFFFFF) | ((alpha & 0xFF) << 24);
        }
    }
}

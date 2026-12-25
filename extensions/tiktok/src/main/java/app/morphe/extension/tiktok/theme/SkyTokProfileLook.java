/*
 * Copyright (C) 2026
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * 1:1 port of SkyTok's CLDProfileLook.x:
 * - Tonal bio card (24dp corners, 12dp side margin, exact accent mix:
 *   dark k=0.18 base=0.11 alpha=0.92; light k=0.16 base=0.97 alpha=1.0)
 * - Pill CTA buttons (first button solid accent + white ink; secondary accent @ 16%)
 * - Counters plate (rounded accent-tinted plate wrapping Following/Followers/Likes)
 */
package app.morphe.extension.tiktok.theme;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Applies SkyTok's {@code CLDProfileLook.x} visual design to TikTok profile headers.
 */
public final class SkyTokProfileLook {

    private static final float CARD_RADIUS_DP = 24f;
    private static final float COUNTERS_RADIUS_DP = 20f;
    private static final float CARD_SIDE_MARGIN_DP = 12f;

    private static final Set<View> STYLED = Collections.newSetFromMap(new WeakHashMap<>());

    public static void tryApply(@NonNull Context ctx, @NonNull View root, int accentColor, boolean isDark) {
        if (root.getWidth() <= 0 || root.getHeight() <= 0) return;
        styleProfileContainers(ctx, root, accentColor, isDark, 0);
    }

    private static void styleProfileContainers(
            @NonNull Context ctx,
            @Nullable View view,
            int accentColor,
            boolean isDark,
            int depth
    ) {
        if (view == null || depth > 22 || view.getVisibility() != View.VISIBLE) return;

        String resName = safeResName(ctx, view.getId());
        String lowerRes = resName != null ? resName.toLowerCase() : "";

        // 1. Bio card (SkyTok CLDBioPlate: exact tonal mix + 24dp continuous corners).
        if (!STYLED.contains(view) && isBioBlock(lowerRes)) {
            GradientDrawable card = new GradientDrawable();
            card.setColor(tonalCardColor(accentColor, isDark));
            card.setCornerRadius(dp(ctx, CARD_RADIUS_DP));
            view.setBackground(card);
            view.setClipToOutline(true);
            int padH = Math.round(dp(ctx, 14f));
            int padV = Math.round(dp(ctx, 12f));
            view.setPadding(padH, padV, padH, padV);
            applySideMargin(ctx, view, CARD_SIDE_MARGIN_DP);
            STYLED.add(view);
            return;
        }

        // 2. Counters plate (Following / Followers / Likes row).
        if (!STYLED.contains(view) && isCountersRow(lowerRes)) {
            GradientDrawable plate = new GradientDrawable();
            plate.setColor(tonalCardColor(accentColor, isDark));
            plate.setCornerRadius(dp(ctx, COUNTERS_RADIUS_DP));
            view.setBackground(plate);
            view.setClipToOutline(true);
            int padV = Math.round(dp(ctx, 10f));
            int padH = Math.round(dp(ctx, 8f));
            view.setPadding(padH, padV, padH, padV);
            applySideMargin(ctx, view, CARD_SIDE_MARGIN_DP);
            STYLED.add(view);
            return;
        }

        // 3. CTA button row (Edit profile / Share / Follow): first solid accent, rest accent @ 16%.
        if (!STYLED.contains(view) && view instanceof ViewGroup && isCtaRow(lowerRes)) {
            styleCtaButtons(ctx, (ViewGroup) view, accentColor);
            STYLED.add(view);
            return;
        }

        if (view instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) view;
            for (int i = 0; i < vg.getChildCount(); i++) {
                styleProfileContainers(ctx, vg.getChildAt(i), accentColor, isDark, depth + 1);
            }
        }
    }

    private static void styleCtaButtons(@NonNull Context ctx, @NonNull ViewGroup row, int accentColor) {
        List<View> buttons = new ArrayList<>();
        for (int i = 0; i < row.getChildCount(); i++) {
            View c = row.getChildAt(i);
            if (c.getVisibility() != View.VISIBLE) continue;
            int h = c.getHeight();
            if (c.isClickable() || c instanceof Button || (h >= dp(ctx, 26f) && h <= dp(ctx, 56f))) {
                buttons.add(c);
            }
        }
        if (buttons.isEmpty()) return;

        int secondaryFill = withAlpha(accentColor, 41); // 0.16 * 255 = 41 per CLDProfileLook.x
        for (int i = 0; i < buttons.size(); i++) {
            View b = buttons.get(i);
            float h = Math.max(dp(ctx, 36f), b.getHeight());
            GradientDrawable pill = new GradientDrawable();
            pill.setCornerRadius(h / 2f);
            boolean first = (i == 0);
            pill.setColor(first ? accentColor : secondaryFill);
            b.setBackground(pill);
            b.setClipToOutline(true);
            if (first) {
                setTextWhite(b);
            }
            b.setOnTouchListener((v, event) -> {
                switch (event.getActionMasked()) {
                    case android.view.MotionEvent.ACTION_DOWN:
                        SkyTokSpring.pressDown(v);
                        break;
                    case android.view.MotionEvent.ACTION_UP:
                    case android.view.MotionEvent.ACTION_CANCEL:
                        SkyTokSpring.releaseSpring(v);
                        break;
                    default:
                        break;
                }
                return false;
            });
        }
    }

    private static void setTextWhite(@NonNull View v) {
        if (v instanceof TextView) {
            ((TextView) v).setTextColor(Color.WHITE);
            return;
        }
        if (v instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) v;
            for (int i = 0; i < vg.getChildCount(); i++) {
                setTextWhite(vg.getChildAt(i));
            }
        }
    }

    /**
     * Exact tonal mix from SkyTok's {@code CLDBioPlate}:
     * dark: k = 0.18, base = 0.11, alpha = 0.92
     * light: k = 0.16, base = 0.97, alpha = 1.0
     */
    public static int tonalCardColor(int accentColor, boolean isDark) {
        float k = isDark ? 0.18f : 0.16f;
        float base = (isDark ? 0.11f : 0.97f) * 255f;
        int r = Math.round(base + (Color.red(accentColor) - base) * k);
        int g = Math.round(base + (Color.green(accentColor) - base) * k);
        int b = Math.round(base + (Color.blue(accentColor) - base) * k);
        int a = isDark ? Math.round(0.92f * 255f) : 255;
        return Color.argb(
                a,
                Math.max(0, Math.min(255, r)),
                Math.max(0, Math.min(255, g)),
                Math.max(0, Math.min(255, b))
        );
    }

    private static void applySideMargin(@NonNull Context ctx, @NonNull View view, float marginDp) {
        ViewGroup.LayoutParams lp = view.getLayoutParams();
        if (lp instanceof ViewGroup.MarginLayoutParams) {
            ViewGroup.MarginLayoutParams mlp = (ViewGroup.MarginLayoutParams) lp;
            int m = Math.round(dp(ctx, marginDp));
            if (mlp.leftMargin != m || mlp.rightMargin != m) {
                mlp.leftMargin = m;
                mlp.rightMargin = m;
                view.setLayoutParams(mlp);
            }
        }
    }

    private static boolean isBioBlock(String lowerRes) {
        return lowerRes.contains("profile_bio")
                || lowerRes.contains("user_bio")
                || lowerRes.contains("tv_signature")
                || lowerRes.contains("bio_container");
    }

    private static boolean isCountersRow(String lowerRes) {
        return lowerRes.contains("profile_count")
                || lowerRes.contains("follow_count")
                || lowerRes.contains("header_relation")
                || lowerRes.contains("user_relation");
    }

    private static boolean isCtaRow(String lowerRes) {
        return lowerRes.contains("profile_cta")
                || lowerRes.contains("header_action")
                || lowerRes.contains("edit_profile_container")
                || lowerRes.contains("cta_container");
    }

    @Nullable
    private static String safeResName(@NonNull Context ctx, int id) {
        if (id == View.NO_ID || id == 0) return null;
        try {
            return ctx.getResources().getResourceEntryName(id);
        } catch (Exception ignored) {
            return null;
        }
    }

    private static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | ((Math.max(0, Math.min(255, alpha))) << 24);
    }

    private static float dp(@NonNull Context ctx, float value) {
        return TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value, ctx.getResources().getDisplayMetrics()
        );
    }

    private SkyTokProfileLook() {
    }
}

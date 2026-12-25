/*
 * Copyright (C) 2026
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * 1:1 port of SkyTok's CLDFeedTopTabs.x — floating Liquid Glass capsule with spring-animated
 * sliding selection pill for TikTok's top feed tabs (Following / For You / Friends / Explore / ...).
 */
package app.morphe.extension.tiktok.theme;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.text.TextPaint;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Draws SkyTok's top feed tabs capsule behind the row of tab titles with a sliding pill
 * indicator animated by {@link SkyTokSpring#DEFAULT_SPATIAL_STIFFNESS} (380) and
 * {@link SkyTokSpring#DEFAULT_SPATIAL_DAMPING} (0.8).
 */
public final class SkyTokTopTabsCapsule {

    private static final Set<String> TAB_NAMES = new HashSet<>(Arrays.asList(
            "for you", "following", "friends", "explore", "nearby", "shop", "stem", "community",
            "для вас", "подписки", "рекомендации", "друзья", "интересное", "местное", "магазин",
            "для тебе", "підписки", "рекомендації", "спільнота"
    ));

    private static final WeakHashMap<ViewGroup, CapsuleDrawable> ATTACHED = new WeakHashMap<>();

    /** Direct entry point for TikTok 48.3.3's verified top tab strip ({@code id/wi2}). */
    public static void tryApplyOnStrip(@NonNull Context ctx, @NonNull View strip) {
        if (strip.getWidth() <= 0 || strip.getHeight() <= 0) return;
        List<TextView> found = new ArrayList<>();
        collectTabLabels(strip, Integer.MAX_VALUE, found, 0);
        if (found.size() < 2) return;
        applyToLabels(ctx, found);
    }

    public static void tryApply(@NonNull Context ctx, @NonNull View root) {
        int screenH = root.getHeight();
        if (screenH <= 0) return;
        int topLimit = (int) (screenH * 0.16f);

        List<TextView> found = new ArrayList<>();
        collectTabLabels(root, topLimit, found, 0);
        if (found.size() < 2) return;
        applyToLabels(ctx, found);
    }

    private static void applyToLabels(@NonNull Context ctx, @NonNull List<TextView> found) {
        // Pick the closest shared ViewGroup parent containing >= 2 tab labels.
        ViewGroup host = findCommonRow(found);
        if (host == null) return;

        // Compute bounds of each label in host coordinates.
        List<RectF> rects = new ArrayList<>();
        RectF union = null;
        int selectedIdx = 0;
        float bestWeight = -1f;

        for (int i = 0; i < found.size(); i++) {
            TextView tv = found.get(i);
            RectF r = textRectInHost(tv, host);
            if (r.width() < 4f) continue;
            rects.add(r);
            if (union == null) union = new RectF(r);
            else union.union(r);

            float w = labelWhiteness(tv);
            if (w > bestWeight) {
                bestWeight = w;
                selectedIdx = rects.size() - 1;
            }
        }
        if (union == null || rects.size() < 2) return;

        float padX = dp(ctx, 10f);
        float edge = dp(ctx, 3f);
        float hostH = host.getHeight();
        float hostW = host.getWidth();
        if (hostH <= 0f || hostW <= 0f) return;

        // Clamp capsule strictly inside host bounds so it never clips or turns into a giant circle.
        float capTop = Math.max(dp(ctx, 2f), union.top - dp(ctx, 4f));
        float capBottom = Math.min(hostH - dp(ctx, 2f), union.bottom + dp(ctx, 4f));
        if (capBottom - capTop < dp(ctx, 28f)) {
            capTop = dp(ctx, 2f);
            capBottom = hostH - dp(ctx, 2f);
        }

        RectF capRect = new RectF(
                Math.max(dp(ctx, 2f), union.left - padX - edge),
                capTop,
                Math.min(hostW - dp(ctx, 2f), union.right + padX + edge),
                capBottom
        );
        RectF sel = rects.get(selectedIdx);
        RectF pillRect = new RectF(
                Math.max(capRect.left + edge, sel.left - padX),
                capRect.top + edge,
                Math.min(capRect.right - edge, sel.right + padX),
                capRect.bottom - edge
        );

        hideUnderlineIndicators(host, dp(ctx, 5f));

        CapsuleDrawable drawable = ATTACHED.get(host);
        if (drawable == null) {
            drawable = new CapsuleDrawable(ctx, capRect, pillRect);
            ATTACHED.put(host, drawable);
            host.setBackground(drawable);
        } else {
            drawable.update(capRect, pillRect, selectedIdx);
        }
    }

    private static void hideUnderlineIndicators(@NonNull ViewGroup host, float maxHeightPx) {
        for (int i = 0; i < host.getChildCount(); i++) {
            View c = host.getChildAt(i);
            if (!(c instanceof TextView) && c.getHeight() > 0 && c.getHeight() <= maxHeightPx
                    && c.getWidth() >= maxHeightPx * 2f) {
                c.setAlpha(0f);
            } else if (c instanceof ViewGroup) {
                hideUnderlineIndicators((ViewGroup) c, maxHeightPx);
            }
        }
    }

    private static void collectTabLabels(
            @Nullable View v,
            int topLimit,
            @NonNull List<TextView> out,
            int depth
    ) {
        if (v == null || depth > 14 || v.getVisibility() != View.VISIBLE || v.getAlpha() < 0.05f) {
            return;
        }
        int[] loc = new int[2];
        v.getLocationInWindow(loc);
        if (loc[1] > topLimit && depth > 2) return;

        if (v instanceof TextView) {
            CharSequence cs = ((TextView) v).getText();
            if (cs != null && cs.length() > 0 && cs.length() < 20) {
                String key = cs.toString().trim().toLowerCase(Locale.ROOT);
                if (TAB_NAMES.contains(key)) {
                    out.add((TextView) v);
                }
            }
            return;
        }
        if (v instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) v;
            for (int i = 0; i < vg.getChildCount(); i++) {
                collectTabLabels(vg.getChildAt(i), topLimit, out, depth + 1);
            }
        }
    }

    @Nullable
    private static ViewGroup findCommonRow(@NonNull List<TextView> labels) {
        View p0 = (View) labels.get(0).getParent();
        for (int step = 0; step < 5 && p0 instanceof ViewGroup; step++) {
            ViewGroup candidate = (ViewGroup) p0;
            int inside = 0;
            for (TextView tv : labels) {
                if (isDescendant(tv, candidate)) inside++;
            }
            if (inside >= 2) return candidate;
            if (!(p0.getParent() instanceof ViewGroup)) break;
            p0 = (View) p0.getParent();
        }
        return null;
    }

    private static boolean isDescendant(@NonNull View child, @NonNull ViewGroup ancestor) {
        View cur = child;
        while (cur.getParent() instanceof View) {
            if (cur.getParent() == ancestor) return true;
            cur = (View) cur.getParent();
        }
        return false;
    }

    private static RectF textRectInHost(@NonNull TextView tv, @NonNull ViewGroup host) {
        int[] childLoc = new int[2];
        int[] hostLoc = new int[2];
        tv.getLocationInWindow(childLoc);
        host.getLocationInWindow(hostLoc);

        float x = childLoc[0] - hostLoc[0];
        float y = childLoc[1] - hostLoc[1];
        float w = tv.getWidth();
        float h = tv.getHeight();

        CharSequence text = tv.getText();
        TextPaint tp = tv.getPaint();
        if (text != null && tp != null) {
            float measured = tp.measureText(text, 0, text.length());
            if (measured > 0f && measured < w) {
                x += (w - measured) / 2f;
                w = measured;
            }
        }
        return new RectF(x, y, x + w, y + h);
    }

    private static float labelWhiteness(@NonNull TextView tv) {
        int c = tv.getCurrentTextColor();
        float a = (Color.alpha(c) / 255f) * tv.getAlpha();
        float lum = (0.299f * Color.red(c) + 0.587f * Color.green(c) + 0.114f * Color.blue(c)) / 255f;
        return a * (0.4f + 0.6f * lum);
    }

    private static float dp(@NonNull Context ctx, float value) {
        return TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value, ctx.getResources().getDisplayMetrics()
        );
    }

    private static final class CapsuleDrawable extends Drawable {
        private final Paint capFill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint capRim = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pillFill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF capRect = new RectF();
        private final RectF pillRect = new RectF();
        private final float strokePx;
        private int lastSelected = -1;
        private ValueAnimator flowAnim;

        CapsuleDrawable(@NonNull Context ctx, @NonNull RectF cap, @NonNull RectF pill) {
            this.strokePx = Math.max(1f, dp(ctx, 0.75f));
            this.capRect.set(cap);
            this.pillRect.set(pill);

            // SkyTok Liquid Glass top capsule colors (CLDFeedTopTabs.x lines 387-395).
            capFill.setStyle(Paint.Style.FILL);
            capFill.setColor(Color.argb(130, 14, 14, 18)); // translucent dark smoked glass

            capRim.setStyle(Paint.Style.STROKE);
            capRim.setStrokeWidth(strokePx);
            capRim.setColor(Color.argb(38, 255, 255, 255)); // faint white glass edge

            pillFill.setStyle(Paint.Style.FILL);
            pillFill.setColor(Color.argb(54, 255, 255, 255)); // active glass pill (white @ ~21%)
        }

        void update(@NonNull RectF cap, @NonNull RectF targetPill, int selectedIdx) {
            capRect.set(cap);
            capRim.setShader(new LinearGradient(
                    cap.left, cap.top, cap.right, cap.bottom,
                    new int[]{Color.argb(64, 255, 255, 255), Color.argb(14, 255, 255, 255), Color.argb(36, 255, 255, 255)},
                    new float[]{0f, 0.5f, 1f},
                    Shader.TileMode.CLAMP
            ));

            if (lastSelected == -1 || selectedIdx == lastSelected) {
                lastSelected = selectedIdx;
                pillRect.set(targetPill);
                invalidateSelf();
                return;
            }
            lastSelected = selectedIdx;

            if (flowAnim != null) flowAnim.cancel();
            final float fromL = pillRect.left;
            final float fromR = pillRect.right;
            final float fromT = pillRect.top;
            final float fromB = pillRect.bottom;

            // Exact SkyTok spring parameters: stiffness = 380, damping = 0.8
            flowAnim = SkyTokSpring.animateSpring(
                    0f, 1f,
                    SkyTokSpring.DEFAULT_SPATIAL_DAMPING,
                    SkyTokSpring.DEFAULT_SPATIAL_STIFFNESS,
                    anim -> {
                        float k = (float) anim.getAnimatedValue();
                        pillRect.set(
                                fromL + (targetPill.left - fromL) * k,
                                fromT + (targetPill.top - fromT) * k,
                                fromR + (targetPill.right - fromR) * k,
                                fromB + (targetPill.bottom - fromB) * k
                        );
                        invalidateSelf();
                    }
            );
        }

        @Override
        public void draw(@NonNull Canvas canvas) {
            if (capRect.isEmpty()) return;
            float capR = capRect.height() / 2f;
            canvas.drawRoundRect(capRect, capR, capR, capFill);
            float pillR = pillRect.height() / 2f;
            canvas.drawRoundRect(pillRect, pillR, pillR, pillFill);
            canvas.drawRoundRect(capRect, capR, capR, capRim);
        }

        @Override public void setAlpha(int alpha) { capFill.setAlpha(alpha); pillFill.setAlpha(alpha); }
        @Override public void setColorFilter(@Nullable ColorFilter cf) { capFill.setColorFilter(cf); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    private SkyTokTopTabsCapsule() {
    }
}

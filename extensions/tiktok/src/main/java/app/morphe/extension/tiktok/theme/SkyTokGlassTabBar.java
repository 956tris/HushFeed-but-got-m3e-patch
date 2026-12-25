/*
 * Copyright (C) 2026
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * 1:1 port of SkyTok's CLDM3Hook.x floating Liquid Glass capsule bottom bar:
 * - Floating smoked glass capsule with diagonal specular glint + hairline rim
 * - Material Symbols (Rounded) icons from CLDTabGlyphs.h (filled on active, outlined on inactive)
 * - Sliding spring indicator lens (stiffness = 380, damping = 0.8) that follows finger drag!
 * - "+" in its own rounded pill tile inside the capsule
 */
package app.morphe.extension.tiktok.theme;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.List;
import java.util.WeakHashMap;

/**
 * Replaces the visual chrome of TikTok's bottom tab bar with SkyTok's floating Liquid Glass
 * capsule while keeping TikTok's real tab buttons clickable underneath.
 */
public final class SkyTokGlassTabBar {

    private static final WeakHashMap<ViewGroup, CapsuleOverlay> ATTACHED = new WeakHashMap<>();

    public static void attach(@NonNull Context ctx, @NonNull ViewGroup bar, int accentColor) {
        if (ATTACHED.containsKey(bar)) return;

        List<View> realTabs = findTabButtons(bar);
        if (realTabs.size() < 4) return;

        // Ensure bar itself is transparent so only our floating glass capsule renders.
        bar.setBackgroundColor(Color.TRANSPARENT);
        bar.setClipChildren(false);
        bar.setClipToPadding(false);

        // Recursively hide ALL native TikTok icons/labels/plus buttons inside the bar
        // while keeping the parent containers mounted & clickable.
        hideAllNativeVisuals(bar);

        CapsuleOverlay overlay = new CapsuleOverlay(ctx, realTabs, accentColor);
        ATTACHED.put(bar, overlay);

        // Match the actual height of TikTok's bottom bar (never taller -> zero clipping!).
        int barH = bar.getHeight() > 0 ? bar.getHeight() : (int) dp(ctx, 52f);
        int capH = Math.max((int) dp(ctx, 40f), Math.min((int) dp(ctx, 56f), barH - (int) dp(ctx, 4f)));

        if (bar instanceof FrameLayout) {
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    capH,
                    Gravity.CENTER
            );
            lp.leftMargin = (int) dp(ctx, 12f);
            lp.rightMargin = (int) dp(ctx, 12f);
            bar.addView(overlay, lp);
        } else if (bar.getParent() instanceof FrameLayout) {
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    capH,
                    Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL
            );
            lp.leftMargin = (int) dp(ctx, 12f);
            lp.rightMargin = (int) dp(ctx, 12f);
            lp.bottomMargin = Math.max(0, (barH - capH) / 2);
            ((FrameLayout) bar.getParent()).addView(overlay, lp);
        } else {
            bar.addView(overlay, new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
            ));
        }
    }

    private static void hideAllNativeVisuals(@NonNull View view) {
        if (view instanceof CapsuleOverlay) return;
        view.setBackgroundColor(Color.TRANSPARENT);
        if (view instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) view;
            for (int i = 0; i < vg.getChildCount(); i++) {
                View child = vg.getChildAt(i);
                if (child instanceof CapsuleOverlay) continue;
                child.setAlpha(0f);
                child.setBackgroundColor(Color.TRANSPARENT);
                if (child instanceof ViewGroup) {
                    hideAllNativeVisuals(child);
                }
            }
        }
    }

    private static List<View> findTabButtons(@NonNull ViewGroup bar) {
        List<View> direct = new ArrayList<>();
        for (int i = 0; i < bar.getChildCount(); i++) {
            View c = bar.getChildAt(i);
            if (c.getVisibility() == View.VISIBLE && c.getWidth() > 0) {
                direct.add(c);
            }
        }
        if (direct.size() >= 4) return direct;
        // TikTok 48.3.3's id/q7i often wraps the 5 tab buttons one level inside a container.
        for (View c : direct) {
            if (c instanceof ViewGroup) {
                List<View> nested = findTabButtons((ViewGroup) c);
                if (nested.size() >= 4) return nested;
            }
        }
        return direct;
    }

    private static float dp(@NonNull Context ctx, float value) {
        return TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value, ctx.getResources().getDisplayMetrics()
        );
    }

    private static final class CapsuleOverlay extends View {
        private final List<View> realTabs;
        private final int count;
        private final int plusIndex;
        private final int accentColor;

        private final Paint glassFill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint glassGlint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint glassRim = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint lensFill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint lensRim = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint plusFill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint iconPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        private final RectF capRect = new RectF();
        private final RectF lensRect = new RectF();
        private final float strokePx;
        private final float iconSizePx;

        private int selectedIndex = 0;
        private float lensCenterX = 0f;
        private float pressScale = 1f;
        private boolean dragging = false;
        private ValueAnimator lensAnim;
        private ValueAnimator scaleAnim;

        CapsuleOverlay(@NonNull Context ctx, @NonNull List<View> realTabs, int accentColor) {
            super(ctx);
            this.realTabs = realTabs;
            this.count = realTabs.size();
            this.plusIndex = count >= 5 ? count / 2 : -1;
            this.accentColor = accentColor;
            this.strokePx = Math.max(1f, dp(ctx, 0.9f));
            this.iconSizePx = dp(ctx, 26f);

            setClickable(true);
            setFocusable(true);

            glassFill.setStyle(Paint.Style.FILL);
            glassFill.setColor(Color.argb(156, 14, 14, 18)); // smoked Liquid Glass

            glassRim.setStyle(Paint.Style.STROKE);
            glassRim.setStrokeWidth(strokePx);

            lensFill.setStyle(Paint.Style.FILL);
            lensFill.setColor(Color.argb(58, 255, 255, 255)); // luminous glass lens

            lensRim.setStyle(Paint.Style.STROKE);
            lensRim.setStrokeWidth(Math.max(1f, dp(ctx, 0.7f)));
            lensRim.setColor(Color.argb(80, 255, 255, 255));

            plusFill.setStyle(Paint.Style.FILL);
            plusFill.setColor(Color.argb(235, 255, 255, 255));

            iconPaint.setStyle(Paint.Style.FILL);
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            float inset = strokePx / 2f;
            capRect.set(inset, inset, w - inset, h - inset);

            glassGlint.setShader(new LinearGradient(
                    0f, 0f, w * 0.7f, h,
                    new int[]{Color.argb(26, 255, 255, 255), Color.argb(6, 255, 255, 255), Color.TRANSPARENT},
                    new float[]{0f, 0.25f, 0.6f},
                    Shader.TileMode.CLAMP
            ));
            glassRim.setShader(new LinearGradient(
                    0f, 0f, w, h,
                    new int[]{Color.argb(72, 255, 255, 255), Color.argb(12, 255, 255, 255), Color.argb(38, 255, 255, 255)},
                    new float[]{0f, 0.5f, 1f},
                    Shader.TileMode.CLAMP
            ));

            lensCenterX = slotCenterX(selectedIndex);
        }

        private float slotWidth() {
            return count > 0 ? capRect.width() / count : capRect.width();
        }

        private float slotCenterX(int index) {
            float sw = slotWidth();
            return capRect.left + sw * index + sw / 2f;
        }

        private int indexAtX(float x) {
            if (count <= 0 || capRect.width() <= 0f) return 0;
            int idx = (int) ((x - capRect.left) / slotWidth());
            return Math.max(0, Math.min(count - 1, idx));
        }

        private int roleForIndex(int idx) {
            if (idx == plusIndex) return SkyTokTabIcons.ROLE_PLUS;
            if (idx == 0) return SkyTokTabIcons.ROLE_HOME;
            if (idx == count - 1) return SkyTokTabIcons.ROLE_PROFILE;
            if (idx == count - 2) return SkyTokTabIcons.ROLE_INBOX;
            return SkyTokTabIcons.ROLE_FRIENDS;
        }

        private void animateLensTo(float targetX) {
            if (lensAnim != null) lensAnim.cancel();
            final float startX = lensCenterX;
            lensAnim = SkyTokSpring.animateSpring(
                    startX, targetX,
                    SkyTokSpring.DEFAULT_SPATIAL_DAMPING,
                    SkyTokSpring.DEFAULT_SPATIAL_STIFFNESS,
                    anim -> {
                        lensCenterX = (float) anim.getAnimatedValue();
                        invalidate();
                    }
            );
        }

        private void animateScaleTo(float target) {
            if (scaleAnim != null) scaleAnim.cancel();
            final float start = pressScale;
            scaleAnim = SkyTokSpring.animateSpring(
                    start, target,
                    SkyTokSpring.FAST_SPATIAL_DAMPING,
                    SkyTokSpring.FAST_SPATIAL_STIFFNESS,
                    anim -> {
                        pressScale = (float) anim.getAnimatedValue();
                        invalidate();
                    }
            );
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            float x = event.getX();
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    dragging = true;
                    animateScaleTo(1.06f);
                    int downIdx = indexAtX(x);
                    if (downIdx != plusIndex) {
                        animateLensTo(slotCenterX(downIdx));
                    }
                    performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                    return true;

                case MotionEvent.ACTION_MOVE:
                    if (!dragging) return true;
                    float minX = slotCenterX(0);
                    float maxX = slotCenterX(count - 1);
                    lensCenterX = Math.max(minX, Math.min(maxX, x));
                    invalidate();
                    return true;

                case MotionEvent.ACTION_UP:
                    dragging = false;
                    animateScaleTo(1f);
                    int targetIdx = indexAtX(x);
                    if (targetIdx != plusIndex) {
                        selectedIndex = targetIdx;
                        animateLensTo(slotCenterX(targetIdx));
                    } else {
                        animateLensTo(slotCenterX(selectedIndex));
                    }
                    performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                    if (targetIdx >= 0 && targetIdx < realTabs.size()) {
                        realTabs.get(targetIdx).performClick();
                    }
                    return true;

                case MotionEvent.ACTION_CANCEL:
                    dragging = false;
                    animateScaleTo(1f);
                    animateLensTo(slotCenterX(selectedIndex));
                    return true;

                default:
                    return super.onTouchEvent(event);
            }
        }

        @Override
        protected void onDraw(@NonNull Canvas canvas) {
            if (capRect.isEmpty()) return;
            float r = capRect.height() / 2f;

            // 1. Smoked Liquid Glass capsule + glint
            canvas.drawRoundRect(capRect, r, r, glassFill);
            canvas.drawRoundRect(capRect, r, r, glassGlint);

            // 2. Spring-animated luminous glass pill lens strictly inside capsule bounds
            float sw = slotWidth();
            float maxLensH = Math.max(dp(getContext(), 28f), capRect.height() - dp(getContext(), 10f));
            float lensW = Math.min(sw * 0.80f, sw - dp(getContext(), 6f)) * Math.min(1.04f, pressScale);
            float lensH = Math.min(maxLensH * Math.min(1.03f, pressScale), capRect.height() - dp(getContext(), 6f));
            lensRect.set(
                    lensCenterX - lensW / 2f,
                    capRect.centerY() - lensH / 2f,
                    lensCenterX + lensW / 2f,
                    capRect.centerY() + lensH / 2f
            );
            float lr = lensH / 2f;
            canvas.drawRoundRect(lensRect, lr, lr, lensFill);
            canvas.drawRoundRect(lensRect, lr, lr, lensRim);

            // 3. Draw exact Material Symbols icons from SkyTok CLDTabGlyphs.h
            float drawnIconSize = Math.min(iconSizePx, capRect.height() * 0.50f);
            for (int i = 0; i < count; i++) {
                float cx = slotCenterX(i);
                float cy = capRect.centerY();
                int role = roleForIndex(i);
                boolean active = (i == selectedIndex);

                if (role == SkyTokTabIcons.ROLE_PLUS) {
                    float pw = Math.min(dp(getContext(), 42f), sw * 0.72f);
                    float ph = Math.min(dp(getContext(), 30f), capRect.height() - dp(getContext(), 14f));
                    RectF pr = new RectF(cx - pw / 2f, cy - ph / 2f, cx + pw / 2f, cy + ph / 2f);
                    float prR = dp(getContext(), 10f);
                    canvas.drawRoundRect(pr, prR, prR, plusFill);
                    float plusIconSize = Math.min(dp(getContext(), 20f), ph * 0.72f);
                    Path pIcon = SkyTokTabIcons.getScaled(role, true, plusIconSize);
                    iconPaint.setColor(0xFF101014);
                    canvas.save();
                    canvas.translate(cx - plusIconSize / 2f, cy - plusIconSize / 2f);
                    canvas.drawPath(pIcon, iconPaint);
                    canvas.restore();
                    continue;
                }

                Path icon = SkyTokTabIcons.getScaled(role, active, drawnIconSize);
                iconPaint.setColor(active ? accentColor : Color.argb(200, 255, 255, 255));
                canvas.save();
                canvas.translate(cx - drawnIconSize / 2f, cy - drawnIconSize / 2f);
                canvas.drawPath(icon, iconPaint);
                canvas.restore();
            }

            // 4. Specular hairline rim
            canvas.drawRoundRect(capRect, r, r, glassRim);
        }
    }

    private SkyTokGlassTabBar() {
    }
}

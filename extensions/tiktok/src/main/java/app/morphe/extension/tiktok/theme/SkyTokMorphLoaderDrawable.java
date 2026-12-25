/*
 * Copyright (C) 2026
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * 1:1 port of SkyTok's CLDMorphLoader.m — Material 3 Expressive 7-shape polar morph loader
 * (https://git.skytok.site/skytok/SkyTok, © 2025-2026 @nebeesny).
 */
package app.morphe.extension.tiktok.theme;

import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Animatable;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.view.animation.LinearInterpolator;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * Exact port of SkyTok's {@code CLDMorphLoader.m}:
 * seven closed polar curves sampled at 96 vertices that snap-morph with a spring
 * ({@code e(t) = 1 - e^(-6t) cos(8t)}), rotating 1/7th of a turn each step (0.65 s per shape):
 * <ol start="0">
 *   <li>Soft burst: {@code 0.89 + 0.11 cos(10θ)}</li>
 *   <li>Nine-sided cookie: {@code 0.91 + 0.09 cos(9θ)}</li>
 *   <li>Pentagon: smooth min-capped 5-sided polygon (cap 0.92, sharp 36)</li>
 *   <li>Pill: oval (narrow 0.56)</li>
 *   <li>Sun: {@code 0.86 + 0.14 cos(8θ)}</li>
 *   <li>Four-sided cookie: {@code 0.83 + 0.17 cos(4θ)}</li>
 *   <li>Oval: narrow 0.74</li>
 * </ol>
 */
public final class SkyTokMorphLoaderDrawable extends Drawable implements Animatable {

    private static final int SHAPE_COUNT = 7;
    private static final int POINTS = 96;
    private static final double PER_SHAPE_SEC = 0.65;
    private static final double FULL_CYCLE_SEC = PER_SHAPE_SEC * SHAPE_COUNT;
    private static final double STEP_TURN = (2.0 * Math.PI) / SHAPE_COUNT;

    // Precomputed polar radii table [shape][point] so draw() does zero trig per shape.
    private static final float[][] RADII = new float[SHAPE_COUNT][POINTS];
    private static final double[] ANGLES = new double[POINTS];

    static {
        for (int i = 0; i < POINTS; i++) {
            double a = (2.0 * Math.PI * i) / POINTS;
            ANGLES[i] = a;
            for (int s = 0; s < SHAPE_COUNT; s++) {
                RADII[s][i] = (float) reach(s, a);
            }
        }
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final ValueAnimator ticker;
    private long startMs = SystemClock.uptimeMillis();

    public SkyTokMorphLoaderDrawable(int fillColor) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(fillColor);

        ticker = ValueAnimator.ofFloat(0f, 1f);
        ticker.setDuration(1000L);
        ticker.setRepeatCount(ValueAnimator.INFINITE);
        ticker.setInterpolator(new LinearInterpolator());
        ticker.addUpdateListener(anim -> invalidateSelf());
    }

    public void setColor(int fillColor) {
        paint.setColor(fillColor);
        invalidateSelf();
    }

    private static double sided(int sides, double a) {
        double slice = (2.0 * Math.PI) / sides;
        double w = a % slice;
        if (w < 0.0) w += slice;
        double flat = Math.cos(Math.PI / sides) / Math.cos(w - slice / 2.0);
        double cap = 0.92;
        double sharp = 36.0;
        return (-Math.log(Math.exp(-sharp * flat) + Math.exp(-sharp * cap)) / sharp) / cap;
    }

    private static double oval(double narrow, double a) {
        double x = narrow * Math.cos(a);
        double y = Math.sin(a);
        return narrow / Math.sqrt(x * x + y * y);
    }

    private static double reach(int shape, double a) {
        switch (shape) {
            case 0: return 0.89 + 0.11 * Math.cos(10.0 * a); // soft burst
            case 1: return 0.91 + 0.09 * Math.cos(9.0 * a);  // cookie, nine
            case 2: return sided(5, a);                       // pentagon
            case 3: return oval(0.56, a);                     // pill
            case 4: return 0.86 + 0.14 * Math.cos(8.0 * a);  // sun
            case 5: return 0.83 + 0.17 * Math.cos(4.0 * a);  // cookie, four
            default: return oval(0.74, a);                    // oval
        }
    }

    @Override
    public void draw(@NonNull Canvas canvas) {
        Rect b = getBounds();
        if (b.isEmpty()) return;

        float radius = Math.max(6f, Math.min(b.width(), b.height()) * 0.44f);
        float cx = b.exactCenterX();
        float cy = b.exactCenterY();

        double elapsed = ((SystemClock.uptimeMillis() - startMs) / 1000.0) % FULL_CYCLE_SEC;
        double progress = elapsed / PER_SHAPE_SEC;
        int from = ((int) Math.floor(progress)) % SHAPE_COUNT;
        int to = (from + 1) % SHAPE_COUNT;
        double t = progress - Math.floor(progress);
        double e = SkyTokSpring.morphSpring(t);
        double angleOffset = (from + e) * STEP_TURN;

        float[] rFrom = RADII[from];
        float[] rTo = RADII[to];

        path.reset();
        for (int i = 0; i < POINTS; i++) {
            double k = (rFrom[i] + (rTo[i] - rFrom[i]) * e) * radius;
            double ang = ANGLES[i] + angleOffset;
            float x = (float) (cx + k * Math.cos(ang));
            float y = (float) (cy + k * Math.sin(ang));
            if (i == 0) path.moveTo(x, y);
            else path.lineTo(x, y);
        }
        path.close();
        canvas.drawPath(path, paint);
    }

    @Override
    public void start() {
        startMs = SystemClock.uptimeMillis();
        if (!ticker.isRunning()) ticker.start();
    }

    @Override
    public void stop() {
        if (ticker.isRunning()) ticker.cancel();
    }

    @Override public boolean isRunning() { return ticker.isRunning(); }
    @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
    @Override public void setColorFilter(@Nullable ColorFilter cf) { paint.setColorFilter(cf); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}

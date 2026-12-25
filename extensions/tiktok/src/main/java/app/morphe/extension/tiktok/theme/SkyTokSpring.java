/*
 * Copyright (C) 2026
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * 1:1 port of SkyTok's CLDM3Motion.m spring & easing physics
 * (https://git.skytok.site/skytok/SkyTok, © 2025-2026 @nebeesny).
 */
package app.morphe.extension.tiktok.theme;

import android.animation.ValueAnimator;
import android.view.View;
import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;

/**
 * Exact spring & curve definitions from SkyTok's {@code CLDM3Motion.m}.
 */
public final class SkyTokSpring {

    /** Fast spatial spring: dampingRatio 0.6, stiffness 800, mass 1. */
    public static final float FAST_SPATIAL_DAMPING = 0.6f;
    public static final float FAST_SPATIAL_STIFFNESS = 800f;

    /** Default spatial spring: dampingRatio 0.8, stiffness 380, mass 1 (tab indicator, lens). */
    public static final float DEFAULT_SPATIAL_DAMPING = 0.8f;
    public static final float DEFAULT_SPATIAL_STIFFNESS = 380f;

    /** Slow spatial spring: dampingRatio 0.8, stiffness 200, mass 1. */
    public static final float SLOW_SPATIAL_DAMPING = 0.8f;
    public static final float SLOW_SPATIAL_STIFFNESS = 200f;

    /** Standard Material 3 / SkyTok cubic Bézier curves (from kCurves in CLDM3Motion.m). */
    public static final Interpolator EASE_OUT_QUART = new PathInterpolator(0.25f, 1f, 0.5f, 1f);
    public static final Interpolator EMPHASIZED_ACCEL = new PathInterpolator(0.3f, 0f, 0.8f, 0.15f);
    public static final Interpolator STANDARD = new PathInterpolator(0.4f, 0f, 0.2f, 1f);
    public static final Interpolator EMPHASIZED_DECEL = new PathInterpolator(0.05f, 0.7f, 0.1f, 1f);
    public static final Interpolator STANDARD_DECEL = new PathInterpolator(0.2f, 0f, 0f, 1f);
    public static final Interpolator STANDARD_ACCEL = new PathInterpolator(0.4f, 0f, 1f, 1f);

    /**
     * Exact analytical step response of a damped harmonic oscillator (mass = 1).
     * Mirrors {@code UISpringTimingParameters} used throughout SkyTok.
     */
    public static float solve(float dampingRatio, float stiffness, float timeSec) {
        if (timeSec <= 0f) return 0f;
        double omega0 = Math.sqrt(stiffness);
        double zeta = dampingRatio;
        if (zeta < 1.0) {
            double omegaD = omega0 * Math.sqrt(1.0 - zeta * zeta);
            double env = Math.exp(-zeta * omega0 * timeSec);
            double val = 1.0 - env * (Math.cos(omegaD * timeSec)
                    + (zeta * omega0 / omegaD) * Math.sin(omegaD * timeSec));
            return (float) val;
        } else if (Math.abs(zeta - 1.0) < 1e-4) {
            double env = Math.exp(-omega0 * timeSec);
            return (float) (1.0 - env * (1.0 + omega0 * timeSec));
        } else {
            double s = Math.sqrt(zeta * zeta - 1.0);
            double r1 = -omega0 * (zeta - s);
            double r2 = -omega0 * (zeta + s);
            double a = r2 / (r2 - r1);
            double b = -r1 / (r2 - r1);
            return (float) (1.0 - a * Math.exp(r1 * timeSec) - b * Math.exp(r2 * timeSec));
        }
    }

    /** Exact SkyTok CLDMorphLoader snap-spring curve: {@code 1 - e^(-6t) * cos(8t)}. */
    public static double morphSpring(double t) {
        if (t <= 0.0) return 0.0;
        return 1.0 - Math.exp(-6.0 * t) * Math.cos(8.0 * t);
    }

    /** Approximate settling duration (ms) for the given spring (within ~0.2% of target). */
    public static long settlingDurationMs(float dampingRatio, float stiffness) {
        double omega0 = Math.sqrt(stiffness);
        double decay = Math.max(0.05, dampingRatio * omega0);
        return Math.round(Math.min(1200.0, Math.max(220.0, (6.2 / decay) * 1000.0)));
    }

    /** Returns an Interpolator following the exact damped spring curve. */
    public static Interpolator interpolator(float dampingRatio, float stiffness) {
        final float durationSec = settlingDurationMs(dampingRatio, stiffness) / 1000f;
        return input -> {
            if (input <= 0f) return 0f;
            if (input >= 1f) return 1f;
            return solve(dampingRatio, stiffness, input * durationSec);
        };
    }

    /**
     * Animates {@code view} press scale down with SkyTok fast spatial feel, and springs back on
     * release using the exact damped harmonic oscillator.
     */
    public static void pressDown(View view) {
        view.animate()
                .scaleX(0.92f)
                .scaleY(0.92f)
                .setDuration(110L)
                .setInterpolator(EMPHASIZED_DECEL)
                .start();
    }

    public static void releaseSpring(View view) {
        long ms = settlingDurationMs(FAST_SPATIAL_DAMPING, FAST_SPATIAL_STIFFNESS);
        view.animate()
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(ms)
                .setInterpolator(interpolator(FAST_SPATIAL_DAMPING, FAST_SPATIAL_STIFFNESS))
                .start();
    }

    public static ValueAnimator animateSpring(
            float from,
            float to,
            float dampingRatio,
            float stiffness,
            ValueAnimator.AnimatorUpdateListener listener
    ) {
        long durationMs = settlingDurationMs(dampingRatio, stiffness);
        ValueAnimator anim = ValueAnimator.ofFloat(from, to);
        anim.setDuration(durationMs);
        anim.setInterpolator(interpolator(dampingRatio, stiffness));
        anim.addUpdateListener(listener);
        anim.start();
        return anim;
    }

    private SkyTokSpring() {
    }
}

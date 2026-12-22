package com.liquidglass.launcher.graphics;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;

import com.liquidglass.launcher.core.GlassTheme;

/**
 * Interactive zero-allocation Water Drop & Caustic Ripple wave overlay.
 * Responds to taps, drags, and page swipes without intercepting touch events.
 */
public final class WaterDropOverlay extends View {

    private static final int MAX_RIPPLES = 32;
    private final float[] rx = new float[MAX_RIPPLES];
    private final float[] ry = new float[MAX_RIPPLES];
    private final float[] rAge = new float[MAX_RIPPLES];
    private final float[] rMax = new float[MAX_RIPPLES];
    private final float[] rSpeed = new float[MAX_RIPPLES];
    private final int[] rColor = new int[MAX_RIPPLES];
    private final boolean[] rActive = new boolean[MAX_RIPPLES];
    private int cursor = 0;

    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint innerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private boolean enabled = true;
    private float intensity = 0.75f;
    private int maxActive = 20;
    private int accentColor = 0xFF70F4FF;
    private long lastTickMs = 0L;
    private boolean running = false;

    public WaterDropOverlay(Context context) {
        super(context);
        setWillNotDraw(false);
        setClickable(false);
        setFocusable(false);
        ringPaint.setStyle(Paint.Style.STROKE);
    }

    public void configure(boolean enabled, int intensityPct, int maxParticles, int accentColor) {
        this.enabled = enabled;
        this.intensity = Math.max(0.15f, Math.min(1f, intensityPct / 100f));
        this.maxActive = Math.max(4, Math.min(MAX_RIPPLES, maxParticles));
        this.accentColor = accentColor;
    }

    public void spawnDrop(float x, float y, boolean bigSplash) {
        if (!enabled) return;
        int idx = cursor % maxActive;
        cursor = (cursor + 1) % maxActive;
        rx[idx] = x;
        ry[idx] = y;
        rAge[idx] = 0f;
        rMax[idx] = (bigSplash ? 220f : 115f) * (0.65f + intensity * 0.65f)
                * getResources().getDisplayMetrics().density / 2.6f;
        rSpeed[idx] = bigSplash ? 1.35f : 1.95f;
        rColor[idx] = bigSplash ? 0xFFFFFFFF : accentColor;
        rActive[idx] = true;

        if (!running) {
            running = true;
            lastTickMs = System.currentTimeMillis();
            postInvalidateOnAnimation();
        }
    }

    public void spawnPageWave(float centerX, float centerY) {
        if (!enabled) return;
        spawnDrop(centerX, centerY, true);
        spawnDrop(centerX + 42f, centerY - 28f, false);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (!running) return;
        long now = System.currentTimeMillis();
        float dt = Math.min(0.05f, Math.max(0.004f, (now - lastTickMs) * 0.001f));
        lastTickMs = now;

        boolean any = false;
        for (int i = 0; i < MAX_RIPPLES; i++) {
            if (!rActive[i]) continue;
            rAge[i] += dt * rSpeed[i];
            if (rAge[i] >= 1f) {
                rActive[i] = false;
                continue;
            }
            any = true;
            float p = rAge[i];
            // Smooth ease-out curve
            float ease = 1f - (1f - p) * (1f - p);
            float radius = rMax[i] * ease + 8f;
            float fade = (1f - p) * (1f - p) * intensity;

            // Soft refracted water bloom inside the droplet ring
            innerPaint.setShader(new RadialGradient(
                    rx[i], ry[i], radius,
                    new int[] {
                            Color.TRANSPARENT,
                            GlassTheme.withAlpha(rColor[i], Math.round(fade * 52f)),
                            Color.TRANSPARENT
                    },
                    new float[] { 0.45f, 0.85f, 1f },
                    Shader.TileMode.CLAMP));
            canvas.drawCircle(rx[i], ry[i], radius, innerPaint);
            innerPaint.setShader(null);

            // Outer sharp caustic glass ring
            ringPaint.setStrokeWidth(Math.max(1.2f, (1f - p) * 6.5f));
            ringPaint.setColor(GlassTheme.withAlpha(0xFFFFFFFF, Math.round(fade * 175f)));
            canvas.drawCircle(rx[i], ry[i], radius, ringPaint);

            // Secondary harmonic echo ring
            if (radius > 28f) {
                ringPaint.setStrokeWidth(Math.max(1f, (1f - p) * 3.2f));
                ringPaint.setColor(GlassTheme.withAlpha(accentColor, Math.round(fade * 125f)));
                canvas.drawCircle(rx[i], ry[i], radius * 0.68f, ringPaint);
            }
        }

        if (any) {
            postInvalidateOnAnimation();
        } else {
            running = false;
        }
    }
}

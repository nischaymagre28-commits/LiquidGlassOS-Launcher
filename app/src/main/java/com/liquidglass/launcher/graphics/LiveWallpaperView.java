package com.liquidglass.launcher.graphics;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.Handler;
import android.os.Looper;
import android.view.View;

import com.liquidglass.launcher.core.GlassTheme;
import com.liquidglass.launcher.core.PrefsManager;

import java.io.File;

/**
 * Hardware-accelerated Live Wallpaper & Depth Parallax engine.
 * Used across Home Screen, Lock Screen, DreamService, and the official System WallpaperService
 * so the wallpaper and Depth Clock match seamlessly everywhere!
 */
public final class LiveWallpaperView extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF dstRect = new RectF();
    private final Handler handler = new Handler(Looper.getMainLooper());

    private int wallpaperId = PrefsManager.WALLPAPER_AURORA;
    private String customPath = "";
    private Bitmap customBitmap = null;
    private int frameDelayMs = 20;
    private boolean animate = true;
    private boolean drawDepthForeground = true;
    private float scrollOffset = 0f; // 0..1 page parallax
    private float tiltX = 0f;
    private float tiltY = 0f;
    private long startMs = System.currentTimeMillis();

    private final Runnable frameTick = new Runnable() {
        @Override
        public void run() {
            if (animate && isAttachedToWindow() && getVisibility() == VISIBLE) {
                invalidate();
                handler.postDelayed(this, frameDelayMs);
            }
        }
    };

    public LiveWallpaperView(Context context) {
        super(context);
        rimPaint.setStyle(Paint.Style.STROKE);
    }

    public void applyConfig(PrefsManager prefs, int frameDelayMs) {
        this.wallpaperId = prefs.getWallpaperId();
        this.frameDelayMs = Math.max(16, frameDelayMs);
        String p = prefs.getCustomWallpaperPath();
        if (wallpaperId == PrefsManager.WALLPAPER_CUSTOM && p != null && !p.equals(customPath)) {
            loadCustomBitmap(p);
        }
        invalidate();
    }

    public void setScrollOffset(float offset) {
        this.scrollOffset = offset;
    }

    public void setTilt(float tx, float ty) {
        this.tiltX = tx;
        this.tiltY = ty;
    }

    public void setAnimating(boolean enabled) {
        this.animate = enabled;
        handler.removeCallbacks(frameTick);
        if (enabled && isAttachedToWindow()) {
            handler.post(frameTick);
        }
    }

    public void setDrawDepthForeground(boolean show) {
        this.drawDepthForeground = show;
        invalidate();
    }

    private void loadCustomBitmap(String p) {
        customPath = p;
        customBitmap = null;
        if (p == null || p.isEmpty()) return;
        File f = new File(p);
        if (!f.exists()) return;
        try {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(p, opts);
            int sample = 1;
            int maxDim = Math.max(opts.outWidth, opts.outHeight);
            while (maxDim / sample > 1800) sample *= 2;
            opts.inJustDecodeBounds = false;
            opts.inSampleSize = sample;
            customBitmap = BitmapFactory.decodeFile(p, opts);
        } catch (Throwable ignored) {}
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (animate) handler.post(frameTick);
    }

    @Override
    protected void onDetachedFromWindow() {
        handler.removeCallbacks(frameTick);
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float t = (System.currentTimeMillis() - startMs) * 0.001f;
        drawScene(canvas, getWidth(), getHeight(), t, scrollOffset, tiltX, tiltY,
                wallpaperId, customBitmap, drawDepthForeground, paint, rimPaint, path, dstRect);
    }

    /**
     * Static shared renderer so WallpaperService, DreamService, Home, and Lock Screen match pixel-for-pixel.
     */
    public static void drawScene(Canvas canvas, int w, int h, float t,
                                 float scroll, float tx, float ty,
                                 int wpId, Bitmap customBmp, boolean showDepthFg,
                                 Paint p, Paint rimP, Path path, RectF rect) {
        if (w <= 0 || h <= 0) return;

        float px = tx * w * 0.045f + (scroll - 0.5f) * w * -0.06f;
        float py = ty * h * 0.025f;

        if (wpId == PrefsManager.WALLPAPER_CUSTOM && customBmp != null && !customBmp.isRecycled()) {
            // Draw center-cropped custom wallpaper with subtle parallax drift
            float bw = customBmp.getWidth();
            float bh = customBmp.getHeight();
            float scale = Math.max((float) w / bw, (float) h / bh) * 1.12f;
            float dw = bw * scale;
            float dh = bh * scale;
            float left = (w - dw) * 0.5f + px * 0.7f;
            float top = (h - dh) * 0.5f + py * 0.7f;
            rect.set(left, top, left + dw, top + dh);
            p.setFilterBitmap(true);
            p.setAlpha(255);
            canvas.drawBitmap(customBmp, null, rect, p);

            // Subtle ambient breathing glass overlay
            p.setShader(new RadialGradient(
                    w * (0.5f + 0.18f * (float) Math.sin(t * 0.4)),
                    h * 0.25f,
                    w * 0.85f,
                    0x26FFFFFF, 0x00000000, Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, w, h, p);
            p.setShader(null);
            return;
        }

        switch (wpId) {
            case PrefsManager.WALLPAPER_OCEAN:
                drawOceanGlass(canvas, w, h, t, px, py, p, rimP);
                break;
            case PrefsManager.WALLPAPER_RAINDROP:
                drawRaindropsGlass(canvas, w, h, t, px, py, p, rimP);
                break;
            case PrefsManager.WALLPAPER_NEBULA:
                drawCosmicNebula(canvas, w, h, t, px, py, p);
                break;
            case PrefsManager.WALLPAPER_PEAKS:
                drawEmeraldDepthPeaks(canvas, w, h, t, px, py, showDepthFg, p, path);
                break;
            case PrefsManager.WALLPAPER_DUNES:
                drawSunsetDepthDunes(canvas, w, h, t, px, py, showDepthFg, p, path);
                break;
            case PrefsManager.WALLPAPER_AURORA:
            default:
                drawAuroraOrbs(canvas, w, h, t, px, py, p, rimP);
                break;
        }
    }

    private static void drawAuroraOrbs(Canvas c, int w, int h, float t, float px, float py, Paint p, Paint rimP) {
        p.setShader(new LinearGradient(0, 0, w, h,
                new int[] { 0xFF0A1428, 0xFF16274F, 0xFF281948, 0xFF0C182A },
                new float[] { 0f, 0.36f, 0.72f, 1f },
                Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);

        // Flowing liquid aurora orbs
        drawGlowOrb(c, w * (0.25f + 0.14f * (float) Math.sin(t * 0.42)) + px * 0.9f,
                h * (0.26f + 0.08f * (float) Math.cos(t * 0.35)) + py * 0.8f,
                w * 0.56f, 0xAA3FF2FF, p);
        drawGlowOrb(c, w * (0.82f + 0.12f * (float) Math.cos(t * 0.38)) + px * 1.1f,
                h * (0.46f + 0.10f * (float) Math.sin(t * 0.29)) + py * 0.9f,
                w * 0.62f, 0x99B46BFF, p);
        drawGlowOrb(c, w * (0.34f + 0.15f * (float) Math.sin(t * 0.31 + 1.4f)) - px * 0.7f,
                h * (0.78f + 0.08f * (float) Math.cos(t * 0.41)) - py * 0.5f,
                w * 0.54f, 0x88FF64B8, p);
        drawGlowOrb(c, w * (0.72f + 0.09f * (float) Math.cos(t * 0.52)) + px * 0.5f,
                h * (0.16f + 0.05f * (float) Math.sin(t * 0.44)) + py * 0.6f,
                w * 0.38f, 0x774DFFB8, p);

        // Floating liquid glass micro-spheres (depth illusion)
        drawGlassBubble(c, w * 0.18f + px * 1.4f, h * (0.58f + 0.025f * (float) Math.sin(t * 0.9f)) + py * 1.2f, w * 0.095f, p, rimP);
        drawGlassBubble(c, w * 0.84f + px * 1.6f, h * (0.28f + 0.03f * (float) Math.cos(t * 0.7f)) + py * 1.3f, w * 0.072f, p, rimP);
        drawGlassBubble(c, w * 0.66f - px * 1.2f, h * (0.74f + 0.02f * (float) Math.sin(t * 0.8f + 2f)) + py, w * 0.058f, p, rimP);
    }

    private static void drawOceanGlass(Canvas c, int w, int h, float t, float px, float py, Paint p, Paint rimP) {
        p.setShader(new LinearGradient(0, 0, 0, h,
                new int[] { 0xFF031B32, 0xFF06446E, 0xFF086C8C, 0xFF052B4A },
                new float[] { 0f, 0.38f, 0.72f, 1f },
                Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);

        drawGlowOrb(c, w * 0.5f + px, h * 0.22f + py * 0.7f, w * 0.72f, 0x994CEBFF, p);
        drawGlowOrb(c, w * 0.2f - px * 0.6f, h * 0.65f + py, w * 0.55f, 0x771EE0FF, p);
        drawGlowOrb(c, w * 0.82f + px * 0.8f, h * 0.82f - py * 0.4f, w * 0.52f, 0x6640FFC8, p);

        // Expanding animated caustic water rings
        p.setShader(null);
        rimP.setStyle(Paint.Style.STROKE);
        for (int i = 0; i < 4; i++) {
            float phase = (t * 0.24f + i * 0.25f) % 1f;
            float rad = phase * Math.max(w, h) * 0.55f;
            int alpha = Math.round((1f - phase) * 85f);
            rimP.setStrokeWidth((1f - phase) * 6f + 1.5f);
            rimP.setColor(GlassTheme.withAlpha(0xFF8FF8FF, alpha));
            c.drawCircle(w * 0.5f + px * 0.9f, h * 0.42f + py * 0.8f, rad, rimP);
        }

        // Rising glass bubbles
        for (int i = 0; i < 7; i++) {
            float prog = (t * (0.06f + (i % 3) * 0.02f) + i * 0.145f) % 1f;
            float bx = w * (0.12f + (i * 0.13f)) + (float) Math.sin(t + i) * 18f + px * 1.1f;
            float by = h * (1.05f - prog * 1.12f);
            float br = w * (0.018f + (i % 3) * 0.016f);
            drawGlassBubble(c, bx, by, br, p, rimP);
        }
    }

    private static void drawRaindropsGlass(Canvas c, int w, int h, float t, float px, float py, Paint p, Paint rimP) {
        p.setShader(new LinearGradient(0, 0, w, h,
                new int[] { 0xFF0E1726, 0xFF1F2F48, 0xFF283754, 0xFF0C1220 },
                new float[] { 0f, 0.35f, 0.7f, 1f },
                Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);

        // Soft out-of-focus city bokeh lights behind rainy glass
        drawGlowOrb(c, w * 0.22f + px * 0.6f, h * 0.24f + py * 0.5f, w * 0.42f, 0x558AC6FF, p);
        drawGlowOrb(c, w * 0.78f + px * 0.5f, h * 0.38f + py * 0.5f, w * 0.48f, 0x55FFA86B, p);
        drawGlowOrb(c, w * 0.32f - px * 0.4f, h * 0.66f + py * 0.4f, w * 0.38f, 0x44FF6CA8, p);
        drawGlowOrb(c, w * 0.72f + px * 0.4f, h * 0.80f - py * 0.3f, w * 0.44f, 0x4464F2FF, p);

        // Falling glass raindrop streaks
        p.setShader(null);
        for (int i = 0; i < 16; i++) {
            float speed = 0.09f + (i % 4) * 0.04f;
            float prog = (t * speed + i * 0.173f) % 1f;
            float x = w * (((i * 37) % 100) / 100f) + px * 1.1f;
            float y = prog * (h + 120f) - 60f;
            float len = 26f + (i % 3) * 18f;
            p.setShader(new LinearGradient(x, y - len, x, y, 0x00FFFFFF, 0x77D4E8FF, Shader.TileMode.CLAMP));
            p.setStrokeWidth(2.6f);
            c.drawLine(x, y - len, x, y, p);
            p.setShader(null);
            drawGlassBubble(c, x, y, 6f + (i % 4) * 3.5f, p, rimP);
        }
    }

    private static void drawCosmicNebula(Canvas c, int w, int h, float t, float px, float py, Paint p) {
        p.setShader(new LinearGradient(0, 0, w, h,
                new int[] { 0xFF060414, 0xFF150A2F, 0xFF0D1438, 0xFF05040E },
                new float[] { 0f, 0.38f, 0.72f, 1f },
                Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);

        drawGlowOrb(c, w * (0.3f + 0.1f * (float) Math.sin(t * 0.25)) + px,
                h * 0.30f + py * 0.8f, w * 0.62f, 0xAA9A4DFF, p);
        drawGlowOrb(c, w * (0.76f + 0.09f * (float) Math.cos(t * 0.31)) + px * 1.2f,
                h * 0.56f + py, w * 0.58f, 0x9935D6FF, p);
        drawGlowOrb(c, w * 0.44f - px * 0.8f, h * 0.82f - py * 0.5f, w * 0.48f, 0x88FF4DC4, p);

        // Twinkling prism stars
        p.setShader(null);
        for (int i = 0; i < 36; i++) {
            float sx = w * (((i * 73 + 11) % 100) / 100f) + px * (0.2f + (i % 3) * 0.2f);
            float sy = h * (((i * 41 + 7) % 100) / 100f) + py * 0.3f;
            float twinkle = 0.45f + 0.55f * (float) Math.sin(t * (1.2f + (i % 5) * 0.4f) + i);
            p.setColor(GlassTheme.withAlpha(i % 3 == 0 ? 0xFFA2F8FF : 0xFFFFFFFF, Math.round(twinkle * 210f)));
            c.drawCircle(sx, sy, 1.8f + (i % 3) * 1.1f, p);
        }
    }

    private static void drawEmeraldDepthPeaks(Canvas c, int w, int h, float t, float px, float py,
                                              boolean showFg, Paint p, Path path) {
        p.setShader(new LinearGradient(0, 0, 0, h,
                new int[] { 0xFF041C1A, 0xFF0B423B, 0xFF157A66, 0xFF0B2E29 },
                new float[] { 0f, 0.38f, 0.65f, 1f },
                Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);

        // Glowing glass moon orb behind peaks
        drawGlowOrb(c, w * 0.52f + px * 0.4f, h * 0.24f + py * 0.4f, w * 0.45f, 0x889EFFDD, p);
        p.setShader(null);
        p.setColor(0xD8EAFFF7);
        c.drawCircle(w * 0.52f + px * 0.4f, h * 0.24f + py * 0.4f, w * 0.14f, p);

        // Soft drifting mist
        drawGlowOrb(c, w * (0.28f + 0.18f * (float) Math.sin(t * 0.18)) + px * 0.7f,
                h * 0.46f + py * 0.5f, w * 0.65f, 0x4468FFC4, p);

        // Far mountain ridge
        drawRidge(c, w, h, 0.50f, 0.12f, 0.62f, px * 0.65f, py * 0.55f, 0xFF0D463D, 0xFF072B26, p, path);
        // Mid crystal ridge
        if (showFg) {
            drawRidge(c, w, h, 0.59f, 0.14f, 0.32f, px * 1.1f, py * 0.85f, 0xFF09312C, 0xFF051C1B, p, path);
            drawRidge(c, w, h, 0.72f, 0.10f, 0.74f, px * 1.5f, py * 1.1f, 0xFF051F1E, 0xFF021112, p, path);
        }
    }

    private static void drawSunsetDepthDunes(Canvas c, int w, int h, float t, float px, float py,
                                             boolean showFg, Paint p, Path path) {
        p.setShader(new LinearGradient(0, 0, 0, h,
                new int[] { 0xFF1A0F28, 0xFF5D264C, 0xFFCC5B55, 0xFFFFAE62 },
                new float[] { 0f, 0.34f, 0.62f, 1f },
                Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);

        // Liquid amber sun
        float sunY = h * (0.31f + 0.015f * (float) Math.sin(t * 0.4f)) + py * 0.4f;
        drawGlowOrb(c, w * 0.5f + px * 0.4f, sunY, w * 0.56f, 0xAAFFD284, p);
        p.setShader(new LinearGradient(w * 0.5f, sunY - w * 0.17f, w * 0.5f, sunY + w * 0.17f,
                0xFFFFFFFF, 0xFFFFA552, Shader.TileMode.CLAMP));
        c.drawCircle(w * 0.5f + px * 0.4f, sunY, w * 0.16f, p);

        // Layered glass dunes (creates striking depth behind Clock!)
        drawDune(c, w, h, 0.54f, 0.07f, px * 0.6f, py * 0.5f, 0xFFD96452, 0xFF7B2B44, p, path);
        if (showFg) {
            drawDune(c, w, h, 0.66f, 0.09f, px * 1.1f, py * 0.85f, 0xFF8C2D49, 0xFF3E1330, p, path);
            drawDune(c, w, h, 0.78f, 0.06f, px * 1.5f, py * 1.1f, 0xFF441634, 0xFF17081C, p, path);
        }
    }

    private static void drawRidge(Canvas c, int w, int h, float basePct, float ampPct, float peakXPct,
                                  float px, float py, int topCol, int botCol, Paint p, Path path) {
        path.reset();
        float by = h * basePct + py;
        path.moveTo(-w * 0.15f + px, h + 40f);
        path.lineTo(-w * 0.15f + px, by + h * 0.05f);
        path.lineTo(w * (peakXPct - 0.34f) + px, by - h * (ampPct * 0.65f));
        path.lineTo(w * peakXPct + px, by - h * ampPct);
        path.lineTo(w * (peakXPct + 0.32f) + px, by - h * (ampPct * 0.48f));
        path.lineTo(w * 1.15f + px, by + h * 0.06f);
        path.lineTo(w * 1.15f + px, h + 40f);
        path.close();
        p.setShader(new LinearGradient(0, by - h * ampPct, 0, h, topCol, botCol, Shader.TileMode.CLAMP));
        c.drawPath(path, p);
        p.setShader(null);
    }

    private static void drawDune(Canvas c, int w, int h, float basePct, float ampPct,
                                 float px, float py, int topCol, int botCol, Paint p, Path path) {
        path.reset();
        float by = h * basePct + py;
        path.moveTo(-w * 0.15f + px, h + 40f);
        path.lineTo(-w * 0.15f + px, by);
        path.cubicTo(
                w * 0.28f + px, by - h * ampPct,
                w * 0.66f + px, by + h * ampPct * 0.8f,
                w * 1.15f + px, by - h * ampPct * 0.45f);
        path.lineTo(w * 1.15f + px, h + 40f);
        path.close();
        p.setShader(new LinearGradient(0, by - h * ampPct, 0, h, topCol, botCol, Shader.TileMode.CLAMP));
        c.drawPath(path, p);
        p.setShader(null);
    }

    private static void drawGlowOrb(Canvas c, float cx, float cy, float r, int color, Paint p) {
        p.setShader(new RadialGradient(cx, cy, r, color, Color.TRANSPARENT, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, r, p);
        p.setShader(null);
    }

    private static void drawGlassBubble(Canvas c, float cx, float cy, float r, Paint p, Paint rimP) {
        p.setShader(new RadialGradient(cx - r * 0.3f, cy - r * 0.3f, r * 1.1f,
                0x55FFFFFF, 0x0AFFFFFF, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, r, p);
        p.setShader(null);

        rimP.setStyle(Paint.Style.STROKE);
        rimP.setStrokeWidth(Math.max(1.2f, r * 0.06f));
        rimP.setColor(0x88FFFFFF);
        c.drawCircle(cx, cy, r, rimP);

        p.setColor(0xCCFFFFFF);
        c.drawCircle(cx - r * 0.32f, cy - r * 0.34f, r * 0.18f, p);
    }
}

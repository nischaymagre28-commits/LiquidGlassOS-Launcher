package com.liquidglass.launcher.graphics;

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
import android.graphics.drawable.Drawable;

import com.liquidglass.launcher.core.GlassTheme;

/**
 * Reusable zero-allocation Liquid Glass Drawable with translucent frosted fill,
 * curved specular sheen, caustic bottom glow, and multi-stop glass rim stroke.
 */
public final class GlassDrawable extends Drawable {

    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sheenPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint causticPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final RectF sheenRect = new RectF();
    private final Path clipPath = new Path();

    private GlassTheme theme;
    private float cornerRadiusPx;
    private float opacityScale = 1f;
    private int accentOverride = 0;
    private boolean drawShadow = false;
    private float strokeWidthPx = 2.2f;
    private int lastW = -1, lastH = -1;

    public GlassDrawable(GlassTheme theme, float cornerRadiusPx) {
        this.theme = theme;
        this.cornerRadiusPx = cornerRadiusPx;
        rimPaint.setStyle(Paint.Style.STROKE);
        rimPaint.setStrokeWidth(strokeWidthPx);
    }

    public GlassDrawable setOpacityScale(float scale) {
        this.opacityScale = scale;
        this.lastW = -1;
        invalidateSelf();
        return this;
    }

    public GlassDrawable setAccentOverride(int color) {
        this.accentOverride = color;
        this.lastW = -1;
        invalidateSelf();
        return this;
    }

    public GlassDrawable setStrokeWidth(float px) {
        this.strokeWidthPx = px;
        rimPaint.setStrokeWidth(px);
        invalidateSelf();
        return this;
    }

    public GlassDrawable setShadow(boolean enabled) {
        this.drawShadow = enabled;
        invalidateSelf();
        return this;
    }

    public void updateTheme(GlassTheme newTheme) {
        this.theme = newTheme;
        this.lastW = -1;
        invalidateSelf();
    }

    private void rebuildShaders(int w, int h) {
        if (w <= 0 || h <= 0) return;
        lastW = w;
        lastH = h;
        float pad = drawShadow ? Math.max(2f, strokeWidthPx * 1.4f) : strokeWidthPx * 0.5f;
        rect.set(pad, pad, w - pad, h - pad);
        float r = Math.min(cornerRadiusPx, Math.min(rect.width(), rect.height()) * 0.5f);
        clipPath.reset();
        clipPath.addRoundRect(rect, r, r, Path.Direction.CW);

        int baseA = Math.max(12, Math.min(220, Math.round(theme.surfaceAlpha * opacityScale)));
        int accent = accentOverride != 0 ? accentOverride : theme.accentColor;

        fillPaint.setShader(new LinearGradient(
                rect.left, rect.top, rect.right, rect.bottom,
                new int[] {
                        GlassTheme.withAlpha(GlassTheme.blend(theme.surfaceTint, 0xFFFFFFFF, 0.42f), Math.min(210, Math.round(baseA * 1.25f))),
                        GlassTheme.withAlpha(theme.surfaceTint, baseA),
                        GlassTheme.withAlpha(GlassTheme.blend(theme.surfaceTint, accent, 0.24f), Math.max(10, Math.round(baseA * 0.72f)))
                },
                new float[] { 0f, 0.45f, 1f },
                Shader.TileMode.CLAMP));

        sheenPaint.setShader(new LinearGradient(
                rect.centerX(), rect.top,
                rect.centerX(), rect.top + rect.height() * 0.46f,
                GlassTheme.withAlpha(0xFFFFFFFF, Math.min(115, Math.round(48 * opacityScale + 26))),
                0x00FFFFFF,
                Shader.TileMode.CLAMP));

        causticPaint.setShader(new RadialGradient(
                rect.centerX(), rect.bottom,
                Math.max(rect.width(), rect.height()) * 0.65f,
                GlassTheme.withAlpha(accent, Math.min(82, Math.round(38 * opacityScale))),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP));

        rimPaint.setShader(new LinearGradient(
                rect.left, rect.top, rect.right, rect.bottom,
                new int[] {
                        GlassTheme.withAlpha(theme.rimTopColor, 225),
                        GlassTheme.withAlpha(0xFFFFFFFF, 55),
                        GlassTheme.withAlpha(GlassTheme.blend(theme.rimBottomColor, accent, 0.35f), 195)
                },
                new float[] { 0f, 0.5f, 1f },
                Shader.TileMode.CLAMP));

        shadowPaint.setColor(0x30000000);
        sheenRect.set(rect.left, rect.top, rect.right, rect.top + rect.height() * 0.48f);
    }

    @Override
    protected void onBoundsChange(Rect bounds) {
        super.onBoundsChange(bounds);
        rebuildShaders(bounds.width(), bounds.height());
    }

    @Override
    public void draw(Canvas canvas) {
        Rect b = getBounds();
        int w = b.width();
        int h = b.height();
        if (w <= 0 || h <= 0) return;
        if (w != lastW || h != lastH) {
            rebuildShaders(w, h);
        }

        if (drawShadow) {
            canvas.save();
            canvas.translate(0f, strokeWidthPx * 1.4f);
            canvas.drawPath(clipPath, shadowPaint);
            canvas.restore();
        }

        canvas.save();
        canvas.clipPath(clipPath);
        canvas.drawRect(rect, fillPaint);
        canvas.drawRect(rect, causticPaint);
        canvas.drawRect(sheenRect, sheenPaint);
        canvas.restore();

        canvas.drawPath(clipPath, rimPaint);
    }

    @Override
    public void setAlpha(int alpha) {
        fillPaint.setAlpha(alpha);
        rimPaint.setAlpha(alpha);
        invalidateSelf();
    }

    @Override
    public void setColorFilter(ColorFilter colorFilter) {
        fillPaint.setColorFilter(colorFilter);
        invalidateSelf();
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }

    /** Convenience static helper for drawing a pill/card directly on a Canvas without allocations. */
    public static void drawGlassCard(Canvas canvas, RectF rect, float radius, GlassTheme theme,
                                     float opacityScale, Paint fillP, Paint rimP) {
        int a = Math.max(12, Math.min(215, Math.round(theme.surfaceAlpha * opacityScale)));
        fillP.setShader(new LinearGradient(
                rect.left, rect.top, rect.right, rect.bottom,
                GlassTheme.withAlpha(GlassTheme.blend(theme.surfaceTint, 0xFFFFFFFF, 0.3f), Math.round(a * 1.18f)),
                GlassTheme.withAlpha(theme.surfaceTint, Math.round(a * 0.7f)),
                Shader.TileMode.CLAMP));
        canvas.drawRoundRect(rect, radius, radius, fillP);
        fillP.setShader(null);

        rimP.setStyle(Paint.Style.STROKE);
        rimP.setStrokeWidth(2f);
        rimP.setShader(new LinearGradient(
                rect.left, rect.top, rect.right, rect.bottom,
                GlassTheme.withAlpha(theme.rimTopColor, 215),
                GlassTheme.withAlpha(theme.rimBottomColor, 175),
                Shader.TileMode.CLAMP));
        canvas.drawRoundRect(rect, radius, radius, rimP);
        rimP.setShader(null);
    }
}

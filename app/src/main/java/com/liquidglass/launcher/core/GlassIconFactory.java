package com.liquidglass.launcher.core;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;

/**
 * Converts every app icon into a translucent, refracting Liquid Glass icon.
 * Pre-renders cached Bitmaps off the UI thread so scrolling runs at 60/120fps with zero lag.
 */
public final class GlassIconFactory {

    private final Context context;

    public GlassIconFactory(Context context) {
        this.context = context.getApplicationContext();
    }

    public Bitmap renderGlassIcon(Drawable source, String builtinKey,
                                  int sizePx, GlassTheme theme,
                                  int shape, int glassMode, int glassOpacity) {
        int outSize = Math.max(96, sizePx);
        int pad = Math.round(outSize * 0.08f);
        int bodySize = outSize - pad * 2;
        float left = pad;
        float top = pad;
        float right = outSize - pad;
        float bottom = outSize - pad;
        RectF body = new RectF(left, top, right, bottom);

        Bitmap result = Bitmap.createBitmap(outSize, outSize, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(result);

        Path clipPath = buildShapePath(body, shape);

        // Extract source bitmap & dominant accent color
        Bitmap rawBmp = null;
        int dominant = theme.accentColor;
        if (builtinKey != null) {
            dominant = builtinAccent(builtinKey, theme);
        } else if (source != null) {
            rawBmp = extractForegroundBitmap(source, bodySize, glassMode == 0);
            dominant = extractDominantColor(rawBmp, theme.accentColor);
        }

        // 1. Soft colored glass drop shadow
        Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        shadowPaint.setColor(GlassTheme.withAlpha(GlassTheme.blend(0xFF000000, dominant, 0.28f), 78));
        canvas.save();
        canvas.translate(0f, outSize * 0.045f);
        canvas.drawPath(buildShapePath(new RectF(left + 2f, top + 2f, right - 2f, bottom - 1f), shape), shadowPaint);
        canvas.restore();

        // 2. Clipped translucent Liquid Glass body
        canvas.save();
        canvas.clipPath(clipPath);

        // Base frosted translucent glass backing
        float opFactor = Math.max(0.18f, Math.min(1.0f, glassOpacity / 60f));
        int topFillAlpha = glassMode == 1 ? Math.round(52 * opFactor) : Math.round(88 * opFactor);
        int botFillAlpha = glassMode == 1 ? Math.round(22 * opFactor) : Math.round(48 * opFactor);

        int tintA = GlassTheme.blend(theme.surfaceTint, dominant, 0.35f);
        int tintB = GlassTheme.blend(theme.rimBottomColor, dominant, 0.45f);

        Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        bgPaint.setShader(new LinearGradient(
                left, top, right, bottom,
                new int[] {
                        GlassTheme.withAlpha(0xFFFFFFFF, Math.min(145, Math.round(topFillAlpha * 0.9f))),
                        GlassTheme.withAlpha(tintA, topFillAlpha),
                        GlassTheme.withAlpha(tintB, botFillAlpha)
                },
                new float[] { 0f, 0.42f, 1f },
                Shader.TileMode.CLAMP));
        canvas.drawRect(body, bgPaint);

        // Soft internal caustic glow at bottom center (liquid glass thickness illusion)
        Paint causticPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        causticPaint.setShader(new RadialGradient(
                body.centerX(), bottom - bodySize * 0.14f,
                bodySize * 0.62f,
                GlassTheme.withAlpha(GlassTheme.blend(0xFFFFFFFF, dominant, 0.65f), glassMode == 1 ? 75 : 108),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP));
        canvas.drawRect(body, causticPaint);

        // 3. Draw actual app glyph or custom Liquid Glass builtin glyph
        if (builtinKey != null) {
            drawBuiltinGlyph(canvas, body, builtinKey, dominant, theme);
        } else if (rawBmp != null) {
            drawRefractedAppIcon(canvas, body, rawBmp, theme, glassMode, opFactor);
        }

        // 4. Curved specular top sheen (classic liquid glass dome highlight)
        Paint sheenPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        Path sheenPath = new Path();
        sheenPath.addOval(
                left - bodySize * 0.12f,
                top - bodySize * 0.34f,
                right + bodySize * 0.12f,
                top + bodySize * 0.48f,
                Path.Direction.CW);
        sheenPaint.setShader(new LinearGradient(
                body.centerX(), top,
                body.centerX(), top + bodySize * 0.46f,
                GlassTheme.withAlpha(0xFFFFFFFF, glassMode == 1 ? 150 : 122),
                0x05FFFFFF,
                Shader.TileMode.CLAMP));
        canvas.drawPath(sheenPath, sheenPaint);

        // 5. Bottom internal rim glow
        Paint bottomRim = new Paint(Paint.ANTI_ALIAS_FLAG);
        bottomRim.setStyle(Paint.Style.STROKE);
        bottomRim.setStrokeWidth(Math.max(2f, outSize * 0.032f));
        bottomRim.setShader(new LinearGradient(
                left, bottom,
                right, top,
                new int[] {
                        GlassTheme.withAlpha(0xFFFFFFFF, 165),
                        GlassTheme.withAlpha(dominant, 80),
                        GlassTheme.withAlpha(0xFFFFFFFF, 130)
                },
                new float[] { 0f, 0.5f, 1f },
                Shader.TileMode.CLAMP));
        canvas.drawPath(clipPath, bottomRim);

        canvas.restore();

        // 6. Crisp outer specular hairline border
        Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setStrokeWidth(Math.max(1.5f, outSize * 0.018f));
        borderPaint.setShader(new LinearGradient(
                left, top, right, bottom,
                new int[] {
                        GlassTheme.withAlpha(theme.rimTopColor, 235),
                        GlassTheme.withAlpha(0xFFFFFFFF, 60),
                        GlassTheme.withAlpha(GlassTheme.blend(theme.rimBottomColor, dominant, 0.4f), 200)
                },
                new float[] { 0f, 0.48f, 1f },
                Shader.TileMode.CLAMP));
        canvas.drawPath(clipPath, borderPaint);

        // 7. Tiny glistening glass bubble glint top-left
        Paint glint = new Paint(Paint.ANTI_ALIAS_FLAG);
        glint.setShader(new RadialGradient(
                left + bodySize * 0.24f, top + bodySize * 0.20f,
                bodySize * 0.16f,
                0xC8FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
        canvas.drawCircle(left + bodySize * 0.24f, top + bodySize * 0.20f, bodySize * 0.16f, glint);

        return result;
    }

    private void drawRefractedAppIcon(Canvas canvas, RectF body, Bitmap rawBmp,
                                      GlassTheme theme, int glassMode, float opFactor) {
        float padPct = glassMode == 2 ? 0.0f : 0.10f;
        float inset = body.width() * padPct;
        RectF dst = new RectF(body.left + inset, body.top + inset, body.right - inset, body.bottom - inset);

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        if (glassMode == 1) {
            // Pure Clear Frost: semi-transparent dreamy crystal monochrome-tinted icon
            p.setAlpha(185);
            ColorMatrix cm = new ColorMatrix();
            cm.setSaturation(0.55f);
            p.setColorFilter(new ColorMatrixColorFilter(cm));
        } else if (glassMode == 0) {
            // Full Liquid Glass: translucent vibrant glass refraction
            p.setAlpha(Math.round(215 - Math.min(45, opFactor * 22)));
            ColorMatrix cm = new ColorMatrix();
            cm.setSaturation(1.12f);
            p.setColorFilter(new ColorMatrixColorFilter(cm));
        } else {
            // Original + Glass Rim
            p.setAlpha(242);
        }
        canvas.drawBitmap(rawBmp, null, dst, p);

        // Subtle glass glaze tint across glyph
        if (glassMode != 2 && theme.iconTintStrength > 0) {
            Paint glaze = new Paint(Paint.ANTI_ALIAS_FLAG);
            glaze.setColor(GlassTheme.withAlpha(theme.iconTint, Math.round(theme.iconTintStrength * 1.15f)));
            canvas.drawRect(body, glaze);
        }
    }

    private Bitmap extractForegroundBitmap(Drawable source, int size, boolean preferForeground) {
        Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        try {
            if (preferForeground && Build.VERSION.SDK_INT >= 26 && source instanceof AdaptiveIconDrawable) {
                AdaptiveIconDrawable aid = (AdaptiveIconDrawable) source;
                Drawable bg = aid.getBackground();
                Drawable fg = aid.getForeground();
                if (bg != null) {
                    bg.setBounds(0, 0, size, size);
                    bg.setAlpha(128); // translucent liquid background!
                    bg.draw(c);
                    bg.setAlpha(255);
                }
                if (fg != null) {
                    int expand = Math.round(size * 0.12f);
                    fg.setBounds(-expand, -expand, size + expand, size + expand);
                    fg.draw(c);
                }
                return bmp;
            }
            source.setBounds(0, 0, size, size);
            source.draw(c);
        } catch (Throwable ignored) {}
        return bmp;
    }

    private int extractDominantColor(Bitmap bmp, int fallback) {
        if (bmp == null) return fallback;
        int w = bmp.getWidth();
        int h = bmp.getHeight();
        int step = Math.max(1, w / 10);
        long r = 0, g = 0, b = 0, count = 0;
        float[] hsv = new float[3];
        for (int y = step; y < h - step; y += step) {
            for (int x = step; x < w - step; x += step) {
                int px = bmp.getPixel(x, y);
                if (Color.alpha(px) < 160) continue;
                Color.colorToHSV(px, hsv);
                if (hsv[1] < 0.18f || hsv[2] < 0.18f) continue;
                r += Color.red(px);
                g += Color.green(px);
                b += Color.blue(px);
                count++;
            }
        }
        if (count == 0) return fallback;
        return Color.rgb((int) (r / count), (int) (g / count), (int) (b / count));
    }

    private int builtinAccent(String key, GlassTheme theme) {
        switch (key) {
            case AppInfo.BUILTIN_DIALER:   return 0xFF42F59B;
            case AppInfo.BUILTIN_SETTINGS: return 0xFF6EC8FF;
            case AppInfo.BUILTIN_LOCK:     return 0xFFB088FF;
            case AppInfo.BUILTIN_PANEL:    return 0xFF5CEBFF;
            default: return theme.accentColor;
        }
    }

    private void drawBuiltinGlyph(Canvas canvas, RectF body, String key, int accent, GlassTheme theme) {
        float cx = body.centerX();
        float cy = body.centerY();
        float r = body.width() * 0.28f;

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xF5FFFFFF);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeWidth(Math.max(3f, body.width() * 0.068f));

        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setColor(GlassTheme.withAlpha(accent, 110));
        canvas.drawCircle(cx, cy, body.width() * 0.36f, fill);

        switch (key) {
            case AppInfo.BUILTIN_DIALER: {
                // Sleek handset glass icon
                Path phone = new Path();
                phone.moveTo(cx - r * 0.65f, cy - r * 0.55f);
                phone.quadTo(cx - r * 0.85f, cy - r * 0.1f, cx - r * 0.25f, cy + r * 0.45f);
                phone.quadTo(cx + r * 0.25f, cy + r * 0.9f, cx + r * 0.7f, cy + r * 0.65f);
                phone.lineTo(cx + r * 0.55f, cy + r * 0.35f);
                phone.lineTo(cx + r * 0.22f, cy + r * 0.42f);
                phone.quadTo(cx - r * 0.15f, cy + r * 0.18f, cx - r * 0.32f, cy - r * 0.18f);
                phone.lineTo(cx - r * 0.22f, cy - r * 0.48f);
                phone.close();
                p.setStyle(Paint.Style.FILL_AND_STROKE);
                p.setStrokeWidth(body.width() * 0.025f);
                canvas.drawPath(phone, p);
                break;
            }
            case AppInfo.BUILTIN_SETTINGS: {
                // Precision glass gear / sliders icon
                int teeth = 8;
                float outer = r * 1.05f;
                float inner = r * 0.78f;
                Path gear = new Path();
                for (int i = 0; i < teeth * 2; i++) {
                    double angle = Math.PI * i / teeth;
                    float rad = (i % 2 == 0) ? outer : inner;
                    float x = cx + (float) Math.cos(angle) * rad;
                    float y = cy + (float) Math.sin(angle) * rad;
                    if (i == 0) gear.moveTo(x, y); else gear.lineTo(x, y);
                }
                gear.close();
                canvas.drawPath(gear, p);
                canvas.drawCircle(cx, cy, r * 0.36f, p);
                break;
            }
            case AppInfo.BUILTIN_LOCK: {
                // Liquid glass padlock
                RectF shackle = new RectF(cx - r * 0.46f, cy - r * 0.92f, cx + r * 0.46f, cy - r * 0.02f);
                canvas.drawArc(shackle, 180f, 180f, false, p);
                RectF lockBody = new RectF(cx - r * 0.7f, cy - r * 0.16f, cx + r * 0.7f, cy + r * 0.85f);
                Paint lockFill = new Paint(Paint.ANTI_ALIAS_FLAG);
                lockFill.setColor(0xEEFFFFFF);
                canvas.drawRoundRect(lockBody, r * 0.24f, r * 0.24f, lockFill);
                Paint hole = new Paint(Paint.ANTI_ALIAS_FLAG);
                hole.setColor(GlassTheme.blend(accent, 0xFF0A1424, 0.55f));
                canvas.drawCircle(cx, cy + r * 0.30f, r * 0.16f, hole);
                break;
            }
            case AppInfo.BUILTIN_PANEL: {
                // Control Center toggle pills
                float pw = r * 1.45f;
                float ph = r * 0.56f;
                RectF topPill = new RectF(cx - pw / 2f, cy - r * 0.68f, cx + pw / 2f, cy - r * 0.68f + ph);
                RectF botPill = new RectF(cx - pw / 2f, cy + r * 0.14f, cx + pw / 2f, cy + r * 0.14f + ph);
                p.setStrokeWidth(Math.max(2.5f, body.width() * 0.052f));
                canvas.drawRoundRect(topPill, ph / 2f, ph / 2f, p);
                canvas.drawRoundRect(botPill, ph / 2f, ph / 2f, p);
                Paint knob = new Paint(Paint.ANTI_ALIAS_FLAG);
                knob.setColor(0xFFFFFFFF);
                canvas.drawCircle(topPill.right - ph / 2f, topPill.centerY(), ph * 0.32f, knob);
                canvas.drawCircle(botPill.left + ph / 2f, botPill.centerY(), ph * 0.32f, knob);
                break;
            }
        }
    }

    public static Path buildShapePath(RectF rect, int shape) {
        Path path = new Path();
        float w = rect.width();
        float h = rect.height();
        switch (shape) {
            case PrefsManager.SHAPE_CIRCLE:
                path.addOval(rect, Path.Direction.CW);
                break;
            case PrefsManager.SHAPE_PRISM:
                float rx = w * 0.19f;
                path.addRoundRect(rect, rx, rx, Path.Direction.CW);
                break;
            case PrefsManager.SHAPE_PEBBLE: {
                float[] radii = {
                        w * 0.44f, h * 0.44f,
                        w * 0.28f, h * 0.28f,
                        w * 0.46f, h * 0.46f,
                        w * 0.32f, h * 0.32f
                };
                path.addRoundRect(rect, radii, Path.Direction.CW);
                break;
            }
            case PrefsManager.SHAPE_CRYSTAL:
                float cr = w * 0.36f;
                path.addRoundRect(rect, cr, cr, Path.Direction.CW);
                break;
            case PrefsManager.SHAPE_SQUIRCLE:
            default: {
                float r = w * 0.27f;
                path.addRoundRect(rect, r, r, Path.Direction.CW);
                break;
            }
        }
        return path;
    }

    /**
     * Extracts a harmonious 3-color wallpaper palette (clockTop, clockBot, accent) from any custom photo.
     */
    public static int[] extractWallpaperPalette(Bitmap bmp) {
        if (bmp == null) return new int[] { 0xFFFFFFFF, 0xCC7FF4FF, 0xFF66EEFF };
        int w = bmp.getWidth();
        int h = bmp.getHeight();
        long topLum = 0;
        int topCnt = 0;
        int bestAccent = 0xFF66EEFF;
        float bestScore = -1f;
        float[] hsv = new float[3];

        for (int y = 0; y < h; y += Math.max(1, h / 24)) {
            for (int x = 0; x < w; x += Math.max(1, w / 16)) {
                int c = bmp.getPixel(x, y);
                int r = Color.red(c), g = Color.green(c), b = Color.blue(c);
                if (y < h / 3) {
                    topLum += (r * 299L + g * 587L + b * 114L) / 1000L;
                    topCnt++;
                }
                Color.colorToHSV(c, hsv);
                float score = hsv[1] * 1.4f + (1f - Math.abs(hsv[2] - 0.72f));
                if (score > bestScore && hsv[1] > 0.22f && hsv[2] > 0.32f) {
                    bestScore = score;
                    bestAccent = Color.HSVToColor(new float[] { hsv[0], Math.min(0.85f, hsv[1] + 0.15f), Math.max(0.86f, hsv[2]) });
                }
            }
        }
        boolean lightTop = topCnt > 0 && (topLum / topCnt) > 175;
        int clockTop = lightTop ? 0xEE101C32 : 0xFFFFFFFF;
        int clockBot = GlassTheme.withAlpha(GlassTheme.blend(clockTop, bestAccent, 0.58f), 220);
        return new int[] { clockTop, clockBot, bestAccent };
    }
}

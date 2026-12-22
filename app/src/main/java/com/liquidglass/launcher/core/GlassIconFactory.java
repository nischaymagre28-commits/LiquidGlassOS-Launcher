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

    public static final int MODE_COLORFUL_PRISM = 0;
    public static final int MODE_NEON_CRYSTAL   = 1;
    public static final int MODE_CLEAR_FROST    = 2;
    public static final int MODE_ORIGINAL_RIM   = 3;

    // Vivid fallback palette so even black/white/gray app icons become colorful liquid glass jewels
    private static final int[] RAINBOW_FALLBACKS = {
            0xFF42F5C5, // Aqua Mint
            0xFF5CE1FF, // Crystal Cyan
            0xFF7B8CFF, // Electric Periwinkle
            0xFFC26EFF, // Prism Violet
            0xFFFF6EC7, // Neon Rose
            0xFFFF8F5C, // Coral Peach
            0xFFFFD15C, // Liquid Amber
            0xFF5EF28F  // Emerald Lime
    };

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

        // Extract source bitmap & colorful iridescent hue trio
        Bitmap rawBmp = null;
        int seedHash = (builtinKey != null) ? builtinKey.hashCode() : (source != null ? source.hashCode() : 17);
        int fallback = RAINBOW_FALLBACKS[Math.abs(seedHash) % RAINBOW_FALLBACKS.length];
        int dominant;
        if (builtinKey != null) {
            dominant = builtinAccent(builtinKey, theme);
        } else if (source != null) {
            boolean preferFg = (glassMode == MODE_COLORFUL_PRISM || glassMode == MODE_NEON_CRYSTAL);
            rawBmp = extractForegroundBitmap(source, bodySize, preferFg);
            dominant = extractDominantColor(rawBmp, fallback);
        } else {
            dominant = fallback;
        }

        // Build a vibrant colorful 3-color jewel trio: (primary, analogous shifted, complementary prism)
        float[] hsv = new float[3];
        Color.colorToHSV(dominant, hsv);
        hsv[1] = Math.max(0.68f, Math.min(0.96f, hsv[1] * 1.18f));
        hsv[2] = Math.max(0.84f, Math.min(1.0f, hsv[2] * 1.12f));
        int primary = Color.HSVToColor(hsv);

        float[] hsv2 = new float[] { (hsv[0] + 46f) % 360f, Math.min(0.94f, hsv[1] + 0.05f), 0.98f };
        int secondary = Color.HSVToColor(hsv2);

        float[] hsv3 = new float[] { (hsv[0] + 305f) % 360f, Math.min(0.92f, hsv[1]), 1.0f };
        int prismColor = Color.HSVToColor(hsv3);

        // Explicit signature trios for built-in companion icons so they dazzle immediately
        if (builtinKey != null) {
            int[] bt = builtinColorTrio(builtinKey);
            primary = bt[0];
            secondary = bt[1];
            prismColor = bt[2];
        }

        boolean isNeon = (glassMode == MODE_NEON_CRYSTAL);
        boolean isFrost = (glassMode == MODE_CLEAR_FROST);
        boolean isColorful = (glassMode == MODE_COLORFUL_PRISM || isNeon);

        // 1. Soft colorful glowing drop shadow (ambient jewel aura behind glass)
        Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        shadowPaint.setShader(new RadialGradient(
                body.centerX(), body.centerY() + outSize * 0.05f,
                bodySize * 0.56f,
                GlassTheme.withAlpha(isNeon ? secondary : primary, isNeon ? 140 : 96),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP));
        canvas.drawCircle(body.centerX(), body.centerY() + outSize * 0.05f, bodySize * 0.56f, shadowPaint);

        // 2. Clipped translucent Colorful Liquid Glass body
        canvas.save();
        canvas.clipPath(clipPath);

        float opFactor = Math.max(0.22f, Math.min(1.1f, glassOpacity / 54f));
        int baseAlpha;
        if (isFrost) {
            baseAlpha = Math.round(52 * opFactor);
        } else if (isNeon) {
            baseAlpha = Math.round(128 * opFactor);
        } else if (glassMode == MODE_ORIGINAL_RIM) {
            baseAlpha = Math.round(76 * opFactor);
        } else {
            baseAlpha = Math.round(104 * opFactor);
        }

        // Multi-color diagonal liquid jewel base gradient
        Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        bgPaint.setShader(new LinearGradient(
                left, top, right, bottom,
                new int[] {
                        GlassTheme.withAlpha(GlassTheme.blend(prismColor, 0xFFFFFFFF, 0.36f), Math.min(195, Math.round(baseAlpha * 1.18f))),
                        GlassTheme.withAlpha(GlassTheme.blend(primary, theme.surfaceTint, isFrost ? 0.55f : 0.16f), Math.min(185, baseAlpha)),
                        GlassTheme.withAlpha(secondary, Math.max(26, Math.round(baseAlpha * (isNeon ? 1.12f : 0.85f))))
                },
                new float[] { 0f, 0.48f, 1f },
                Shader.TileMode.CLAMP));
        canvas.drawRect(body, bgPaint);

        // Internal colorful caustic pool — bottom right glow
        Paint causticPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        causticPaint.setShader(new RadialGradient(
                right - bodySize * 0.24f, bottom - bodySize * 0.14f,
                bodySize * 0.68f,
                GlassTheme.withAlpha(secondary, isFrost ? 64 : (isNeon ? 168 : 132)),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP));
        canvas.drawRect(body, causticPaint);

        // Secondary internal chromatic aura — top left prism splash
        causticPaint.setShader(new RadialGradient(
                left + bodySize * 0.26f, top + bodySize * 0.24f,
                bodySize * 0.56f,
                GlassTheme.withAlpha(prismColor, isFrost ? 58 : (isNeon ? 136 : 98)),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP));
        canvas.drawRect(body, causticPaint);
        causticPaint.setShader(null);

        // 3. Draw actual app glyph or multi-color Liquid Glass builtin glyph
        if (builtinKey != null) {
            drawBuiltinGlyph(canvas, body, builtinKey, primary, secondary, prismColor);
        } else if (rawBmp != null) {
            drawRefractedAppIcon(canvas, body, rawBmp, primary, secondary, theme, glassMode, opFactor);
        }

        // 4. Curved specular top glass dome sheen (3D liquid glass lens)
        Paint sheenPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        Path sheenPath = new Path();
        sheenPath.addOval(
                left - bodySize * 0.12f,
                top - bodySize * 0.34f,
                right + bodySize * 0.12f,
                top + bodySize * 0.49f,
                Path.Direction.CW);
        sheenPaint.setShader(new LinearGradient(
                body.centerX(), top,
                body.centerX(), top + bodySize * 0.47f,
                new int[] {
                        GlassTheme.withAlpha(0xFFFFFFFF, isFrost ? 162 : 146),
                        GlassTheme.withAlpha(prismColor, isColorful ? 48 : 18),
                        0x00FFFFFF
                },
                new float[] { 0f, 0.52f, 1f },
                Shader.TileMode.CLAMP));
        canvas.drawPath(sheenPath, sheenPaint);

        // 5. Iridescent internal edge refraction stroke
        Paint innerRim = new Paint(Paint.ANTI_ALIAS_FLAG);
        innerRim.setStyle(Paint.Style.STROKE);
        innerRim.setStrokeWidth(Math.max(2.4f, outSize * 0.042f));
        innerRim.setShader(new LinearGradient(
                left, bottom,
                right, top,
                new int[] {
                        GlassTheme.withAlpha(secondary, isNeon ? 200 : 145),
                        GlassTheme.withAlpha(0xFFFFFFFF, 120),
                        GlassTheme.withAlpha(prismColor, isNeon ? 195 : 140),
                        GlassTheme.withAlpha(0xFFFFFFFF, 165)
                },
                new float[] { 0f, 0.35f, 0.7f, 1f },
                Shader.TileMode.CLAMP));
        canvas.drawPath(clipPath, innerRim);

        // Tiny lower-right refracted glass light dot (water drop bounce light)
        Paint bounce = new Paint(Paint.ANTI_ALIAS_FLAG);
        bounce.setShader(new RadialGradient(
                right - bodySize * 0.22f, bottom - bodySize * 0.16f,
                bodySize * 0.22f,
                GlassTheme.withAlpha(0xFFFFFFFF, isColorful ? 132 : 90),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP));
        canvas.drawCircle(right - bodySize * 0.22f, bottom - bodySize * 0.16f, bodySize * 0.22f, bounce);

        canvas.restore();

        // 6. Crisp outer rainbow-prism specular hairline border
        Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setStrokeWidth(Math.max(1.8f, outSize * (isNeon ? 0.028f : 0.022f)));
        borderPaint.setShader(new LinearGradient(
                left, top, right, bottom,
                new int[] {
                        GlassTheme.withAlpha(0xFFFFFFFF, 245),
                        GlassTheme.withAlpha(0xFF75F6FF, isColorful ? 225 : 150),
                        GlassTheme.withAlpha(prismColor, isNeon ? 240 : 195),
                        GlassTheme.withAlpha(0xFFFFD885, isColorful ? 185 : 110),
                        GlassTheme.withAlpha(secondary, 230)
                },
                new float[] { 0f, 0.25f, 0.52f, 0.78f, 1f },
                Shader.TileMode.CLAMP));
        canvas.drawPath(clipPath, borderPaint);

        // 7. Sparkling star glint at top-left edge
        Paint glint = new Paint(Paint.ANTI_ALIAS_FLAG);
        glint.setShader(new RadialGradient(
                left + bodySize * 0.23f, top + bodySize * 0.19f,
                bodySize * 0.17f,
                0xE6FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
        canvas.drawCircle(left + bodySize * 0.23f, top + bodySize * 0.19f, bodySize * 0.17f, glint);

        return result;
    }

    private void drawRefractedAppIcon(Canvas canvas, RectF body, Bitmap rawBmp,
                                      int primary, int secondary,
                                      GlassTheme theme, int glassMode, float opFactor) {
        float padPct = (glassMode == MODE_ORIGINAL_RIM) ? 0.02f : 0.09f;
        float inset = body.width() * padPct;
        RectF dst = new RectF(body.left + inset, body.top + inset, body.right - inset, body.bottom - inset);

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        ColorMatrix cm = new ColorMatrix();
        if (glassMode == MODE_CLEAR_FROST) {
            p.setAlpha(182);
            cm.setSaturation(0.75f);
            p.setColorFilter(new ColorMatrixColorFilter(cm));
        } else if (glassMode == MODE_NEON_CRYSTAL) {
            p.setAlpha(224);
            cm.setSaturation(1.38f);
            p.setColorFilter(new ColorMatrixColorFilter(cm));
        } else if (glassMode == MODE_ORIGINAL_RIM) {
            p.setAlpha(246);
            cm.setSaturation(1.10f);
            p.setColorFilter(new ColorMatrixColorFilter(cm));
        } else {
            // Colorful Prism default: vivid translucent icon shining through rainbow glass
            p.setAlpha(Math.round(220 - Math.min(34, opFactor * 16)));
            cm.setSaturation(1.26f);
            p.setColorFilter(new ColorMatrixColorFilter(cm));
        }
        canvas.drawBitmap(rawBmp, null, dst, p);

        // Translucent colorful prism glaze over the icon so everything unifies seamlessly
        if (glassMode != MODE_ORIGINAL_RIM) {
            Paint glaze = new Paint(Paint.ANTI_ALIAS_FLAG);
            int glazeAlpha = (glassMode == MODE_NEON_CRYSTAL) ? 56 : (glassMode == MODE_CLEAR_FROST ? 36 : 42);
            glaze.setShader(new LinearGradient(
                    body.left, body.top, body.right, body.bottom,
                    GlassTheme.withAlpha(primary, glazeAlpha),
                    GlassTheme.withAlpha(secondary, Math.round(glazeAlpha * 0.85f)),
                    Shader.TileMode.CLAMP));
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
                    bg.setAlpha(110); // even more transparent so colorful liquid glass shines through!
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
                if (Color.alpha(px) < 150) continue;
                Color.colorToHSV(px, hsv);
                if (hsv[1] < 0.24f || hsv[2] < 0.22f) continue;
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
            case AppInfo.BUILTIN_DIALER:   return 0xFF28F59C;
            case AppInfo.BUILTIN_SETTINGS: return 0xFF4CD3FF;
            case AppInfo.BUILTIN_LOCK:     return 0xFFFF68C8;
            case AppInfo.BUILTIN_PANEL:    return 0xFF6B8AFF;
            default: return theme.accentColor;
        }
    }

    private int[] builtinColorTrio(String key) {
        switch (key) {
            case AppInfo.BUILTIN_DIALER:
                return new int[] { 0xFF1EE89A, 0xFF24D6FF, 0xFFB8FF5C }; // Emerald → Cyan → Lime
            case AppInfo.BUILTIN_PANEL:
                return new int[] { 0xFF45C6FF, 0xFF7B6CFF, 0xFFFF72D2 }; // Cyan → Indigo → Rose
            case AppInfo.BUILTIN_SETTINGS:
                return new int[] { 0xFF3FA8FF, 0xFF2EE8DF, 0xFFB892FF }; // Sapphire → Aqua → Lavender
            case AppInfo.BUILTIN_LOCK:
            default:
                return new int[] { 0xFFFF59B8, 0xFF9C5BFF, 0xFF5CE8FF }; // Magenta → Violet → Aqua
        }
    }

    private void drawBuiltinGlyph(Canvas canvas, RectF body, String key,
                                  int primary, int secondary, int prism) {
        float cx = body.centerX();
        float cy = body.centerY();
        float r = body.width() * 0.28f;

        // Luminous multi-color crystal inner orb behind every symbol
        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setShader(new RadialGradient(
                cx - r * 0.25f, cy - r * 0.25f, body.width() * 0.44f,
                new int[] {
                        GlassTheme.withAlpha(0xFFFFFFFF, 145),
                        GlassTheme.withAlpha(primary, 165),
                        GlassTheme.withAlpha(secondary, 105)
                },
                new float[] { 0f, 0.52f, 1f },
                Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, body.width() * 0.37f, fill);

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xFAFFFFFF);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeWidth(Math.max(3f, body.width() * 0.068f));
        p.setShadowLayer(body.width() * 0.08f, 0f, body.width() * 0.02f, GlassTheme.withAlpha(prism, 140));

        switch (key) {
            case AppInfo.BUILTIN_DIALER: {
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
                RectF shackle = new RectF(cx - r * 0.46f, cy - r * 0.92f, cx + r * 0.46f, cy - r * 0.02f);
                canvas.drawArc(shackle, 180f, 180f, false, p);
                RectF lockBody = new RectF(cx - r * 0.7f, cy - r * 0.16f, cx + r * 0.7f, cy + r * 0.85f);
                Paint lockFill = new Paint(Paint.ANTI_ALIAS_FLAG);
                lockFill.setShader(new LinearGradient(
                        lockBody.left, lockBody.top, lockBody.right, lockBody.bottom,
                        0xFFFFFFFF, GlassTheme.blend(prism, 0xFFFFFFFF, 0.58f), Shader.TileMode.CLAMP));
                canvas.drawRoundRect(lockBody, r * 0.24f, r * 0.24f, lockFill);
                Paint hole = new Paint(Paint.ANTI_ALIAS_FLAG);
                hole.setColor(GlassTheme.blend(secondary, 0xFF1A0D32, 0.38f));
                canvas.drawCircle(cx, cy + r * 0.30f, r * 0.17f, hole);
                break;
            }
            case AppInfo.BUILTIN_PANEL: {
                float pw = r * 1.48f;
                float ph = r * 0.58f;
                RectF topPill = new RectF(cx - pw / 2f, cy - r * 0.68f, cx + pw / 2f, cy - r * 0.68f + ph);
                RectF botPill = new RectF(cx - pw / 2f, cy + r * 0.14f, cx + pw / 2f, cy + r * 0.14f + ph);
                p.setStrokeWidth(Math.max(2.5f, body.width() * 0.052f));
                canvas.drawRoundRect(topPill, ph / 2f, ph / 2f, p);
                canvas.drawRoundRect(botPill, ph / 2f, ph / 2f, p);
                Paint knob = new Paint(Paint.ANTI_ALIAS_FLAG);
                knob.setColor(0xFFFFFFFF);
                canvas.drawCircle(topPill.right - ph / 2f, topPill.centerY(), ph * 0.33f, knob);
                knob.setColor(GlassTheme.blend(prism, 0xFFFFFFFF, 0.4f));
                canvas.drawCircle(botPill.left + ph / 2f, botPill.centerY(), ph * 0.33f, knob);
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

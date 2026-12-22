package com.liquidglass.launcher.graphics;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.view.View;

import com.liquidglass.launcher.core.GlassTheme;
import com.liquidglass.launcher.core.PrefsManager;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Shared Wallpaper-Matched Depth Clock rendered identically on BOTH Home Screen and Lock Screen.
 * Supports 5 glass typography styles and dynamically updates colors to harmonize with any wallpaper.
 */
public final class DepthClockView extends View {

    private final Paint timePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint outlinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint datePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            invalidate();
            long now = System.currentTimeMillis();
            long delay = 60000L - (now % 60000L) + 120L;
            handler.postDelayed(this, Math.max(1000L, delay));
        }
    };

    private int clockStyle = PrefsManager.CLOCK_LAYERED;
    private int colorTop = 0xFFFFFFFF;
    private int colorBot = 0xCC7FF4FF;
    private int accent = 0xFF66EEFF;
    private boolean is24Hour = false;
    private boolean lockScreenSize = false;
    private float tiltX = 0f;
    private float tiltY = 0f;
    private float density;
    private String badgeText = "";

    public DepthClockView(Context context) {
        super(context);
        density = context.getResources().getDisplayMetrics().density;
        timePaint.setTextAlign(Paint.Align.CENTER);
        timePaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));

        outlinePaint.setTextAlign(Paint.Align.CENTER);
        outlinePaint.setStyle(Paint.Style.STROKE);
        outlinePaint.setStrokeWidth(2.2f * density);
        outlinePaint.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));

        shadowPaint.setTextAlign(Paint.Align.CENTER);
        shadowPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));

        datePaint.setTextAlign(Paint.Align.CENTER);
        datePaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        datePaint.setColor(0xEEFFFFFF);
        datePaint.setShadowLayer(8f * density, 0f, 2f * density, 0x66000000);

        pillPaint.setAntiAlias(true);
    }

    public void setLockScreenMode(boolean enabled) {
        this.lockScreenSize = enabled;
        requestLayout();
        invalidate();
    }

    public void setBadgeText(String text) {
        this.badgeText = text == null ? "" : text;
        invalidate();
    }

    public void applyConfig(PrefsManager prefs) {
        GlassTheme theme = prefs.getTheme();
        int wpId = prefs.getWallpaperId();
        int[] cols = GlassTheme.clockColorsForWallpaper(wpId, theme, prefs.getCustomClockTop(), prefs.getCustomClockBot());
        this.colorTop = cols[0];
        this.colorBot = cols[1];
        this.accent = GlassTheme.accentForWallpaper(wpId, theme, prefs.getCustomAccent());
        this.clockStyle = prefs.getClockStyle();
        this.is24Hour = prefs.is24HourClock();
        invalidate();
    }

    public void setTilt(float tx, float ty) {
        this.tiltX = tx;
        this.tiltY = ty;
        invalidate();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        handler.post(ticker);
    }

    @Override
    protected void onDetachedFromWindow() {
        handler.removeCallbacks(ticker);
        super.onDetachedFromWindow();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int w = MeasureSpec.getSize(widthMeasureSpec);
        int desiredH = Math.round((lockScreenSize ? 196f : 126f) * density);
        setMeasuredDimension(w, resolveSize(desiredH, heightMeasureSpec));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;

        Date now = new Date();
        String dateStr = new SimpleDateFormat("EEE, d MMMM", Locale.getDefault()).format(now);
        String hourStr = new SimpleDateFormat(is24Hour ? "HH" : "hh", Locale.getDefault()).format(now);
        String minStr = new SimpleDateFormat("mm", Locale.getDefault()).format(now);
        String timeStr = hourStr + ":" + minStr;

        float px = tiltX * 6f * density;
        float py = tiltY * 4f * density;
        float cx = w * 0.5f + px;

        // Date above clock
        float dateSize = (lockScreenSize ? 15f : 12.5f) * density;
        datePaint.setTextSize(dateSize);
        datePaint.setColor(GlassTheme.withAlpha(colorTop, 235));
        float dateY = lockScreenSize ? h * 0.20f + py * 0.5f : h * 0.23f + py * 0.5f;
        canvas.drawText(dateStr.toUpperCase(Locale.getDefault()), cx, dateY, datePaint);

        if (clockStyle == PrefsManager.CLOCK_STACKED) {
            float big = (lockScreenSize ? 76f : 48f) * density;
            timePaint.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
            timePaint.setTextSize(big);
            timePaint.setShader(new LinearGradient(cx, dateY, cx, h * 0.9f, colorTop, colorBot, Shader.TileMode.CLAMP));
            timePaint.setShadowLayer(14f * density, 0f, 5f * density, GlassTheme.withAlpha(accent, 90));
            canvas.drawText(hourStr, cx, h * 0.56f + py, timePaint);
            timePaint.setAlpha(205);
            canvas.drawText(minStr, cx, h * 0.90f + py, timePaint);
            timePaint.setAlpha(255);
            timePaint.setShader(null);
            timePaint.setShadowLayer(0f, 0f, 0f, 0);
            return;
        }

        float timeSize = (lockScreenSize ? 92f : 68f) * density;
        float baseLine = (lockScreenSize ? h * 0.72f : h * 0.80f) + py;

        switch (clockStyle) {
            case PrefsManager.CLOCK_OUTLINE:
                outlinePaint.setTextSize(timeSize);
                outlinePaint.setStrokeWidth((lockScreenSize ? 2.6f : 2.1f) * density);
                outlinePaint.setShader(new LinearGradient(cx, baseLine - timeSize, cx, baseLine, colorTop, colorBot, Shader.TileMode.CLAMP));
                canvas.drawText(timeStr, cx, baseLine, outlinePaint);
                outlinePaint.setShader(null);
                timePaint.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
                timePaint.setTextSize(timeSize);
                timePaint.setColor(GlassTheme.withAlpha(colorTop, 56));
                canvas.drawText(timeStr, cx, baseLine, timePaint);
                break;

            case PrefsManager.CLOCK_MINIMAL:
                timePaint.setTypeface(Typeface.create("sans-serif-thin", Typeface.NORMAL));
                timePaint.setTextSize(timeSize * 0.96f);
                timePaint.setShader(new LinearGradient(cx, baseLine - timeSize, cx, baseLine, colorTop, colorBot, Shader.TileMode.CLAMP));
                timePaint.setShadowLayer(12f * density, 0f, 3f * density, 0x55000000);
                canvas.drawText(timeStr, cx, baseLine, timePaint);
                timePaint.setShader(null);
                timePaint.setShadowLayer(0f, 0f, 0f, 0);
                break;

            case PrefsManager.CLOCK_GLASS_BOLD:
                timePaint.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
                timePaint.setTextSize(timeSize);
                timePaint.setShader(new LinearGradient(cx, baseLine - timeSize, cx, baseLine, colorTop, colorBot, Shader.TileMode.CLAMP));
                timePaint.setShadowLayer(18f * density, 0f, 6f * density, GlassTheme.withAlpha(accent, 95));
                canvas.drawText(timeStr, cx, baseLine, timePaint);
                timePaint.setShader(null);
                timePaint.setShadowLayer(0f, 0f, 0f, 0);
                break;

            case PrefsManager.CLOCK_LAYERED:
            default:
                // Back frosted depth shadow offset opposite to tilt
                shadowPaint.setTextSize(timeSize);
                shadowPaint.setColor(GlassTheme.withAlpha(accent, 82));
                canvas.drawText(timeStr, cx - px * 0.85f, baseLine + 4f * density - py * 0.5f, shadowPaint);

                // Translucent liquid glass body fill
                timePaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
                timePaint.setTextSize(timeSize);
                timePaint.setShader(new LinearGradient(
                        cx, baseLine - timeSize * 0.95f,
                        cx, baseLine + 4f * density,
                        new int[] {
                                GlassTheme.withAlpha(colorTop, 250),
                                GlassTheme.withAlpha(colorBot, 175),
                                GlassTheme.withAlpha(colorTop, 220)
                        },
                        new float[] { 0f, 0.55f, 1f },
                        Shader.TileMode.CLAMP));
                timePaint.setShadowLayer(16f * density, 0f, 4f * density, 0x4D000000);
                canvas.drawText(timeStr, cx, baseLine, timePaint);
                timePaint.setShader(null);
                timePaint.setShadowLayer(0f, 0f, 0f, 0);

                // Crisp specular glass outline
                outlinePaint.setTypeface(timePaint.getTypeface());
                outlinePaint.setTextSize(timeSize);
                outlinePaint.setStrokeWidth(1.0f * density);
                outlinePaint.setColor(GlassTheme.withAlpha(0xFFFFFFFF, 140));
                canvas.drawText(timeStr, cx, baseLine, outlinePaint);
                break;
        }

        // Optional status/matching pill badge on Lock Screen
        if (!badgeText.isEmpty() && lockScreenSize) {
            datePaint.setTextSize(11f * density);
            float bw = datePaint.measureText(badgeText) + 28f * density;
            float bh = 24f * density;
            float by = baseLine + 16f * density;
            pillPaint.setColor(GlassTheme.withAlpha(0xFFFFFFFF, 34));
            canvas.drawRoundRect(cx - bw / 2f, by, cx + bw / 2f, by + bh, bh / 2f, bh / 2f, pillPaint);
            datePaint.setColor(GlassTheme.withAlpha(colorTop, 220));
            canvas.drawText(badgeText, cx, by + bh * 0.68f, datePaint);
        }
    }
}

package com.liquidglass.launcher.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.OvershootInterpolator;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.liquidglass.launcher.core.AppInfo;
import com.liquidglass.launcher.core.GlassIconFactory;
import com.liquidglass.launcher.core.GlassTheme;
import com.liquidglass.launcher.core.PrefsManager;

/**
 * Individual Liquid Glass App Icon with live sheen/bubble/tilt/pulse animations
 * and smooth spring-squish press feedback.
 */
public final class GlassIconView extends LinearLayout {

    private final AppInfo app;
    private final IconSurface iconSurface;
    private final TextView labelView;
    private final float density;
    private int animMode = PrefsManager.ICON_ANIM_BREATHE;
    private float phaseOffset;
    private float tiltX = 0f, tiltY = 0f;

    public GlassIconView(Context context, AppInfo app, int iconSizePx,
                         int shape, GlassTheme theme, boolean showLabel, int animMode) {
        super(context);
        this.app = app;
        this.density = context.getResources().getDisplayMetrics().density;
        this.animMode = animMode;
        this.phaseOffset = ((app.key.hashCode() & 0xFF) / 255f) * 6.283f;

        setOrientation(VERTICAL);
        setGravity(Gravity.CENTER_HORIZONTAL | Gravity.TOP);
        setClipChildren(false);
        setClipToPadding(false);
        setPadding(dp(2), dp(4), dp(2), dp(2));

        iconSurface = new IconSurface(context, app.glassIcon, shape, theme.accentColor);
        LayoutParams ip = new LayoutParams(iconSizePx, iconSizePx);
        ip.gravity = Gravity.CENTER_HORIZONTAL;
        addView(iconSurface, ip);

        labelView = new TextView(context);
        labelView.setText(app.label);
        labelView.setTextColor(theme.textPrimary);
        labelView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.2f);
        labelView.setSingleLine(true);
        labelView.setEllipsize(TextUtils.TruncateAt.END);
        labelView.setGravity(Gravity.CENTER);
        labelView.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        labelView.setShadowLayer(6f * density, 0f, 1.5f * density, 0xAA000000);
        LayoutParams lp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(4);
        labelView.setVisibility(showLabel ? VISIBLE : GONE);
        addView(labelView, lp);
    }

    public AppInfo getAppInfo() {
        return app;
    }

    public void updateLiveFrame(float timeSec, float globalTiltX, float globalTiltY) {
        this.tiltX = globalTiltX;
        this.tiltY = globalTiltY;
        if (animMode == PrefsManager.ICON_ANIM_NONE) {
            setTranslationY(0f);
            return;
        }
        if (animMode == PrefsManager.ICON_ANIM_FLOAT) {
            float dy = (float) Math.sin(timeSec * 1.6f + phaseOffset) * 3.2f * density;
            setTranslationY(dy);
        } else if (animMode == PrefsManager.ICON_ANIM_PULSE) {
            float s = 1f + 0.025f * (float) Math.sin(timeSec * 2.2f + phaseOffset);
            iconSurface.setScaleX(s);
            iconSurface.setScaleY(s);
        } else {
            setTranslationY(0f);
        }
        iconSurface.setShimmerState(timeSec, phaseOffset, animMode, globalTiltX, globalTiltY);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                animate().scaleX(0.86f).scaleY(0.86f).setDuration(95)
                        .setInterpolator(null).start();
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                animate().scaleX(1f).scaleY(1f).setDuration(260)
                        .setInterpolator(new OvershootInterpolator(2.1f)).start();
                break;
        }
        return super.onTouchEvent(event);
    }

    private int dp(int v) {
        return Math.round(v * density);
    }

    private static final class IconSurface extends View {
        private final Bitmap bmp;
        private final int shape;
        private final int accent;
        private final Paint bmpPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Paint sheenPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF dst = new RectF();
        private final RectF body = new RectF();
        private Path clip;
        private float shimmerProgress = -1f;
        private float tiltX = 0f, tiltY = 0f;
        private int mode = PrefsManager.ICON_ANIM_BREATHE;

        IconSurface(Context ctx, Bitmap bmp, int shape, int accent) {
            super(ctx);
            this.bmp = bmp;
            this.shape = shape;
            this.accent = accent;
        }

        void setShimmerState(float timeSec, float phase, int animMode, float tx, float ty) {
            this.mode = animMode;
            this.tiltX = tx;
            this.tiltY = ty;
            if (animMode == PrefsManager.ICON_ANIM_BREATHE) {
                float cycle = (timeSec * 0.28f + phase * 0.16f) % 3.2f;
                shimmerProgress = cycle < 1.0f ? cycle : -1f;
                invalidate();
            } else if (animMode == PrefsManager.ICON_ANIM_TILT) {
                invalidate();
            }
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            dst.set(0, 0, w, h);
            float pad = w * 0.08f;
            body.set(pad, pad, w - pad, h - pad);
            clip = GlassIconFactory.buildShapePath(body, shape);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            if (bmp != null && !bmp.isRecycled()) {
                canvas.drawBitmap(bmp, null, dst, bmpPaint);
            }
            if (clip == null) return;

            if (mode == PrefsManager.ICON_ANIM_BREATHE && shimmerProgress >= 0f && shimmerProgress <= 1f) {
                canvas.save();
                canvas.clipPath(clip);
                float sx = -body.width() * 0.55f + shimmerProgress * body.width() * 2.1f;
                sheenPaint.setShader(new LinearGradient(
                        sx, body.top, sx + body.width() * 0.62f, body.bottom,
                        new int[] {
                                Color.TRANSPARENT,
                                0x4460F2FF,
                                0x62FFFFFF,
                                0x44FF7CE6,
                                Color.TRANSPARENT
                        },
                        new float[] { 0f, 0.28f, 0.5f, 0.72f, 1f },
                        Shader.TileMode.CLAMP));
                canvas.drawRect(body, sheenPaint);
                sheenPaint.setShader(null);
                canvas.restore();
            } else if (mode == PrefsManager.ICON_ANIM_TILT && (Math.abs(tiltX) > 0.02f || Math.abs(tiltY) > 0.02f)) {
                canvas.save();
                canvas.clipPath(clip);
                float cx = body.centerX() + tiltX * body.width() * 0.45f;
                float cy = body.centerY() + tiltY * body.height() * 0.45f;
                sheenPaint.setShader(new LinearGradient(
                        cx - body.width() * 0.55f, cy - body.height() * 0.55f,
                        cx + body.width() * 0.55f, cy + body.height() * 0.55f,
                        new int[] { 0x4876F6FF, 0x33FFFFFF, Color.TRANSPARENT, 0x36FF80E2 },
                        new float[] { 0f, 0.28f, 0.62f, 1f },
                        Shader.TileMode.CLAMP));
                canvas.drawRect(body, sheenPaint);
                sheenPaint.setShader(null);
                canvas.restore();
            }
        }
    }
}

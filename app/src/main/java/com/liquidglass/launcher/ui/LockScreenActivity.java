package com.liquidglass.launcher.ui;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.BatteryManager;
import android.os.Bundle;
import android.provider.MediaStore;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup.LayoutParams;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.liquidglass.launcher.core.DeviceProfiler;
import com.liquidglass.launcher.core.GlassTheme;
import com.liquidglass.launcher.core.PrefsManager;
import com.liquidglass.launcher.graphics.DepthClockView;
import com.liquidglass.launcher.graphics.GlassDrawable;
import com.liquidglass.launcher.graphics.LiveWallpaperView;
import com.liquidglass.launcher.graphics.TiltSensorManager;
import com.liquidglass.launcher.graphics.WaterDropOverlay;

/**
 * Full-screen Liquid Glass Lock Screen companion.
 * Displays the EXACT same wallpaper, depth parallax, and wallpaper-matched Depth Clock as Home Screen.
 * Supports smooth slide-up water-drop unlock and quick Camera / Dialer shortcuts.
 */
public final class LockScreenActivity extends Activity {

    private PrefsManager prefs;
    private DeviceProfiler profiler;
    private LiveWallpaperView wpView;
    private DepthClockView clockView;
    private TiltSensorManager tiltSensor;
    private WaterDropOverlay ripples;
    private LinearLayout unlockContainer;
    private float downY = 0f;
    private float density;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        density = getResources().getDisplayMetrics().density;
        prefs = new PrefsManager(this);
        profiler = DeviceProfiler.create(this, prefs);

        Window w = getWindow();
        w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS
                | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        w.setStatusBarColor(Color.TRANSPARENT);
        w.setNavigationBarColor(Color.TRANSPARENT);
        w.getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);

        GlassTheme theme = prefs.getTheme();
        int wpAccent = GlassTheme.accentForWallpaper(prefs.getWallpaperId(), theme, prefs.getCustomAccent());

        FrameLayout root = new FrameLayout(this);

        // Background live depth wallpaper (same as Home Screen!)
        wpView = new LiveWallpaperView(this);
        wpView.applyConfig(prefs, profiler.liveWallpaperFpsMs);
        root.addView(wpView, fullMatch());

        // Matching Depth Clock placed cleanly in upper sky zone
        clockView = new DepthClockView(this);
        clockView.setLockScreenMode(true);
        clockView.applyConfig(prefs);
        clockView.setBadgeText(getBatteryBadge());
        FrameLayout.LayoutParams clockLp = new FrameLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        clockLp.gravity = Gravity.TOP;
        clockLp.topMargin = dp(86);
        root.addView(clockView, clockLp);

        // Glass notification/status card
        LinearLayout glassCard = new LinearLayout(this);
        glassCard.setOrientation(LinearLayout.VERTICAL);
        glassCard.setPadding(dp(18), dp(14), dp(18), dp(14));
        glassCard.setBackground(new GlassDrawable(theme, dp(24)).setOpacityScale(0.92f).setAccentOverride(wpAccent));
        glassCard.addView(text("LiquidGlass Lock UI", 13f, wpAccent, true));
        glassCard.addView(text("Wallpaper & Depth Clock synced with Home Screen • " + profiler.deviceLabel,
                11.5f, theme.textPrimary, false));

        FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        cardLp.gravity = Gravity.BOTTOM;
        cardLp.setMargins(dp(20), 0, dp(20), dp(146));
        root.addView(glassCard, cardLp);

        // Bottom unlock bar + corner Glass Dialer & Camera buttons
        unlockContainer = new LinearLayout(this);
        unlockContainer.setOrientation(LinearLayout.VERTICAL);
        unlockContainer.setGravity(Gravity.CENTER_HORIZONTAL);

        LinearLayout cornerRow = new LinearLayout(this);
        cornerRow.setGravity(Gravity.CENTER_VERTICAL);
        cornerRow.setPadding(dp(26), 0, dp(26), dp(18));

        TextView dialBtn = makeRoundShortcut("☎", theme, wpAccent, v -> {
            startActivity(new Intent(this, DialerActivity.class));
            finish();
        });
        cornerRow.addView(dialBtn, new LinearLayout.LayoutParams(dp(54), dp(54)));

        TextView hint = text("⌃  " + prefs.getLockTagline(), 12.5f, 0xEEFFFFFF, true);
        hint.setGravity(Gravity.CENTER);
        cornerRow.addView(hint, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

        TextView camBtn = makeRoundShortcut("◉", theme, wpAccent, v -> {
            try {
                startActivity(new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA));
            } catch (Throwable ignored) {}
            finish();
        });
        cornerRow.addView(camBtn, new LinearLayout.LayoutParams(dp(54), dp(54)));
        unlockContainer.addView(cornerRow, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        // Sleek glass home bar pill
        View pill = new View(this);
        pill.setBackground(new GlassDrawable(theme, dp(4)).setOpacityScale(2.1f));
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(dp(136), dp(6));
        pp.bottomMargin = dp(24);
        unlockContainer.addView(pill, pp);

        FrameLayout.LayoutParams uLp = new FrameLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        uLp.gravity = Gravity.BOTTOM;
        root.addView(unlockContainer, uLp);

        ripples = new WaterDropOverlay(this);
        ripples.configure(prefs.isWaterDropEnabled(), prefs.getWaterDropIntensity(), profiler.maxWaterParticles, wpAccent);
        root.addView(ripples, fullMatch());

        root.setOnTouchListener((v, ev) -> {
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downY = ev.getY();
                    ripples.spawnDrop(ev.getX(), ev.getY(), false);
                    return true;
                case MotionEvent.ACTION_MOVE: {
                    float dy = ev.getY() - downY;
                    if (dy < 0) {
                        clockView.setTranslationY(dy * 0.35f);
                        unlockContainer.setTranslationY(dy * 0.5f);
                        float fade = Math.max(0.2f, 1f + dy / (v.getHeight() * 0.5f));
                        root.setAlpha(fade);
                    }
                    return true;
                }
                case MotionEvent.ACTION_UP: {
                    float dy = ev.getY() - downY;
                    if (dy < -dp(95)) {
                        ripples.spawnDrop(ev.getX(), ev.getY(), true);
                        root.animate().alpha(0f).setDuration(220).withEndAction(this::finish).start();
                    } else {
                        clockView.animate().translationY(0f).setDuration(220).start();
                        unlockContainer.animate().translationY(0f).setDuration(220).start();
                        root.animate().alpha(1f).setDuration(220).start();
                    }
                    return true;
                }
            }
            return false;
        });

        tiltSensor = new TiltSensorManager(this);
        tiltSensor.setListener((tx, ty) -> {
            wpView.setTilt(tx, ty);
            clockView.setTilt(tx, ty);
        });

        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (profiler.allowGyroTilt && tiltSensor != null) tiltSensor.start();
        if (wpView != null) wpView.setAnimating(true);
    }

    @Override
    protected void onPause() {
        if (tiltSensor != null) tiltSensor.stop();
        if (wpView != null) wpView.setAnimating(false);
        super.onPause();
    }

    private String getBatteryBadge() {
        try {
            BatteryManager bm = (BatteryManager) getSystemService(BATTERY_SERVICE);
            int pct = bm != null ? bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) : 100;
            return "🔋 " + pct + "%  •  " + PrefsManager.WALLPAPER_NAMES[Math.max(0, Math.min(PrefsManager.WALLPAPER_NAMES.length - 1, prefs.getWallpaperId()))];
        } catch (Throwable e) {
            return "LiquidGlass Sync";
        }
    }

    private TextView makeRoundShortcut(String glyph, GlassTheme theme, int accent, View.OnClickListener l) {
        TextView tv = text(glyph, 21f, 0xFFFFFFFF, true);
        tv.setGravity(Gravity.CENTER);
        tv.setBackground(new GlassDrawable(theme, dp(27)).setOpacityScale(1.1f).setAccentOverride(accent));
        tv.setOnClickListener(l);
        return tv;
    }

    private TextView text(String s, float sp, int color, boolean bold) {
        TextView tv = new TextView(this);
        tv.setText(s);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        tv.setTextColor(color);
        tv.setTypeface(Typeface.create("sans-serif-medium", bold ? Typeface.BOLD : Typeface.NORMAL));
        return tv;
    }

    private FrameLayout.LayoutParams fullMatch() {
        return new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT);
    }

    private int dp(int v) { return Math.round(v * density); }
}

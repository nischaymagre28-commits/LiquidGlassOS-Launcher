package com.liquidglass.launcher.ui;

import android.service.dreams.DreamService;
import android.view.Gravity;
import android.widget.FrameLayout;

import com.liquidglass.launcher.core.DeviceProfiler;
import com.liquidglass.launcher.core.PrefsManager;
import com.liquidglass.launcher.graphics.DepthClockView;
import com.liquidglass.launcher.graphics.LiveWallpaperView;

/**
 * Official Android Daydream / Screensaver showing the matching Liquid Glass wallpaper & Depth Clock.
 */
public final class GlassDreamService extends DreamService {

    @Override
    public void onAttachedToWindow() {
        super.onAttachedToWindow();
        setInteractive(false);
        setFullscreen(true);

        PrefsManager prefs = new PrefsManager(this);
        DeviceProfiler profiler = DeviceProfiler.create(this, prefs);

        FrameLayout root = new FrameLayout(this);
        LiveWallpaperView wp = new LiveWallpaperView(this);
        wp.applyConfig(prefs, profiler.liveWallpaperFpsMs);
        root.addView(wp, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        DepthClockView clock = new DepthClockView(this);
        clock.setLockScreenMode(true);
        clock.applyConfig(prefs);
        clock.setBadgeText("LiquidGlass Always-On");
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        clp.gravity = Gravity.CENTER;
        root.addView(clock, clp);

        setContentView(root);
    }
}

package com.liquidglass.launcher.core;

import android.app.ActivityManager;
import android.content.Context;
import android.os.Build;
import android.view.Display;
import android.view.WindowManager;

/**
 * Detects device capabilities (including Google Pixel 10a vs Realme C83 / low-RAM Android devices)
 * and tunes rendering parameters for buttery-smooth, lag-free performance.
 */
public final class DeviceProfiler {

    public final String manufacturer;
    public final String model;
    public final String deviceLabel;
    public final int androidSdk;
    public final long totalRamMb;
    public final float maxRefreshHz;
    public final boolean isLowRam;
    public final boolean isPixel;
    public final boolean isRealme;

    public final boolean useRenderEffectBlur;
    public final int liveWallpaperFpsMs;
    public final int maxWaterParticles;
    public final boolean allowIconShimmer;
    public final boolean allowGyroTilt;
    public final String activeProfileName;

    private DeviceProfiler(Context ctx, PrefsManager prefs) {
        manufacturer = Build.MANUFACTURER != null ? Build.MANUFACTURER : "Android";
        model = Build.MODEL != null ? Build.MODEL : "Phone";
        androidSdk = Build.VERSION.SDK_INT;

        String lower = (manufacturer + " " + model).toLowerCase();
        isPixel = lower.contains("pixel") || lower.contains("google");
        isRealme = lower.contains("realme") || lower.contains("rmx");

        ActivityManager am = (ActivityManager) ctx.getSystemService(Context.ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        if (am != null) {
            am.getMemoryInfo(mi);
            totalRamMb = mi.totalMem / (1024L * 1024L);
            isLowRam = am.isLowRamDevice() || totalRamMb < 4800L;
        } else {
            totalRamMb = 4096L;
            isLowRam = false;
        }

        float hz = 60f;
        try {
            WindowManager wm = (WindowManager) ctx.getSystemService(Context.WINDOW_SERVICE);
            if (wm != null) {
                Display d = wm.getDefaultDisplay();
                if (d != null) {
                    hz = d.getRefreshRate();
                    if (Build.VERSION.SDK_INT >= 23) {
                        for (Display.Mode m : d.getSupportedModes()) {
                            if (m.getRefreshRate() > hz) hz = m.getRefreshRate();
                        }
                    }
                }
            }
        } catch (Throwable ignored) {}
        maxRefreshHz = hz;

        if (isPixel) {
            deviceLabel = model + " • Pixel Glass";
        } else if (isRealme) {
            deviceLabel = model + " • Realme Smooth";
        } else {
            deviceLabel = manufacturer + " " + model;
        }

        int mode = prefs.getPerfProfile();
        if (mode == PrefsManager.PERF_AUTO) {
            if (isRealme || isLowRam) {
                mode = PrefsManager.PERF_SMOOTH;
            } else if (isPixel || (maxRefreshHz >= 90f && totalRamMb >= 6000L)) {
                mode = PrefsManager.PERF_ULTRA;
            } else {
                mode = PrefsManager.PERF_SMOOTH;
            }
        }

        switch (mode) {
            case PrefsManager.PERF_ULTRA:
                useRenderEffectBlur = androidSdk >= 31 && prefs.getBlurStrength() > 0;
                liveWallpaperFpsMs = maxRefreshHz >= 110f ? 16 : 20;
                maxWaterParticles = 28;
                allowIconShimmer = true;
                allowGyroTilt = prefs.isDepthParallax();
                activeProfileName = "Ultra 120Hz Glass";
                break;
            case PrefsManager.PERF_BATTERY:
                useRenderEffectBlur = false;
                liveWallpaperFpsMs = 50;
                maxWaterParticles = 8;
                allowIconShimmer = false;
                allowGyroTilt = false;
                activeProfileName = "Battery Saver";
                break;
            case PrefsManager.PERF_SMOOTH:
            default:
                useRenderEffectBlur = false;
                liveWallpaperFpsMs = 24;
                maxWaterParticles = 14;
                allowIconShimmer = true;
                allowGyroTilt = prefs.isDepthParallax();
                activeProfileName = "Smooth Lag-Free";
                break;
        }
    }

    public static DeviceProfiler create(Context ctx, PrefsManager prefs) {
        return new DeviceProfiler(ctx, prefs);
    }

    public String getRamString() {
        return String.format("%.1f GB RAM", totalRamMb / 1024f);
    }
}

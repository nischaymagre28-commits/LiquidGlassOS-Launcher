package com.liquidglass.launcher.core;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Persistent user preferences for LiquidGlass OS Launcher.
 * Drives Home Screen, Control Panel, Dial Pad, Lock Screen, Live Wallpaper, and Settings simultaneously.
 */
public final class PrefsManager {

    private static final String PREF_NAME = "liquidglass_prefs";

    // Wallpaper IDs
    public static final int WALLPAPER_AURORA   = 0;
    public static final int WALLPAPER_OCEAN    = 1;
    public static final int WALLPAPER_RAINDROP = 2;
    public static final int WALLPAPER_NEBULA   = 3;
    public static final int WALLPAPER_PEAKS    = 4;
    public static final int WALLPAPER_DUNES    = 5;
    public static final int WALLPAPER_CUSTOM   = 100;

    // Icon shapes
    public static final int SHAPE_SQUIRCLE = 0;
    public static final int SHAPE_CIRCLE   = 1;
    public static final int SHAPE_PRISM    = 2;
    public static final int SHAPE_PEBBLE   = 3;
    public static final int SHAPE_CRYSTAL  = 4;

    // Icon live animations
    public static final int ICON_ANIM_BREATHE  = 0;
    public static final int ICON_ANIM_TILT     = 1;
    public static final int ICON_ANIM_FLOAT    = 2;
    public static final int ICON_ANIM_PULSE    = 3;
    public static final int ICON_ANIM_NONE     = 4;

    // Page transitions
    public static final int TRANS_WATER_DROP = 0;
    public static final int TRANS_LIQUID     = 1;
    public static final int TRANS_PARALLAX   = 2;
    public static final int TRANS_DEPTH_ZOOM = 3;
    public static final int TRANS_CUBE       = 4;
    public static final int TRANS_CYLINDER   = 5;
    public static final int TRANS_FADE_BLUR  = 6;
    public static final int TRANS_FLIP       = 7;

    // Depth clock styles
    public static final int CLOCK_GLASS_BOLD  = 0;
    public static final int CLOCK_OUTLINE     = 1;
    public static final int CLOCK_MINIMAL     = 2;
    public static final int CLOCK_LAYERED     = 3;
    public static final int CLOCK_STACKED     = 4;

    // Performance profiles
    public static final int PERF_AUTO    = 0;
    public static final int PERF_ULTRA   = 1; // Pixel 10a 120Hz glass
    public static final int PERF_SMOOTH  = 2; // Realme C83 zero-lag
    public static final int PERF_BATTERY = 3;

    public static final String[] WALLPAPER_NAMES = {
            "Liquid Aurora",
            "Ocean Ripples",
            "Raindrops Glass",
            "Cosmic Nebula",
            "Emerald Peaks",
            "Sunset Dunes"
    };

    public static final String[] SHAPE_NAMES = {
            "Liquid Squircle",
            "Crystal Circle",
            "Rounded Prism",
            "Water Pebble",
            "Pure Clear"
    };

    public static final String[] ICON_FINISH_NAMES = {
            "Colorful Prism",
            "Neon Crystal",
            "Clear Frost",
            "Original + Prism Rim"
    };

    public static final String[] ICON_ANIM_NAMES = {
            "Breathe Sheen",
            "Tilt Reflect",
            "Floating Drop",
            "Water Pulse",
            "Static Smooth"
    };

    public static final String[] TRANSITION_NAMES = {
            "Water Drop Wave",
            "Liquid Morph",
            "Glass Parallax",
            "Depth Zoom",
            "Crystal Cube",
            "Frosted Cylinder",
            "Soft Fade",
            "Card Flip"
    };

    public static final String[] CLOCK_STYLE_NAMES = {
            "Glass Bold",
            "Liquid Outline",
            "Minimal Thin",
            "Layered Depth",
            "Split Stack"
    };

    public static final String[] PERF_NAMES = {
            "Auto Detect",
            "Ultra 120Hz (Pixel)",
            "Smooth Lag-Free (Realme)",
            "Battery Saver"
    };

    private final SharedPreferences sp;

    public PrefsManager(Context context) {
        sp = context.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public int getThemeId() { return sp.getInt("theme_id", GlassTheme.THEME_CLEAR_CRYSTAL); }
    public void setThemeId(int id) { sp.edit().putInt("theme_id", id).apply(); }

    public GlassTheme getTheme() { return GlassTheme.byId(getThemeId()); }

    public int getWallpaperId() { return sp.getInt("wallpaper_id", WALLPAPER_AURORA); }
    public void setWallpaperId(int id) { sp.edit().putInt("wallpaper_id", id).apply(); }

    public String getCustomWallpaperPath() { return sp.getString("custom_wallpaper_path", ""); }
    public void setCustomWallpaperPath(String path) { sp.edit().putString("custom_wallpaper_path", path).apply(); }

    public int getCustomClockTop() { return sp.getInt("custom_clock_top", 0); }
    public int getCustomClockBot() { return sp.getInt("custom_clock_bot", 0); }
    public int getCustomAccent() { return sp.getInt("custom_accent", 0); }
    public void setCustomPalette(int top, int bot, int accent) {
        sp.edit()
                .putInt("custom_clock_top", top)
                .putInt("custom_clock_bot", bot)
                .putInt("custom_accent", accent)
                .apply();
    }

    public int getGlassOpacity() { return sp.getInt("glass_opacity", 38); } // 10..100
    public void setGlassOpacity(int v) { sp.edit().putInt("glass_opacity", clamp(v, 8, 95)).apply(); }

    public int getBlurStrength() { return sp.getInt("blur_strength", 65); } // 0..100
    public void setBlurStrength(int v) { sp.edit().putInt("blur_strength", clamp(v, 0, 100)).apply(); }

    public int getIconShape() { return sp.getInt("icon_shape", SHAPE_SQUIRCLE); }
    public void setIconShape(int v) { sp.edit().putInt("icon_shape", v).apply(); }

    public int getIconGlassMode() { return sp.getInt("icon_glass_mode", 0); } // 0=Full Liquid Glass, 1=Clear Frost, 2=Original+Glass Rim
    public void setIconGlassMode(int v) { sp.edit().putInt("icon_glass_mode", v).apply(); }

    public int getIconSizeDp() { return sp.getInt("icon_size_dp", 58); }
    public void setIconSizeDp(int v) { sp.edit().putInt("icon_size_dp", clamp(v, 44, 72)).apply(); }

    public int getIconAnim() { return sp.getInt("icon_anim", ICON_ANIM_BREATHE); }
    public void setIconAnim(int v) { sp.edit().putInt("icon_anim", v).apply(); }

    public boolean isShowLabels() { return sp.getBoolean("show_labels", true); }
    public void setShowLabels(boolean v) { sp.edit().putBoolean("show_labels", v).apply(); }

    public int getGridColumns() { return sp.getInt("grid_cols", 4); }
    public void setGridColumns(int v) { sp.edit().putInt("grid_cols", clamp(v, 4, 5)).apply(); }

    public int getGridRows() { return sp.getInt("grid_rows", 5); }
    public void setGridRows(int v) { sp.edit().putInt("grid_rows", clamp(v, 4, 6)).apply(); }

    public int getTransition() { return sp.getInt("transition", TRANS_WATER_DROP); }
    public void setTransition(int v) { sp.edit().putInt("transition", v).apply(); }

    public boolean isWaterDropEnabled() { return sp.getBoolean("water_drop", true); }
    public void setWaterDropEnabled(boolean v) { sp.edit().putBoolean("water_drop", v).apply(); }

    public int getWaterDropIntensity() { return sp.getInt("water_drop_intensity", 75); }
    public void setWaterDropIntensity(int v) { sp.edit().putInt("water_drop_intensity", clamp(v, 15, 100)).apply(); }

    public boolean isDepthParallax() { return sp.getBoolean("depth_parallax", true); }
    public void setDepthParallax(boolean v) { sp.edit().putBoolean("depth_parallax", v).apply(); }

    public int getClockStyle() { return sp.getInt("clock_style", CLOCK_LAYERED); }
    public void setClockStyle(int v) { sp.edit().putInt("clock_style", v).apply(); }

    public boolean isSyncLockClock() { return sp.getBoolean("sync_lock_clock", true); }
    public void setSyncLockClock(boolean v) { sp.edit().putBoolean("sync_lock_clock", v).apply(); }

    public boolean isDoubleTapLock() { return sp.getBoolean("double_tap_lock", true); }
    public void setDoubleTapLock(boolean v) { sp.edit().putBoolean("double_tap_lock", v).apply(); }

    public boolean is24HourClock() { return sp.getBoolean("clock_24h", false); }
    public void set24HourClock(boolean v) { sp.edit().putBoolean("clock_24h", v).apply(); }

    public boolean isHapticsEnabled() { return sp.getBoolean("haptics", true); }
    public void setHapticsEnabled(boolean v) { sp.edit().putBoolean("haptics", v).apply(); }

    public int getPerfProfile() { return sp.getInt("perf_profile", PERF_AUTO); }
    public void setPerfProfile(int v) { sp.edit().putInt("perf_profile", v).apply(); }

    public boolean isShowSearchPill() { return sp.getBoolean("show_search_pill", true); }
    public void setShowSearchPill(boolean v) { sp.edit().putBoolean("show_search_pill", v).apply(); }

    public boolean isShowDock() { return sp.getBoolean("show_dock", true); }
    public void setShowDock(boolean v) { sp.edit().putBoolean("show_dock", v).apply(); }

    public boolean isUseSystemWallpaper() { return sp.getBoolean("use_system_wp", false); }
    public void setUseSystemWallpaper(boolean v) { sp.edit().putBoolean("use_system_wp", v).apply(); }

    public String getQuickNote() { return sp.getString("quick_note", ""); }
    public void setQuickNote(String note) { sp.edit().putString("quick_note", note).apply(); }

    public String getLockTagline() { return sp.getString("lock_tagline", "LiquidGlass OS • Slide up to unlock"); }
    public void setLockTagline(String s) { sp.edit().putString("lock_tagline", s).apply(); }

    public Set<String> getHiddenApps() {
        return new HashSet<>(sp.getStringSet("hidden_apps", new HashSet<>()));
    }

    public void setHiddenApp(String pkg, boolean hidden) {
        Set<String> set = getHiddenApps();
        if (hidden) set.add(pkg); else set.remove(pkg);
        sp.edit().putStringSet("hidden_apps", set).apply();
    }

    public List<String> getAppOrder() {
        String raw = sp.getString("app_order", "");
        if (raw == null || raw.isEmpty()) return new ArrayList<>();
        return new ArrayList<>(Arrays.asList(raw.split("\\|")));
    }

    public void setAppOrder(List<String> keys) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < keys.size(); i++) {
            if (i > 0) sb.append('|');
            sb.append(keys.get(i));
        }
        sp.edit().putString("app_order", sb.toString()).apply();
    }

    public List<String> getDockApps() {
        String raw = sp.getString("dock_apps", "");
        if (raw == null || raw.isEmpty()) return new ArrayList<>();
        return new ArrayList<>(Arrays.asList(raw.split("\\|")));
    }

    public void setDockApps(List<String> keys) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < keys.size(); i++) {
            if (i > 0) sb.append('|');
            sb.append(keys.get(i));
        }
        sp.edit().putString("dock_apps", sb.toString()).apply();
    }

    public long getPrefsVersion() {
        return sp.getLong("version", 0L);
    }

    public void bumpVersion() {
        sp.edit().putLong("version", getPrefsVersion() + 1L).apply();
    }

    public void registerListener(SharedPreferences.OnSharedPreferenceChangeListener l) {
        sp.registerOnSharedPreferenceChangeListener(l);
    }

    public void unregisterListener(SharedPreferences.OnSharedPreferenceChangeListener l) {
        sp.unregisterOnSharedPreferenceChangeListener(l);
    }

    private static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }
}

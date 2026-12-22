package com.liquidglass.launcher.core;

import android.content.ComponentName;
import android.graphics.Bitmap;

/**
 * Represents a launchable app or built-in LiquidGlass OS companion tile on the Home Screen.
 */
public final class AppInfo {

    public static final String BUILTIN_DIALER   = "builtin://dialer";
    public static final String BUILTIN_SETTINGS = "builtin://settings";
    public static final String BUILTIN_LOCK     = "builtin://lock";
    public static final String BUILTIN_PANEL    = "builtin://panel";

    public final String key;
    public final String label;
    public final String packageName;
    public final String className;
    public final ComponentName component;
    public final boolean isBuiltin;
    public int accentColor;
    public Bitmap glassIcon;

    public AppInfo(String key, String label, String packageName, String className,
                   boolean isBuiltin, int accentColor) {
        this.key = key;
        this.label = label;
        this.packageName = packageName;
        this.className = className;
        this.component = (!isBuiltin && packageName != null && className != null)
                ? new ComponentName(packageName, className) : null;
        this.isBuiltin = isBuiltin;
        this.accentColor = accentColor;
    }

    public boolean isSystemDialer() {
        String p = packageName == null ? "" : packageName.toLowerCase();
        String l = label == null ? "" : label.toLowerCase();
        return p.contains("dialer") || p.contains("telecom") || l.equals("phone");
    }
}

package com.liquidglass.launcher.core;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Loads all launchable apps on a background thread and caches Liquid Glass rendered icons
 * so scrolling across Home Screen pages stays completely lag-free on Pixel 10a & Realme C83.
 */
public final class AppRepository {

    public interface Callback {
        void onAppsLoaded(List<AppInfo> dockApps, List<AppInfo> gridApps);
    }

    private final Context context;
    private final GlassIconFactory iconFactory;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Map<String, Bitmap> iconCache = new HashMap<>();
    private String lastCacheSignature = "";

    public AppRepository(Context context) {
        this.context = context.getApplicationContext();
        this.iconFactory = new GlassIconFactory(this.context);
    }

    public void loadApps(PrefsManager prefs, int iconSizePx, Callback callback) {
        final GlassTheme theme = prefs.getTheme();
        final int shape = prefs.getIconShape();
        final int glassMode = prefs.getIconGlassMode();
        final int glassOpacity = prefs.getGlassOpacity();
        final String sig = theme.id + ":" + shape + ":" + glassMode + ":" + glassOpacity + ":" + iconSizePx;

        executor.execute(() -> {
            if (!sig.equals(lastCacheSignature)) {
                iconCache.clear();
                lastCacheSignature = sig;
            }

            PackageManager pm = context.getPackageManager();
            String selfPkg = context.getPackageName();
            Set<String> hidden = prefs.getHiddenApps();

            List<AppInfo> all = new ArrayList<>();

            // Add built-in Liquid Glass OS companion apps so users have instant transparent Dialer, Settings, Lock, Panel
            all.add(makeBuiltin(AppInfo.BUILTIN_DIALER, "Glass Dialer", 0xFF42F59B, theme, shape, glassMode, glassOpacity, iconSizePx));
            all.add(makeBuiltin(AppInfo.BUILTIN_PANEL, "Control Panel", 0xFF5CEBFF, theme, shape, glassMode, glassOpacity, iconSizePx));
            all.add(makeBuiltin(AppInfo.BUILTIN_SETTINGS, "Glass Settings", 0xFF6EC8FF, theme, shape, glassMode, glassOpacity, iconSizePx));
            all.add(makeBuiltin(AppInfo.BUILTIN_LOCK, "Lock Screen", 0xFFB088FF, theme, shape, glassMode, glassOpacity, iconSizePx));

            Intent intent = new Intent(Intent.ACTION_MAIN);
            intent.addCategory(Intent.CATEGORY_LAUNCHER);
            List<ResolveInfo> resolved = pm.queryIntentActivities(intent, 0);

            List<AppInfo> installed = new ArrayList<>();
            Map<String, ResolveInfo> resolveMap = new HashMap<>();
            for (ResolveInfo ri : resolved) {
                if (ri.activityInfo == null) continue;
                String pkg = ri.activityInfo.packageName;
                if (selfPkg.equals(pkg)) continue;
                if (hidden.contains(pkg)) continue;
                String cls = ri.activityInfo.name;
                String key = pkg + "/" + cls;
                if (resolveMap.containsKey(key)) continue;
                resolveMap.put(key, ri);
                CharSequence labelCs = ri.loadLabel(pm);
                String label = labelCs != null ? labelCs.toString().trim() : pkg;
                AppInfo info = new AppInfo(key, label, pkg, cls, false, theme.accentColor);
                Bitmap cached = iconCache.get(key);
                if (cached == null) {
                    try {
                        Drawable dr = ri.loadIcon(pm);
                        cached = iconFactory.renderGlassIcon(dr, null, iconSizePx, theme, shape, glassMode, glassOpacity);
                        iconCache.put(key, cached);
                    } catch (Throwable ignored) {}
                }
                info.glassIcon = cached;
                installed.add(info);
            }

            Collator collator = Collator.getInstance();
            Collections.sort(installed, (a, b) -> collator.compare(a.label, b.label));
            all.addAll(installed);

            // Reorder according to user's custom drag-and-drop home screen order
            List<String> savedOrder = prefs.getAppOrder();
            if (!savedOrder.isEmpty()) {
                Map<String, AppInfo> byKey = new HashMap<>();
                for (AppInfo a : all) byKey.put(a.key, a);
                List<AppInfo> ordered = new ArrayList<>();
                for (String k : savedOrder) {
                    AppInfo hit = byKey.remove(k);
                    if (hit != null) ordered.add(hit);
                }
                ordered.addAll(byKey.values());
                all = ordered;
            }

            // Pick 4 dock apps (user-saved or smart defaults: Glass Dialer, Messages/Browser, Camera, Glass Settings)
            List<String> savedDock = prefs.getDockApps();
            Map<String, AppInfo> map = new HashMap<>();
            for (AppInfo a : all) map.put(a.key, a);

            List<AppInfo> dock = new ArrayList<>();
            if (!savedDock.isEmpty()) {
                for (String k : savedDock) {
                    if (dock.size() >= 4) break;
                    AppInfo hit = map.get(k);
                    if (hit != null && !dock.contains(hit)) dock.add(hit);
                }
            }
            if (dock.isEmpty()) {
                addIfPresent(dock, map, AppInfo.BUILTIN_DIALER);
                addFirstMatching(dock, all, "messag", "sms", "whatsapp", "telegram");
                addFirstMatching(dock, all, "camera");
                addIfPresent(dock, map, AppInfo.BUILTIN_SETTINGS);
                for (AppInfo a : all) {
                    if (dock.size() >= 4) break;
                    if (!dock.contains(a)) dock.add(a);
                }
            }

            // Remove dock apps from grid so NO duplicates appear (iOS-style home screen only!)
            List<AppInfo> grid = new ArrayList<>();
            for (AppInfo a : all) {
                if (!dock.contains(a)) grid.add(a);
            }

            final List<AppInfo> finalDock = dock;
            final List<AppInfo> finalGrid = grid;
            mainHandler.post(() -> callback.onAppsLoaded(finalDock, finalGrid));
        });
    }

    private AppInfo makeBuiltin(String key, String label, int accent, GlassTheme theme,
                                int shape, int glassMode, int glassOpacity, int iconSizePx) {
        AppInfo info = new AppInfo(key, label, context.getPackageName(), key, true, accent);
        Bitmap cached = iconCache.get(key);
        if (cached == null) {
            cached = iconFactory.renderGlassIcon(null, key, iconSizePx, theme, shape, glassMode, glassOpacity);
            iconCache.put(key, cached);
        }
        info.glassIcon = cached;
        return info;
    }

    private void addIfPresent(List<AppInfo> dock, Map<String, AppInfo> map, String key) {
        AppInfo a = map.get(key);
        if (a != null && !dock.contains(a) && dock.size() < 4) dock.add(a);
    }

    private void addFirstMatching(List<AppInfo> dock, List<AppInfo> all, String... needles) {
        if (dock.size() >= 4) return;
        for (AppInfo a : all) {
            if (a.isBuiltin || dock.contains(a)) continue;
            String hay = (a.label + " " + a.packageName).toLowerCase();
            for (String n : needles) {
                if (hay.contains(n)) {
                    dock.add(a);
                    return;
                }
            }
        }
    }

    public void shutdown() {
        executor.shutdownNow();
    }
}
